package com.moyun.duilian.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.moyun.duilian.core.PingzeChecker
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * 对联部件的绘制。门景预览、相机实景、导出都用这里，所以看到的就是导出的。
 *
 * 尺寸以「格」为单位：竖联宽 1.25、高 n+0.9；横批宽 n+0.9、高 1.25；福字外框 2.6×2.6（菱形斗方）。
 * 与挥毫页的纸完全一致，手写的字可以直接替换字体字。
 */
class CoupletRenderer(private val typeface: Typeface) {

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val inkPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    }

    /** 部件尺寸（格）。n 为字数。 */
    fun partUnits(part: CoupletPart, n: Int): Pair<Float, Float> = when (part) {
        CoupletPart.UPPER, CoupletPart.LOWER -> 1.25f to (max(1, n) + 0.9f)
        CoupletPart.HORIZONTAL -> (max(1, n) + 0.9f) to 1.25f
        CoupletPart.FU -> FU_BOX to FU_BOX
        CoupletPart.ALL -> 1f to 1f
    }

    fun textOf(d: CoupletDesign, part: CoupletPart): String = when (part) {
        CoupletPart.UPPER -> PingzeChecker.clean(d.upper)
        CoupletPart.LOWER -> PingzeChecker.clean(d.lower)
        CoupletPart.HORIZONTAL -> PingzeChecker.clean(d.horizontal)
        CoupletPart.FU -> "福"
        CoupletPart.ALL -> ""
    }

    /**
     * 在 rect 内画一个部件。hw 为手写墨迹（透明底，与部件同尺寸比例），为 null 时用字体字。
     */
    fun drawPart(canvas: Canvas, rect: RectF, d: CoupletDesign, part: CoupletPart, hw: Bitmap?, seed: Int = part.ordinal + 1) {
        if (part == CoupletPart.FU) {
            drawFu(canvas, rect, d, hw)
            return
        }
        PaperArt.draw(canvas, rect, d.paper, seed)
        if (hw != null) {
            drawHandwriting(canvas, hw, rect, d, d.paper.red)
        } else {
            val s = textOf(d, part)
            val u = min(rect.width(), rect.height()) / 1.25f
            if (part == CoupletPart.HORIZONTAL) drawHorizontalText(canvas, rect, s, u, d) else drawVerticalText(canvas, rect, s, u, d)
        }
        PaperArt.light(canvas, rect)
    }

    /** 渲染单个部件为位图，cell 为每格像素。 */
    fun renderPart(d: CoupletDesign, part: CoupletPart, n: Int, cell: Float, hw: Bitmap?): Bitmap {
        val (wu, hu) = partUnits(part, n)
        val w = max(1, ceil(wu * cell).toInt())
        val h = max(1, ceil(hu * cell).toInt())
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            drawPart(Canvas(it), RectF(0f, 0f, w.toFloat(), h.toFloat()), d, part, hw)
        }
    }

    // ---------------------------------------------------------------- 字

    private fun setupInk(d: CoupletDesign, size: Float, top: Float, bottom: Float, red: Boolean) {
        textPaint.typeface = typeface
        textPaint.textSize = size
        textPaint.shader = null
        textPaint.setShadowLayer(0f, 0f, 0f, 0)
        when (d.ink) {
            InkStyle.BLACK -> textPaint.color = Color.rgb(0x14, 0x12, 0x10)
            // 红纸上写朱砂看不见，自动改用墨色
            InkStyle.CINNABAR -> textPaint.color = if (red) Color.rgb(0x14, 0x12, 0x10) else Color.rgb(0xB8, 0x24, 0x1C)
            InkStyle.GOLD -> {
                textPaint.color = Color.WHITE
                textPaint.shader = LinearGradient(
                    0f, top, 0f, bottom,
                    intArrayOf(Color.rgb(0xF8, 0xE6, 0xA6), Color.rgb(0xC9, 0x97, 0x3B), Color.rgb(0xF2, 0xD8, 0x8A), Color.rgb(0xB0, 0x80, 0x2C)),
                    floatArrayOf(0f, 0.45f, 0.7f, 1f),
                    Shader.TileMode.MIRROR,
                )
                textPaint.setShadowLayer(size * 0.02f, size * 0.01f, size * 0.015f, Color.argb(90, 60, 20, 0))
            }
        }
    }

    private fun drawGlyph(canvas: Canvas, ch: Char, cx: Float, cy: Float) {
        val fm = textPaint.fontMetrics
        canvas.drawText(ch.toString(), cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
    }

    private fun drawVerticalText(canvas: Canvas, r: RectF, s: String, u: Float, d: CoupletDesign) {
        if (s.isEmpty()) return
        val usable = r.height() - 0.9f * u
        val cell = min(u, usable / s.length)
        val startY = r.top + (r.height() - cell * s.length) / 2f
        val cx = r.centerX()
        for ((i, ch) in s.withIndex()) {
            val cy = startY + cell * (i + 0.5f)
            setupInk(d, cell * 0.84f, cy - cell / 2, cy + cell / 2, d.paper.red)
            drawGlyph(canvas, ch, cx, cy)
        }
    }

    private fun drawHorizontalText(canvas: Canvas, r: RectF, s: String, u: Float, d: CoupletDesign) {
        if (s.isEmpty()) return
        val usable = r.width() - 0.9f * u
        val cell = min(u, usable / s.length)
        val startX = r.left + (r.width() - cell * s.length) / 2f
        val cy = r.centerY()
        for ((i, ch) in s.withIndex()) {
            val idx = if (d.horizontalRtl) s.length - 1 - i else i
            val cx = startX + cell * (idx + 0.5f)
            setupInk(d, cell * 0.84f, cy - cell / 2, cy + cell / 2, d.paper.red)
            drawGlyph(canvas, ch, cx, cy)
        }
    }

    /** 福字斗方：rect 为外框，纸是旋转 45° 的正方形。 */
    private fun drawFu(canvas: Canvas, rect: RectF, d: CoupletDesign, hw: Bitmap?) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val half = rect.width() / 2f / 1.4142f
        val paper = if (d.paper.red) d.paper else PaperStyle.SAJIN
        canvas.save()
        canvas.rotate(45f, cx, cy)
        val sq = RectF(cx - half, cy - half, cx + half, cy + half)
        PaperArt.draw(canvas, sq, paper, 4)
        PaperArt.light(canvas, sq)
        canvas.restore()
        canvas.save()
        if (d.fuUpsideDown) canvas.rotate(180f, cx, cy)
        if (hw != null) {
            drawHandwriting(canvas, hw, rect, d, true)
        } else {
            val fd = d.copy(ink = if (d.ink == InkStyle.CINNABAR) InkStyle.BLACK else d.ink)
            // 字格 1.3 格，字号略大
            val u = rect.width() / FU_BOX
            setupInk(fd, u * 1.42f, cy - half, cy + half, true)
            drawGlyph(canvas, '福', cx, cy)
        }
        canvas.restore()
    }

    /**
     * 手写墨迹按创作页选的墨色上色：保留笔画的浓淡与飞白（透明度），只换颜色。
     * 红纸上选朱砂会看不清，和字体字一样改用墨色；泥金用金色渐变。
     */
    private fun drawHandwriting(canvas: Canvas, hw: Bitmap, rect: RectF, d: CoupletDesign, red: Boolean) {
        val ink = if (d.ink == InkStyle.CINNABAR && red) InkStyle.BLACK else d.ink
        when (ink) {
            InkStyle.BLACK -> {
                inkPaint.colorFilter = tint(0x14, 0x12, 0x10)
                canvas.drawBitmap(hw, null, rect, inkPaint)
            }
            InkStyle.CINNABAR -> {
                inkPaint.colorFilter = tint(0xB8, 0x24, 0x1C)
                canvas.drawBitmap(hw, null, rect, inkPaint)
            }
            InkStyle.GOLD -> {
                val u = min(rect.width(), rect.height()) / 1.25f
                // 先画一层浅浅的暗影，金字才有浮在纸上的感觉
                inkPaint.colorFilter = tint(0x50, 0x14, 0x00)
                inkPaint.alpha = 90
                canvas.save()
                canvas.translate(u * 0.012f, u * 0.016f)
                canvas.drawBitmap(hw, null, rect, inkPaint)
                canvas.restore()
                inkPaint.alpha = 255
                val sc = canvas.saveLayer(rect, null)
                inkPaint.colorFilter = null
                canvas.drawBitmap(hw, null, rect, inkPaint)
                goldPaint.shader = LinearGradient(
                    0f, rect.top, 0f, rect.top + u,
                    intArrayOf(Color.rgb(0xF8, 0xE6, 0xA6), Color.rgb(0xC9, 0x97, 0x3B), Color.rgb(0xF2, 0xD8, 0x8A), Color.rgb(0xB0, 0x80, 0x2C)),
                    floatArrayOf(0f, 0.45f, 0.7f, 1f), Shader.TileMode.MIRROR,
                )
                canvas.drawRect(rect, goldPaint)
                goldPaint.shader = null
                canvas.restoreToCount(sc)
            }
        }
        inkPaint.colorFilter = null
    }

    private fun tint(r: Int, g: Int, b: Int) = ColorMatrixColorFilter(
        ColorMatrix(
            floatArrayOf(
                0f, 0f, 0f, 0f, r.toFloat(),
                0f, 0f, 0f, 0f, g.toFloat(),
                0f, 0f, 0f, 0f, b.toFloat(),
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )

    companion object {
        const val FU_BOX = 2.6f
        val GOLD = PaperArt.GOLD
    }
}
