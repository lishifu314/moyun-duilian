package com.moyun.duilian.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * 纸张绘制：创作页、挥毫页、导出共用，保证写的纸和贴的纸是同一种。
 *
 * 真实感来自几层叠加：底色渐变 → 大块的染色深浅（手工染纸不匀） → 纸纤维 → 细小纸屑 →
 * 洒金 / 描金 → 四边略暗的纸边 → 受光。纤维和染色用预先生成、可平铺的纹理图，
 * 所以画一张很长的纸也很快，而且纹理大小与字格成比例。
 *
 * 注意：Android 的画笔装了 shader 以后仍会乘上画笔自身的透明度，
 * 所以每次装 shader 前都把颜色设回不透明，避免上一张纸留下的透明度把下一张纸画淡。
 */
object PaperArt {
    val GOLD = Color.rgb(0xE2, 0xB8, 0x5C)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val matrix = Matrix()

    // ------------------------------------------------------------ 可平铺纹理（只生成一次）

    private const val TEX = 512

    /** 纸纤维：细长弯曲的丝，透明度不一。 */
    private val fiberTex: Bitmap by lazy { makeFibers() }

    /** 染色不匀：低频的大块明暗。 */
    private val mottleTex: Bitmap by lazy { makeMottle(17, 10) }
    private val mottleTex2: Bitmap by lazy { makeMottle(91, 24) }

    /** 纸屑与砂眼：细密的小点。 */
    private val speckTex: Bitmap by lazy { makeSpecks() }

    private fun makeFibers(): Bitmap {
        val b = Bitmap.createBitmap(TEX, TEX, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        val pt = Path()
        val rnd = Random(2024)
        repeat(1700) {
            val x = rnd.nextFloat() * TEX
            val y = rnd.nextFloat() * TEX
            // 多数纤维略偏竖直（抄纸时的流向），少数随意
            val a = if (rnd.nextFloat() < 0.65f) (1.5708f + (rnd.nextFloat() - 0.5f) * 1.2f) else rnd.nextFloat() * 6.283f
            val len = 6f + rnd.nextFloat() * rnd.nextFloat() * 60f
            val bend = (rnd.nextFloat() - 0.5f) * len * 0.5f
            p.strokeWidth = 0.5f + rnd.nextFloat() * 1.3f
            p.color = Color.argb(60 + rnd.nextInt(170), 255, 255, 255)
            for (ox in -1..1) for (oy in -1..1) {
                val sx = x + ox * TEX
                val sy = y + oy * TEX
                if (sx < -80 || sx > TEX + 80 || sy < -80 || sy > TEX + 80) continue
                pt.reset()
                pt.moveTo(sx, sy)
                val ex = sx + cos(a) * len
                val ey = sy + sin(a) * len
                pt.quadTo((sx + ex) / 2 - sin(a) * bend, (sy + ey) / 2 + cos(a) * bend, ex, ey)
                c.drawPath(pt, p)
            }
        }
        return b.extractAlpha().also { b.recycle() }
    }

    private fun makeMottle(seed: Int, grid: Int): Bitmap {
        // 低分辨率随机格，放大时双线性插值得到柔和的云斑
        val rnd = Random(seed)
        val small = Bitmap.createBitmap(grid, grid, Bitmap.Config.ARGB_8888)
        for (x in 0 until grid) for (y in 0 until grid) {
            val v = rnd.nextFloat()
            small.setPixel(x, y, Color.argb((v * v * 255).toInt(), 255, 255, 255))
        }
        val out = Bitmap.createBitmap(TEX, TEX, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG)
        val cellPx = TEX / grid.toFloat()
        p.shader = BitmapShader(small, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
            val m = Matrix()
            m.setScale(cellPx, cellPx)
            m.postTranslate(-cellPx / 2f, -cellPx / 2f)
            it.setLocalMatrix(m)
        }
        c.drawRect(0f, 0f, TEX.toFloat(), TEX.toFloat(), p)
        small.recycle()
        return out.extractAlpha().also { out.recycle() }
    }

    private fun makeSpecks(): Bitmap {
        val b = Bitmap.createBitmap(TEX, TEX, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(77)
        repeat(5200) {
            p.color = Color.argb(40 + rnd.nextInt(200), 255, 255, 255)
            val r = 0.4f + rnd.nextFloat() * rnd.nextFloat() * 1.8f
            c.drawCircle(rnd.nextFloat() * TEX, rnd.nextFloat() * TEX, r, p)
        }
        return b.extractAlpha().also { b.recycle() }
    }

    /** 用 alpha 纹理按颜色给 r 上一层，texScale 为纹理一个像素对应多少画布像素。 */
    private fun texture(canvas: Canvas, r: RectF, tex: Bitmap, color: Int, texScale: Float, seed: Int, rotate: Float = 0f) {
        val rnd = Random(seed)
        paint.style = Paint.Style.FILL
        paint.color = color
        val sh = BitmapShader(tex, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        matrix.reset()
        matrix.setScale(texScale, texScale)
        if (rotate != 0f) matrix.postRotate(rotate)
        matrix.postTranslate(r.left + rnd.nextFloat() * TEX * texScale, r.top + rnd.nextFloat() * TEX * texScale)
        sh.setLocalMatrix(matrix)
        paint.shader = sh
        canvas.drawRect(r, paint)
        paint.shader = null
    }

    private fun shade(s: Shader) {
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = s
    }

    // ------------------------------------------------------------ 绘制

    /** 在矩形内画一张纸（含洒金、描金边）。 */
    @Synchronized
    fun draw(canvas: Canvas, r: RectF, style: PaperStyle, seed: Int) {
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
        fill(canvas, r, style, seed)
        when (style) {
            PaperStyle.MIAOJIN -> border(canvas, r, seed)
            PaperStyle.SAJIN -> sprinkleGold(canvas, r, seed)
            else -> Unit
        }
        edges(canvas, r, style)
        paint.reset()
    }

    private fun fill(canvas: Canvas, r: RectF, style: PaperStyle, seed: Int) {
        val u = min(r.width(), r.height())
        // 一格约 380 纹理像素，纤维的粗细随字格放大缩小
        val unit = u / 1.25f
        val ts = max(0.35f, unit / 380f)
        if (style == PaperStyle.XUAN) {
            shade(LinearGradient(r.left, r.top, r.right, r.bottom, intArrayOf(Color.rgb(0xF8, 0xF2, 0xE2), Color.rgb(0xF1, 0xE7, 0xCF), Color.rgb(0xEA, 0xDC, 0xBE)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP))
            canvas.drawRect(r, paint)
            paint.shader = null
            texture(canvas, r, mottleTex, Color.argb(26, 150, 110, 50), ts * 1.6f, seed)
            texture(canvas, r, mottleTex2, Color.argb(22, 255, 255, 250), ts * 0.9f, seed + 3)
            // 宣纸纤维：檀皮、稻草的丝，偏暖色
            texture(canvas, r, fiberTex, Color.argb(54, 150, 112, 60), ts, seed + 5)
            texture(canvas, r, fiberTex, Color.argb(70, 255, 253, 245), ts * 1.3f, seed + 9, 90f)
            texture(canvas, r, speckTex, Color.argb(30, 120, 90, 50), ts, seed + 11)
            return
        }
        val stops = when (style) {
            PaperStyle.WANNIAN_HONG -> intArrayOf(Color.rgb(0xD8, 0x33, 0x26), Color.rgb(0xC6, 0x24, 0x1C), Color.rgb(0xA8, 0x17, 0x14))
            PaperStyle.SAJIN -> intArrayOf(Color.rgb(0xD0, 0x2E, 0x24), Color.rgb(0xBB, 0x22, 0x1B), Color.rgb(0x9C, 0x15, 0x12))
            else -> intArrayOf(Color.rgb(0xCE, 0x2C, 0x23), Color.rgb(0xB8, 0x20, 0x1A), Color.rgb(0x98, 0x14, 0x11))
        }
        shade(LinearGradient(r.left, r.top, r.right, r.bottom, stops, floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP))
        canvas.drawRect(r, paint)
        paint.shader = null
        // 手工染色不匀：深一块浅一块
        texture(canvas, r, mottleTex, Color.argb(46, 90, 0, 6), ts * 1.8f, seed)
        texture(canvas, r, mottleTex2, Color.argb(30, 255, 120, 90), ts * 1.1f, seed + 3)
        // 纸筋：颜色没染透的地方略浅，另有一层暗纹
        texture(canvas, r, fiberTex, Color.argb(42, 255, 196, 170), ts, seed + 5)
        texture(canvas, r, fiberTex, Color.argb(30, 80, 0, 0), ts * 1.4f, seed + 7, 90f)
        texture(canvas, r, speckTex, Color.argb(34, 70, 0, 0), ts, seed + 11)
        texture(canvas, r, speckTex, Color.argb(26, 255, 210, 180), ts * 1.2f, seed + 13, 45f)
        // 万年红：矿物颜料，表面有一层细腻的哑光
        if (style == PaperStyle.WANNIAN_HONG) {
            shade(LinearGradient(r.left, r.top, r.right, r.bottom, intArrayOf(Color.TRANSPARENT, Color.argb(26, 255, 190, 150), Color.TRANSPARENT), floatArrayOf(0.25f, 0.5f, 0.75f), Shader.TileMode.CLAMP))
            canvas.drawRect(r, paint)
            paint.shader = null
        }
    }

    /** 纸边：四边一圈略暗，再描一线细细的切边。 */
    private fun edges(canvas: Canvas, r: RectF, style: PaperStyle) {
        val u = min(r.width(), r.height())
        val e = u * 0.06f
        val dark = if (style.red) Color.argb(70, 60, 0, 0) else Color.argb(46, 110, 80, 40)
        shade(LinearGradient(r.left, 0f, r.left + e, 0f, dark, Color.TRANSPARENT, Shader.TileMode.CLAMP))
        canvas.drawRect(r.left, r.top, r.left + e, r.bottom, paint)
        shade(LinearGradient(r.right, 0f, r.right - e, 0f, dark, Color.TRANSPARENT, Shader.TileMode.CLAMP))
        canvas.drawRect(r.right - e, r.top, r.right, r.bottom, paint)
        shade(LinearGradient(0f, r.top, 0f, r.top + e, dark, Color.TRANSPARENT, Shader.TileMode.CLAMP))
        canvas.drawRect(r.left, r.top, r.right, r.top + e, paint)
        shade(LinearGradient(0f, r.bottom, 0f, r.bottom - e, dark, Color.TRANSPARENT, Shader.TileMode.CLAMP))
        canvas.drawRect(r.left, r.bottom - e, r.right, r.bottom, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, u * 0.006f)
        paint.color = if (style.red) Color.argb(90, 110, 10, 8) else Color.argb(60, 150, 120, 80)
        canvas.drawRect(r, paint)
        paint.style = Paint.Style.FILL
    }

    private fun goldShader(top: Float, bottom: Float): Shader = LinearGradient(
        0f, top, 0f, bottom,
        intArrayOf(Color.rgb(0xF6, 0xE0, 0x9C), Color.rgb(0xC9, 0x97, 0x3B), Color.rgb(0xF0, 0xD4, 0x84), Color.rgb(0xA6, 0x78, 0x2A)),
        floatArrayOf(0f, 0.4f, 0.7f, 1f), Shader.TileMode.MIRROR,
    )

    private fun border(canvas: Canvas, r: RectF, seed: Int) {
        val u = min(r.width(), r.height())
        val i1 = u * 0.08f
        val i2 = u * 0.13f
        paint.style = Paint.Style.STROKE
        // 金线下的一道暗影，金边像是描上去、略微凸起
        paint.color = Color.argb(70, 70, 0, 0)
        paint.strokeWidth = u * 0.035f
        canvas.drawRect(r.left + i1 + u * 0.006f, r.top + i1 + u * 0.008f, r.right - i1 + u * 0.006f, r.bottom - i1 + u * 0.008f, paint)
        paint.color = Color.BLACK
        paint.shader = goldShader(r.top, r.top + u * 0.9f)
        canvas.drawRect(r.left + i1, r.top + i1, r.right - i1, r.bottom - i1, paint)
        paint.strokeWidth = u * 0.012f
        canvas.drawRect(r.left + i2, r.top + i2, r.right - i2, r.bottom - i2, paint)
        // 四角回纹：两折
        paint.strokeWidth = u * 0.014f
        val k = u * 0.1f
        val k2 = u * 0.05f
        for ((cx, cy, sx, sy) in listOf(
            arrayOf(r.left + i2, r.top + i2, 1f, 1f), arrayOf(r.right - i2, r.top + i2, -1f, 1f),
            arrayOf(r.left + i2, r.bottom - i2, 1f, -1f), arrayOf(r.right - i2, r.bottom - i2, -1f, -1f),
        )) {
            path.reset()
            path.moveTo(cx + sx * k, cy)
            path.lineTo(cx + sx * k, cy + sy * k)
            path.lineTo(cx, cy + sy * k)
            path.moveTo(cx + sx * k2, cy)
            path.lineTo(cx + sx * k2, cy + sy * k2)
            path.lineTo(cx, cy + sy * k2)
            canvas.drawPath(path, paint)
        }
        paint.shader = null
        paint.style = Paint.Style.FILL
        // 描金不会处处一样匀：少量金粉散在边线旁
        val rnd = Random(seed * 31 + 7)
        val n = ((r.width() + r.height()) / u * 18).toInt().coerceIn(20, 400)
        for (i in 0 until n) {
            val onX = rnd.nextBoolean()
            val x = if (onX) r.left + rnd.nextFloat() * r.width() else (if (rnd.nextBoolean()) r.left + i1 else r.right - i1) + (rnd.nextFloat() - 0.5f) * u * 0.06f
            val y = if (onX) (if (rnd.nextBoolean()) r.top + i1 else r.bottom - i1) + (rnd.nextFloat() - 0.5f) * u * 0.06f else r.top + rnd.nextFloat() * r.height()
            paint.color = Color.argb(120 + rnd.nextInt(100), 0xEC, 0xC8, 0x70)
            canvas.drawCircle(x, y, u * (0.002f + rnd.nextFloat() * 0.004f), paint)
        }
    }

    private fun sprinkleGold(canvas: Canvas, r: RectF, seed: Int) {
        val rnd = Random(seed * 104729)
        val unit = min(r.width(), r.height())
        val area = r.width() * r.height() / (unit * unit)
        paint.style = Paint.Style.FILL
        // 金箔片：有大有小，成团出现，较大的片有一面受光
        val clusters = (area * 3).toInt().coerceIn(3, 120)
        val flakes = (area * 30).toInt().coerceIn(16, 1100)
        val cx0 = FloatArray(clusters) { r.left + rnd.nextFloat() * r.width() }
        val cy0 = FloatArray(clusters) { r.top + rnd.nextFloat() * r.height() }
        for (i in 0 until flakes) {
            val near = rnd.nextFloat() < 0.6f
            val k = rnd.nextInt(clusters)
            val cx = if (near) cx0[k] + (rnd.nextFloat() - 0.5f) * unit * 0.5f else r.left + rnd.nextFloat() * r.width()
            val cy = if (near) cy0[k] + (rnd.nextFloat() - 0.5f) * unit * 0.5f else r.top + rnd.nextFloat() * r.height()
            val big = rnd.nextFloat() < 0.08f
            val s = unit * if (big) (0.04f + rnd.nextFloat() * 0.05f) else (0.008f + rnd.nextFloat() * rnd.nextFloat() * 0.035f)
            val sides = 4 + rnd.nextInt(4)
            val rot = rnd.nextFloat() * 6.283f
            val tone = rnd.nextFloat()
            val alpha = 170 + rnd.nextInt(85)
            if (cx < r.left || cx > r.right || cy < r.top || cy > r.bottom) continue
            path.reset()
            for (j in 0 until sides) {
                val a = rot + (j * 2 * Math.PI / sides).toFloat() + rnd.nextFloat() * 0.7f
                val rr = s * (0.45f + rnd.nextFloat() * 0.75f)
                val px = cx + rr * cos(a)
                val py = cy + rr * sin(a)
                if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            paint.color = Color.argb(alpha, (0xD4 + tone * 0x24).toInt(), (0xA6 + tone * 0x30).toInt(), (0x44 + tone * 0x34).toInt())
            canvas.drawPath(path, paint)
            if (s > unit * 0.012f) {
                paint.color = Color.argb(90 + rnd.nextInt(110), 0xFF, 0xF1, 0xC4)
                canvas.save()
                canvas.clipPath(path)
                canvas.drawCircle(cx - s * 0.4f, cy - s * 0.4f, s * 0.6f, paint)
                canvas.restore()
            }
        }
        // 金粉：极细的点
        val dust = (area * 120).toInt().coerceIn(40, 4000)
        for (i in 0 until dust) {
            paint.color = Color.argb(80 + rnd.nextInt(140), 0xEE, 0xCC, 0x78)
            canvas.drawCircle(r.left + rnd.nextFloat() * r.width(), r.top + rnd.nextFloat() * r.height(), unit * (0.0015f + rnd.nextFloat() * 0.003f), paint)
        }
    }

    /** 墙面、木门、石料等借用的纹理：kind 0 云斑、1 纤维、2 细点。scale 为纹理像素到画布像素的比例。 */
    @Synchronized
    fun grain(canvas: Canvas, r: RectF, kind: Int, color: Int, scale: Float, seed: Int, rotate: Float = 0f) {
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
        val tex = when (kind) {
            0 -> mottleTex
            1 -> fiberTex
            else -> speckTex
        }
        texture(canvas, r, tex, color, scale, seed, rotate)
        paint.reset()
    }

    /** 纸面受光：上亮下暗、边缘略压暗，再加几道极淡的起伏，像贴在门上的真纸。 */
    @Synchronized
    fun light(canvas: Canvas, r: RectF) {
        paint.reset()
        paint.isAntiAlias = true
        shade(LinearGradient(0f, r.top, 0f, r.bottom, Color.argb(34, 255, 245, 225), Color.argb(30, 40, 10, 0), Shader.TileMode.CLAMP))
        canvas.drawRect(r, paint)
        shade(
            RadialGradient(
                r.centerX(), r.centerY(), max(r.width(), r.height()) * 0.75f,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(36, 30, 5, 0)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP,
            ),
        )
        canvas.drawRect(r, paint)
        val u = min(r.width(), r.height())
        val rnd = Random((r.width() * 13 + r.height()).toInt())
        for (i in 0 until 3) {
            val y = r.top + rnd.nextFloat() * r.height()
            val w = u * (0.3f + rnd.nextFloat() * 0.5f)
            shade(LinearGradient(0f, y - w, 0f, y + w, intArrayOf(Color.TRANSPARENT, Color.argb(16, 255, 240, 220), Color.argb(14, 40, 0, 0), Color.TRANSPARENT), floatArrayOf(0f, 0.45f, 0.55f, 1f), Shader.TileMode.CLAMP))
            canvas.drawRect(r.left, max(r.top, y - w), r.right, min(r.bottom, y + w), paint)
        }
        paint.reset()
    }
}
