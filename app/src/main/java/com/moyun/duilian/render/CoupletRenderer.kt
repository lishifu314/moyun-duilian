package com.moyun.duilian.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.moyun.duilian.core.PingzeChecker
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * 用 android.graphics 绘制对联。预览（Compose 画布）和导出（Bitmap）共用同一套代码，
 * 所以看到的就是导出的。
 *
 * 版式：横批居上；面对大门时上联在右、下联在左；福字斗方居中。
 */
class CoupletRenderer(private val typeface: Typeface) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val path = Path()

    private data class Metrics(val n: Int, val hLen: Int, val hasH: Boolean, val hasFu: Boolean) {
        val stripW = 1.25f
        val margin = 0.6f
        val vH get() = n + 0.9f
        val hH get() = 1.25f
        val hW get() = hLen + 0.9f
        val widthUnits get() = max(2 * stripW + 2 * margin + if (hasFu) 2.8f else 1.6f, if (hasH) hW + 2 * margin else 0f)
        val heightUnits get() = margin + (if (hasH) hH + 0.5f else 0f) + vH + margin
    }

    private fun metrics(d: CoupletDesign): Metrics {
        val up = PingzeChecker.clean(d.upper)
        val down = PingzeChecker.clean(d.lower)
        val h = PingzeChecker.clean(d.horizontal)
        return Metrics(max(1, max(up.length, down.length)), h.length, h.isNotEmpty(), d.showFu)
    }

    /** 整幅作品的宽高比（宽 / 高），用于决定预览和导出尺寸。 */
    fun aspectRatio(d: CoupletDesign): Float {
        val m = metrics(d)
        return m.widthUnits / m.heightUnits
    }

    /** 在给定画布区域内居中绘制整幅对联。 */
    fun drawAll(canvas: Canvas, width: Float, height: Float, d: CoupletDesign, background: Int? = null) {
        val m = metrics(d)
        val u = min(width / m.widthUnits, height / m.heightUnits)
        val contentW = m.widthUnits * u
        val contentH = m.heightUnits * u
        val left = (width - contentW) / 2f
        val top = (height - contentH) / 2f
        if (background != null) canvas.drawColor(background)

        var y = top + m.margin * u
        val up = PingzeChecker.clean(d.upper)
        val down = PingzeChecker.clean(d.lower)
        val h = PingzeChecker.clean(d.horizontal)

        if (m.hasH) {
            val hw = m.hW * u
            val rect = RectF(left + (contentW - hw) / 2f, y, left + (contentW + hw) / 2f, y + m.hH * u)
            drawStrip(canvas, rect, d, seed = 3)
            drawHorizontalText(canvas, rect, h, u, d)
            y += (m.hH + 0.5f) * u
        }

        val sw = m.stripW * u
        val vh = m.vH * u
        val rightRect = RectF(left + contentW - m.margin * u - sw, y, left + contentW - m.margin * u, y + vh)
        val leftRect = RectF(left + m.margin * u, y, left + m.margin * u + sw, y + vh)
        // 上联在右，下联在左
        drawStrip(canvas, rightRect, d, seed = 1)
        drawVerticalText(canvas, rightRect, up, u, d)
        drawStrip(canvas, leftRect, d, seed = 2)
        drawVerticalText(canvas, leftRect, down, u, d)

        if (m.hasFu) {
            val cx = left + contentW / 2f
            val cy = y + min(vh * 0.32f, 2.2f * u)
            drawFu(canvas, cx, cy, 0.95f * u, d)
        }
    }

    /** 单独绘制一个部件，cell 为每个字格的像素大小。返回新建的 Bitmap。 */
    fun renderPart(d: CoupletDesign, part: CoupletPart, cell: Int = 360): Bitmap {
        val u = cell.toFloat()
        val up = PingzeChecker.clean(d.upper)
        val down = PingzeChecker.clean(d.lower)
        val h = PingzeChecker.clean(d.horizontal)
        return when (part) {
            CoupletPart.ALL -> {
                val ratio = aspectRatio(d)
                val hPx = (metrics(d).heightUnits * u).toInt()
                val wPx = (hPx * ratio).toInt()
                Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888).also {
                    drawAll(Canvas(it), wPx.toFloat(), hPx.toFloat(), d, background = Color.rgb(0xF3, 0xEB, 0xDD))
                }
            }
            CoupletPart.UPPER, CoupletPart.LOWER -> {
                val s = if (part == CoupletPart.UPPER) up else down
                val w = (1.25f * u).toInt()
                val hh = ((max(1, s.length) + 0.9f) * u).toInt()
                Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888).also {
                    val c = Canvas(it)
                    val r = RectF(0f, 0f, w.toFloat(), hh.toFloat())
                    drawStrip(c, r, d, seed = if (part == CoupletPart.UPPER) 1 else 2, shadow = false)
                    drawVerticalText(c, r, s, u, d)
                }
            }
            CoupletPart.HORIZONTAL -> {
                val w = ((max(1, h.length) + 0.9f) * u).toInt()
                val hh = (1.25f * u).toInt()
                Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888).also {
                    val c = Canvas(it)
                    val r = RectF(0f, 0f, w.toFloat(), hh.toFloat())
                    drawStrip(c, r, d, seed = 3, shadow = false)
                    drawHorizontalText(c, r, h, u, d)
                }
            }
            CoupletPart.FU -> {
                val size = (3.2f * u).toInt()
                Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
                    drawFu(Canvas(it), size / 2f, size / 2f, u * 1.1f, d, shadow = false)
                }
            }
        }
    }

    // ---------------------------------------------------------------- 纸

    private fun drawStrip(canvas: Canvas, r: RectF, d: CoupletDesign, seed: Int, shadow: Boolean = true) {
        val u = min(r.width(), r.height())
        if (shadow) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(46, 60, 30, 10)
            canvas.drawRect(r.left + u * 0.05f, r.top + u * 0.07f, r.right + u * 0.05f, r.bottom + u * 0.07f, paint)
        }
        fillPaper(canvas, r, d.paper, seed)
        when (d.paper) {
            PaperStyle.MIAOJIN -> {
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.color = GOLD
                paint.strokeWidth = u * 0.035f
                val i1 = u * 0.08f
                canvas.drawRect(r.left + i1, r.top + i1, r.right - i1, r.bottom - i1, paint)
                paint.strokeWidth = u * 0.012f
                val i2 = u * 0.13f
                canvas.drawRect(r.left + i2, r.top + i2, r.right - i2, r.bottom - i2, paint)
                paint.style = Paint.Style.FILL
            }
            PaperStyle.SAJIN -> sprinkleGold(canvas, r, seed)
            else -> Unit
        }
    }

    private fun fillPaper(canvas: Canvas, r: RectF, style: PaperStyle, seed: Int) {
        paint.style = Paint.Style.FILL
        if (style.red) {
            paint.shader = LinearGradient(r.left, r.top, r.right, r.bottom, Color.rgb(0xC8, 0x2A, 0x22), Color.rgb(0xA3, 0x18, 0x16), Shader.TileMode.CLAMP)
        } else {
            paint.shader = LinearGradient(r.left, r.top, r.right, r.bottom, Color.rgb(0xF6, 0xEE, 0xDA), Color.rgb(0xEA, 0xDD, 0xC0), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(r, paint)
        paint.shader = null
        // 纸纹：细小的明暗斑点
        val rnd = Random(seed * 7919 + style.ordinal)
        val count = (r.width() * r.height() / 260f).toInt().coerceAtMost(9000)
        val dot = max(1f, min(r.width(), r.height()) * 0.006f)
        for (i in 0 until count) {
            val x = r.left + rnd.nextFloat() * r.width()
            val y = r.top + rnd.nextFloat() * r.height()
            paint.color = if (rnd.nextBoolean()) Color.argb(18, 255, 255, 255) else Color.argb(16, 60, 0, 0)
            canvas.drawCircle(x, y, dot * (0.5f + rnd.nextFloat()), paint)
        }
    }

    private fun sprinkleGold(canvas: Canvas, r: RectF, seed: Int) {
        val rnd = Random(seed * 104729)
        val unit = min(r.width(), r.height())
        val count = (r.width() * r.height() / (unit * unit) * 26).toInt().coerceIn(12, 900)
        paint.style = Paint.Style.FILL
        for (i in 0 until count) {
            val cx = r.left + rnd.nextFloat() * r.width()
            val cy = r.top + rnd.nextFloat() * r.height()
            val s = unit * (0.012f + rnd.nextFloat() * rnd.nextFloat() * 0.05f)
            path.reset()
            val sides = 4 + rnd.nextInt(3)
            for (k in 0 until sides) {
                val a = (k * 2 * Math.PI / sides + rnd.nextFloat() * 0.8).toFloat()
                val rr = s * (0.6f + rnd.nextFloat() * 0.6f)
                val px = cx + rr * kotlin.math.cos(a)
                val py = cy + rr * kotlin.math.sin(a)
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            paint.color = Color.argb(150 + rnd.nextInt(100), 0xE8, 0xC2 + rnd.nextInt(20), 0x5A + rnd.nextInt(30))
            canvas.drawPath(path, paint)
        }
    }

    // ---------------------------------------------------------------- 字

    private fun setupInk(d: CoupletDesign, size: Float, top: Float, bottom: Float) {
        textPaint.typeface = typeface
        textPaint.textSize = size
        textPaint.shader = null
        when (d.ink) {
            InkStyle.BLACK -> textPaint.color = if (d.paper.red) Color.rgb(0x14, 0x12, 0x10) else Color.rgb(0x1A, 0x18, 0x15)
            // 红纸上写朱砂看不见，自动改用墨色
            InkStyle.CINNABAR -> textPaint.color = if (d.paper.red) Color.rgb(0x14, 0x12, 0x10) else Color.rgb(0xB8, 0x24, 0x1C)
            InkStyle.GOLD -> {
                textPaint.color = Color.WHITE
                textPaint.shader = LinearGradient(
                    0f, top, 0f, bottom,
                    intArrayOf(Color.rgb(0xF8, 0xE6, 0xA6), Color.rgb(0xC9, 0x97, 0x3B), Color.rgb(0xF2, 0xD8, 0x8A), Color.rgb(0xB0, 0x80, 0x2C)),
                    floatArrayOf(0f, 0.45f, 0.7f, 1f),
                    Shader.TileMode.MIRROR,
                )
            }
        }
    }

    private fun drawGlyph(canvas: Canvas, ch: Char, cx: Float, cy: Float) {
        val fm = textPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(ch.toString(), cx, baseline, textPaint)
    }

    private fun drawVerticalText(canvas: Canvas, r: RectF, s: String, u: Float, d: CoupletDesign) {
        if (s.isEmpty()) return
        val usable = r.height() - 0.9f * u
        val cell = min(u, usable / s.length)
        val startY = r.top + (r.height() - cell * s.length) / 2f
        val cx = r.centerX()
        for ((i, ch) in s.withIndex()) {
            val cy = startY + cell * (i + 0.5f)
            setupInk(d, cell * 0.84f, cy - cell / 2, cy + cell / 2)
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
            setupInk(d, cell * 0.84f, cy - cell / 2, cy + cell / 2)
            drawGlyph(canvas, ch, cx, cy)
        }
    }

    private fun drawFu(canvas: Canvas, cx: Float, cy: Float, half: Float, d: CoupletDesign, shadow: Boolean = true) {
        // half 为斗方半边长，旋转 45° 成菱形
        canvas.save()
        canvas.rotate(45f, cx, cy)
        val r = RectF(cx - half, cy - half, cx + half, cy + half)
        val fd = d.copy(
            paper = if (d.paper.red) d.paper else PaperStyle.SAJIN,
            ink = if (d.ink == InkStyle.CINNABAR) InkStyle.BLACK else d.ink,
        )
        drawStrip(canvas, r, fd, seed = 4, shadow = shadow)
        canvas.restore()
        canvas.save()
        if (d.fuUpsideDown) canvas.rotate(180f, cx, cy)
        setupInk(fd, half * 1.55f, cy - half, cy + half)
        drawGlyph(canvas, '福', cx, cy)
        canvas.restore()
    }

    companion object {
        val GOLD = Color.rgb(0xE2, 0xB8, 0x5C)
    }
}
