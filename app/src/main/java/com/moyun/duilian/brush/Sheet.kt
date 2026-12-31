package com.moyun.duilian.brush

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moyun.duilian.render.CoupletPart
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 挥毫时可以写的四张纸。 */
enum class WriteTarget(val label: String, val part: CoupletPart, val defaultCells: Int, val tileX: Float, val tileY: Float) {
    HORIZONTAL("横批", CoupletPart.HORIZONTAL, 4, 0.45f, 0.125f),
    UPPER("上联", CoupletPart.UPPER, 7, 0.125f, 0.45f),
    LOWER("下联", CoupletPart.LOWER, 7, 0.125f, 0.45f),
    FU("福字", CoupletPart.FU, 1, 0.65f, 0.65f),
    ;

    companion object {
        fun of(p: CoupletPart): WriteTarget? = entries.firstOrNull { it.part == p }
    }
}

/**
 * 纸的几何，单位为「格」。竖联宽 1.25 格、高 n+0.9 格；横批反过来；福字斗方外框 2.6×2.6，纸是旋转 45° 的菱形。
 * 与 CoupletRenderer 的排版完全一致，所以写好的字可以直接贴到门上。
 */
class SheetGeometry(val target: WriteTarget, val n: Int, private val rtl: Boolean = true) {
    val width: Float = when (target) {
        WriteTarget.UPPER, WriteTarget.LOWER -> 1.25f
        WriteTarget.HORIZONTAL -> n + 0.9f
        WriteTarget.FU -> FU_BOX
    }
    val height: Float = when (target) {
        WriteTarget.UPPER, WriteTarget.LOWER -> n + 0.9f
        WriteTarget.HORIZONTAL -> 1.25f
        WriteTarget.FU -> FU_BOX
    }
    val isDiamond get() = target == WriteTarget.FU

    /** 第 i 个字（阅读顺序）的格子。横批默认从右往左读。 */
    fun cell(i: Int): RectF = when (target) {
        WriteTarget.UPPER, WriteTarget.LOWER -> RectF(0.125f, 0.45f + i, 1.125f, 1.45f + i)
        WriteTarget.HORIZONTAL -> {
            val col = if (rtl) n - 1 - i else i
            RectF(0.45f + col, 0.125f, 1.45f + col, 1.125f)
        }
        WriteTarget.FU -> RectF(0.65f, 0.65f, 1.95f, 1.95f)
    }

    /** 包含第 i 个字及其四周一点余白的区域，用于「逐字」放大。 */
    fun focusRect(i: Int): RectF {
        val c = cell(i)
        val m = if (target == WriteTarget.FU) 0.35f else 0.14f
        return RectF(c.left - m, c.top - m, c.right + m, c.bottom + m)
    }

    /** 点在哪个格子里（阅读顺序），不在格内返回最近的。 */
    fun cellAt(x: Float, y: Float): Int {
        if (n <= 1) return 0
        val v = when (target) {
            WriteTarget.UPPER, WriteTarget.LOWER -> floor(y - 0.45f).toInt()
            WriteTarget.HORIZONTAL -> {
                val col = floor(x - 0.45f).toInt().coerceIn(0, n - 1)
                if (rtl) n - 1 - col else col
            }
            WriteTarget.FU -> 0
        }
        return v.coerceIn(0, n - 1)
    }

    companion object {
        const val FU_BOX = 2.6f
    }
}

/**
 * 一张纸上的墨迹。笔画记录以格为单位保存；显示用的墨迹按「每格一块」切成小图块，
 * 写完一笔只重画它碰到的一两块，翻到别的字或切换纸张时不需要重算，所以始终流畅。
 */
class Sheet(val target: WriteTarget) {

    /** 每块图块（= 一格）的像素边长，跟随屏幕设定，改变时整张重画。 */
    var tilePx: Int = 640
        private set

    private val tx = target.tileX
    private val ty = target.tileY

    /** 字数（格数）。null 表示跟随联文字数。 */
    var cellsOverride by mutableStateOf<Int?>(null)

    val records = ArrayList<Any>()
    private val tiles = HashMap<Long, Bitmap>()
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dstRect = Rect()

    /** 每次墨迹变化加一，界面据此重绘缩略图。 */
    var version by mutableIntStateOf(0)
        private set

    val hasInk: Boolean get() = records.isNotEmpty()

    fun cells(text: String): Int = (cellsOverride ?: text.length.takeIf { it > 0 } ?: target.defaultCells).coerceIn(1, 15)

    fun ensureTilePx(px: Int, tf: Typeface) {
        val v = px.coerceIn(320, 1024)
        if (v == tilePx) return
        tilePx = v
        tiles.values.forEach { it.recycle() }
        tiles.clear()
        for (r in records) drawToTiles(r, tf)
        version++
    }

    private fun key(i: Int, j: Int) = (i.toLong() shl 32) or (j.toLong() and 0xffffffffL)

    fun add(r: Any, sealTypeface: Typeface) {
        records += r
        drawToTiles(r, sealTypeface)
        version++
    }

    fun undo(sealTypeface: Typeface): Boolean {
        if (records.isEmpty()) return false
        val r = records.removeAt(records.size - 1)
        rebuild(boundsOf(r), sealTypeface)
        version++
        return true
    }

    fun clear() {
        records.clear()
        tiles.values.forEach { it.recycle() }
        tiles.clear()
        version++
    }

    private fun boundsOf(r: Any): FloatArray = when (r) {
        is StrokeRecord -> r.bounds
        is SealRecord -> r.bounds
        else -> floatArrayOf(0f, 0f, 0f, 0f)
    }

    private fun tileRange(b: FloatArray): IntArray = intArrayOf(
        max(-1, floor(b[0] - tx).toInt()), max(-1, floor(b[1] - ty).toInt()),
        min(20, floor(b[2] - tx).toInt()), min(20, floor(b[3] - ty).toInt()),
    )

    private fun tileLeft(i: Int) = tx + i
    private fun tileTop(j: Int) = ty + j

    private fun drawToTiles(r: Any, tf: Typeface) {
        val (i0, j0, i1, j1) = tileRange(boundsOf(r)).let { listOf(it[0], it[1], it[2], it[3]) }
        for (i in i0..i1) for (j in j0..j1) {
            val bmp = tiles.getOrPut(key(i, j)) { Bitmap.createBitmap(tilePx, tilePx, Bitmap.Config.ARGB_8888) }
            val c = Canvas(bmp)
            c.translate(-tileLeft(i) * tilePx, -tileTop(j) * tilePx)
            Replay.draw(c, r, tilePx.toFloat(), tf)
        }
    }

    /** 重画 b 范围内的图块：清空后只重放与之相交的记录。 */
    private fun rebuild(b: FloatArray, tf: Typeface) {
        val (i0, j0, i1, j1) = tileRange(b).let { listOf(it[0], it[1], it[2], it[3]) }
        for (i in i0..i1) for (j in j0..j1) {
            val bmp = tiles[key(i, j)] ?: continue
            bmp.eraseColor(0)
            val c = Canvas(bmp)
            c.translate(-tileLeft(i) * tilePx, -tileTop(j) * tilePx)
            for (r in records) {
                val rb = boundsOf(r)
                if (rb[2] < tileLeft(i) || rb[0] > tileLeft(i) + 1 || rb[3] < tileTop(j) || rb[1] > tileTop(j) + 1) continue
                Replay.draw(c, r, tilePx.toFloat(), tf)
            }
        }
    }

    /** 把墨迹画到 canvas 上：(ox, oy) 是纸左上角的像素位置，s 是每格像素数。 */
    fun drawInk(canvas: Canvas, ox: Float, oy: Float, s: Float) {
        val dst = dstRect
        for ((k, bmp) in tiles) {
            val i = (k shr 32).toInt()
            val j = (k and 0xffffffffL).toInt()
            val l = ox + tileLeft(i) * s
            val t = oy + tileTop(j) * s
            dst.set(l.roundToInt(), t.roundToInt(), (l + s).roundToInt(), (t + s).roundToInt())
            canvas.drawBitmap(bmp, null, dst, filter)
        }
    }

    /** 透明底的墨迹图，每格 cellPx 像素，用于贴到门上或导出。 */
    fun renderInk(geometry: SheetGeometry, cellPx: Float): Bitmap {
        val w = max(1, ceil(geometry.width * cellPx).toInt())
        val h = max(1, ceil(geometry.height * cellPx).toInt())
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        if (geometry.isDiamond) {
            val p = android.graphics.Path()
            p.moveTo(w / 2f, 0f); p.lineTo(w.toFloat(), h / 2f); p.lineTo(w / 2f, h.toFloat()); p.lineTo(0f, h / 2f); p.close()
            c.clipPath(p)
        }
        drawInk(c, 0f, 0f, cellPx)
        return out
    }

    // ------------------------------------------------------------ 存取（作品集）

    fun write(out: DataOutputStream) {
        out.writeInt(cellsOverride ?: -1)
        out.writeInt(records.size)
        for (r in records) when (r) {
            is StrokeRecord -> {
                out.writeByte(5)
                out.writeFloat(r.size); out.writeFloat(r.strength)
                out.writeByte(r.brush.ordinal); out.writeByte(r.ink.ordinal)
                out.writeFloat(r.inkAtStart); out.writeInt(r.seed); out.writeFloat(r.scale); out.writeBoolean(r.bleed)
                out.writeInt(r.points.size)
                val t0 = r.points.firstOrNull()?.t ?: 0L
                for (p in r.points) {
                    out.writeFloat(p.x); out.writeFloat(p.y); out.writeInt((p.t - t0).toInt()); out.writeFloat(p.pressure); out.writeFloat(p.contact); out.writeFloat(p.leanX); out.writeFloat(p.leanY)
                }
            }
            is SealRecord -> {
                out.writeByte(2)
                out.writeFloat(r.x); out.writeFloat(r.y); out.writeUTF(r.text); out.writeFloat(r.size); out.writeInt(r.seed)
            }
        }
    }

    fun read(input: DataInputStream, tf: Typeface) {
        clear()
        cellsOverride = input.readInt().takeIf { it > 0 }
        val n = input.readInt()
        repeat(n) {
            when (val kind = input.readByte().toInt()) {
                1, 3, 4, 5 -> {
                    // 4：每点多存手指接触面积；3：带笔锋粗细与墨色浓淡；1：旧格式，按标准粗细
                    val size = if (kind >= 3) input.readFloat() else 1f
                    val strength = if (kind >= 3) input.readFloat() else 1f
                    val brush = BrushType.entries[input.readByte().toInt()]
                    val ink = InkTone.entries[input.readByte().toInt()]
                    val inkStart = input.readFloat(); val seed = input.readInt(); val scale = input.readFloat(); val bleed = input.readBoolean()
                    val m = input.readInt()
                    val pts = ArrayList<InkPoint>(m)
                    repeat(m) {
                        val x = input.readFloat(); val y = input.readFloat(); val t = input.readInt().toLong(); val pr = input.readFloat()
                        val ct = if (kind >= 4) input.readFloat() else 0f
                        val lx = if (kind >= 5) input.readFloat() else 0f
                        val ly = if (kind >= 5) input.readFloat() else 0f
                        pts += InkPoint(x, y, t, pr, ct, lx, ly)
                    }
                    val r = StrokeRecord(pts, brush, ink, inkStart, seed, scale, bleed, size, strength)
                    records += r
                    drawToTiles(r, tf)
                }
                2 -> {
                    val r = SealRecord(input.readFloat(), input.readFloat(), input.readUTF(), input.readFloat(), input.readInt())
                    records += r
                    drawToTiles(r, tf)
                }
            }
        }
        version++
    }
}

/** 把一条记录画到「每格 s 像素、原点在纸左上角」的画布上。 */
object Replay {
    fun draw(c: Canvas, r: Any, s: Float, sealTypeface: Typeface) {
        when (r) {
            is StrokeRecord -> {
                c.save()
                c.scale(s / r.scale, s / r.scale)
                val b = StrokeBuilder(c, r.brush, r.ink, r.scale / CELL_REF, r.inkAtStart, r.seed, r.bleed, r.size, r.strength)
                for (p in r.points) b.add(InkPoint(p.x * r.scale, p.y * r.scale, p.t, p.pressure, p.contact, p.leanX, p.leanY))
                b.finish()
                c.restore()
            }
            is SealRecord -> SealPainter.draw(c, r.x * s, r.y * s, r.size * s * 2f, r.text, r.seed, sealTypeface)
        }
    }
}
