package com.moyun.duilian.brush

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.moyun.duilian.render.PaperArt
import com.moyun.duilian.render.PaperStyle
import kotlin.math.max

/**
 * 画写字用的纸：(ox, oy) 为纸左上角像素位置，s 为每格像素数。
 * 竖联、横批是长条；福字是菱形斗方。
 */
object SheetPainter {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    fun paperRect(g: SheetGeometry, ox: Float, oy: Float, s: Float) = RectF(ox, oy, ox + g.width * s, oy + g.height * s)

    fun drawPaper(c: Canvas, g: SheetGeometry, ox: Float, oy: Float, s: Float, style: PaperStyle, seed: Int, shadow: Boolean = true) {
        val r = paperRect(g, ox, oy, s)
        if (g.isDiamond) {
            val cx = r.centerX()
            val cy = r.centerY()
            val half = r.width() / 2f / 1.4142f
            c.save()
            c.rotate(45f, cx, cy)
            val sq = RectF(cx - half, cy - half, cx + half, cy + half)
            if (shadow) shadowRect(c, sq, s)
            PaperArt.draw(c, sq, if (style.red) style else PaperStyle.SAJIN, seed)
            c.restore()
        } else {
            if (shadow) shadowRect(c, r, s)
            PaperArt.draw(c, r, style, seed)
        }
    }

    private fun shadowRect(c: Canvas, r: RectF, s: Float) {
        p.style = Paint.Style.FILL
        p.pathEffect = null
        for (k in 1..4) {
            p.color = Color.argb(22, 0, 0, 0)
            val o = s * 0.012f * k
            c.drawRect(r.left - o * 0.4f, r.top + o * 0.2f, r.right + o, r.bottom + o * 1.3f, p)
        }
    }

    fun drawGrid(c: Canvas, g: SheetGeometry, ox: Float, oy: Float, s: Float, grid: GridStyle, style: PaperStyle, density: Float, highlight: Int = -1) {
        if (grid == GridStyle.NONE && highlight < 0) return
        val red = style.red || g.isDiamond
        val line = if (red) Color.argb(120, 0xF6, 0xD8, 0x96) else Color.argb(115, 0xC0, 0x3A, 0x2B)
        p.style = Paint.Style.STROKE
        val dash = DashPathEffect(floatArrayOf(density * 4, density * 4), 0f)
        for (i in 0 until g.n) {
            val cr = g.cell(i)
            val r = RectF(ox + cr.left * s, oy + cr.top * s, ox + cr.right * s, oy + cr.bottom * s)
            if (i == highlight) {
                p.pathEffect = null
                p.color = if (red) Color.argb(200, 0xFF, 0xE6, 0xA8) else Color.argb(170, 0xC0, 0x3A, 0x2B)
                p.strokeWidth = density * 2.2f
                c.drawRect(r, p)
            }
            if (grid == GridStyle.NONE) continue
            p.color = line
            p.pathEffect = null
            p.strokeWidth = density * 1.1f
            if (i != highlight) c.drawRect(r, p)
            p.pathEffect = dash
            p.strokeWidth = density * 0.8f
            when (grid) {
                GridStyle.TIAN, GridStyle.MI -> {
                    c.drawLine(r.centerX(), r.top, r.centerX(), r.bottom, p)
                    c.drawLine(r.left, r.centerY(), r.right, r.centerY(), p)
                    if (grid == GridStyle.MI) {
                        c.drawLine(r.left, r.top, r.right, r.bottom, p)
                        c.drawLine(r.right, r.top, r.left, r.bottom, p)
                    }
                }
                GridStyle.JIU -> for (k in 1..2) {
                    val fx = r.left + r.width() * k / 3f
                    val fy = r.top + r.height() * k / 3f
                    c.drawLine(fx, r.top, fx, r.bottom, p)
                    c.drawLine(r.left, fy, r.right, fy, p)
                }
                GridStyle.NONE -> Unit
            }
        }
        p.pathEffect = null
    }

    /** 临摹范字：浅色，放在每格中央。 */
    fun drawTrace(c: Canvas, g: SheetGeometry, ox: Float, oy: Float, s: Float, text: String, tf: Typeface, style: PaperStyle) {
        for (i in 0 until minOf(g.n, text.length)) drawTraceCell(c, g, ox, oy, s, i, text[i], tf, style)
    }

    private val bounds = android.graphics.Rect()

    /** 一格的范字。 */
    fun drawTraceCell(c: Canvas, g: SheetGeometry, ox: Float, oy: Float, s: Float, i: Int, ch: Char, tf: Typeface, style: PaperStyle) {
        val red = style.red || g.isDiamond
        p.style = Paint.Style.FILL
        p.typeface = tf
        p.textAlign = Paint.Align.LEFT
        p.color = if (red) Color.argb(64, 255, 232, 200) else Color.argb(50, 40, 30, 20)
        val cr = g.cell(i)
        p.textSize = cr.width() * s * 0.86f
        // 按字形实际的外框居中：各字体的字身位置不一，用字体度量居中会整体偏上或偏下
        p.getTextBounds(ch.toString(), 0, 1, bounds)
        val cx = ox + cr.centerX() * s
        val cy = oy + cr.centerY() * s
        c.drawText(ch.toString(), cx - bounds.exactCenterX(), cy - bounds.exactCenterY(), p)
    }

    /** 毛毡书桌：纸以外的区域。 */
    fun drawDesk(c: Canvas, w: Int, h: Int, density: Float) {
        c.drawColor(Color.rgb(0x2E, 0x29, 0x25))
        val rnd = kotlin.random.Random(7)
        p.style = Paint.Style.FILL
        val n = (w * h / 2200).coerceAtMost(4000)
        for (i in 0 until n) {
            p.color = if (rnd.nextBoolean()) Color.argb(14, 255, 240, 220) else Color.argb(18, 0, 0, 0)
            c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, max(1f, density * (0.4f + rnd.nextFloat())), p)
        }
        // 毛毡的绒毛
        val all = RectF(0f, 0f, w.toFloat(), h.toFloat())
        PaperArt.grain(c, all, 1, Color.argb(26, 255, 240, 225), max(0.6f, density * 0.5f), 3)
        PaperArt.grain(c, all, 0, Color.argb(40, 0, 0, 0), max(1f, density * 1.2f), 5)
        val shade = android.graphics.RadialGradient(
            w / 2f, h / 2f, max(w, h) * 0.75f,
            intArrayOf(Color.TRANSPARENT, Color.argb(90, 0, 0, 0)), floatArrayOf(0.45f, 1f), android.graphics.Shader.TileMode.CLAMP,
        )
        p.color = Color.BLACK; p.shader = shade
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
    }
}
