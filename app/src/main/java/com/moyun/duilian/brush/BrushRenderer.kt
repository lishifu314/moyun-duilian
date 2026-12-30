package com.moyun.duilian.brush

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * 毛笔笔触模型。
 *
 * - 粗细：手写笔用压力；手指用速度（越快越细），并做平滑，起笔略顿、收笔出锋。
 * - 墨量：每走一段消耗墨，墨少时笔毫分叉出现「飞白」，墨尽则只剩干擦痕。
 * - 晕染：宣纸上慢行且墨足时，边缘有一圈淡淡的洇墨。
 *
 * 每一笔按插值后的轨迹「盖印」圆形笔肚，墨少时改为按笔毫逐根绘制。
 * StrokeBuilder 增量处理新点，只画新增的一小段，所以写长笔画也不会越写越卡。
 */
class StrokeBuilder(
    private val canvas: Canvas,
    val brush: BrushType,
    val ink: InkTone,
    private val density: Float,
    startInk: Float,
    seed: Int,
    private val bleed: Boolean,
) {
    var inkLeft: Float = startInk
        private set

    private val rnd = Random(seed)
    private val maxW = brush.sizeDp * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bristleNoise = FloatArray(brush.bristles * 64) { rnd.nextFloat() }
    private val bristleOffset = FloatArray(brush.bristles) { i ->
        val base = if (brush.bristles == 1) 0f else i / (brush.bristles - 1f) - 0.5f
        base + (rnd.nextFloat() - 0.5f) * 0.06f
    }

    private var lastX = 0f
    private var lastY = 0f
    private var lastT = 0L
    private var width = 0f
    private var travelled = 0f
    private var count = 0
    private var speed = 0f

    // 二次贝塞尔平滑用：上一个中点与上一个原始点
    private var prevMidX = 0f
    private var prevMidY = 0f
    private var prevRawX = 0f
    private var prevRawY = 0f
    private var prevW = 0f
    private var lastAngle = 0f

    fun add(p: InkPoint) {
        if (count == 0) {
            lastX = p.x; lastY = p.y; lastT = p.t
            prevRawX = p.x; prevRawY = p.y; prevMidX = p.x; prevMidY = p.y
            width = targetWidth(p, 0f) * 0.75f
            prevW = width
            // 起笔：轻轻一顿，墨点略圆
            stamp(p.x, p.y, width * 0.9f, 0f)
            count = 1
            return
        }
        val dx = p.x - prevRawX
        val dy = p.y - prevRawY
        val dist = hypot(dx, dy)
        if (dist < 0.6f) return
        val dt = max(1L, p.t - lastT).toFloat()
        val v = dist / dt // px/ms
        speed += (v - speed) * 0.35f
        val target = targetWidth(p, speed)
        width += (target - width) * if (p.pressure >= 0) 0.5f else 0.22f

        val midX = (prevRawX + p.x) / 2f
        val midY = (prevRawY + p.y) / 2f
        drawQuad(prevMidX, prevMidY, prevRawX, prevRawY, midX, midY, prevW, width)
        prevMidX = midX; prevMidY = midY
        prevRawX = p.x; prevRawY = p.y
        prevW = width
        lastT = p.t
        lastAngle = atan2(dy, dx)
        count++
    }

    /** 收笔：补完最后半段，速度快时拉出锋尖。 */
    fun finish() {
        if (count == 0) return
        drawQuad(prevMidX, prevMidY, prevRawX, prevRawY, prevRawX, prevRawY, prevW, prevW)
        val fast = speed > 0.9f
        if (fast) {
            val len = min(maxW * 1.6f, speed * 18f * density / 2.6f)
            val steps = max(4, (len / max(1f, prevW * 0.18f)).toInt())
            for (i in 1..steps) {
                val f = i / steps.toFloat()
                val x = prevRawX + cos(lastAngle) * len * f
                val y = prevRawY + sin(lastAngle) * len * f
                stamp(x, y, prevW * (1f - f).pow(1.4f), len * f)
            }
        }
    }

    private fun targetWidth(p: InkPoint, v: Float): Float {
        val soft = brush.softness
        return if (p.pressure >= 0f) {
            // 手写笔：压力 0.05..1 映射到 25%..100%
            val pr = p.pressure.coerceIn(0.05f, 1f)
            maxW * (0.22f + 0.78f * pr.pow(1.25f))
        } else {
            // 手指：速度越快越细，软笔变化大
            val f = (1.15f - v * 0.55f * soft).coerceIn(0.28f, 1.0f)
            maxW * f
        }
    }

    private fun drawQuad(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float, w0: Float, w1: Float) {
        val approx = hypot(cx - x0, cy - y0) + hypot(x1 - cx, y1 - cy)
        if (approx < 0.01f) return
        val step = max(0.8f, min(w0, w1) * 0.16f)
        val n = max(1, (approx / step).toInt())
        var px = x0
        var py = y0
        for (i in 1..n) {
            val t = i / n.toFloat()
            val mt = 1 - t
            val x = mt * mt * x0 + 2 * mt * t * cx + t * t * x1
            val y = mt * mt * y0 + 2 * mt * t * cy + t * t * y1
            val w = w0 + (w1 - w0) * t
            val seg = hypot(x - px, y - py)
            travelled += seg
            consume(seg, w)
            stamp(x, y, w, travelled)
            px = x; py = y
        }
    }

    private fun consume(seg: Float, w: Float) {
        // 粗笔费墨；满墨大约能写 3~6 个大字
        val cost = seg * w / (maxW * maxW * 260f * brush.capacity)
        inkLeft = max(0f, inkLeft - cost)
    }

    private fun stamp(x: Float, y: Float, w: Float, along: Float) {
        if (w < 0.3f) return
        val r = w / 2f
        val wet = inkLeft
        val dry = ((0.42f - wet) / 0.42f).coerceIn(0f, 1f)
        val baseAlpha = ink.alpha * (0.55f + 0.45f * min(1f, wet * 2.2f))

        // 洇墨：宣纸 + 墨足 + 慢
        if (bleed && wet > 0.55f && speed < 0.35f && ink != InkTone.GOLD) {
            paint.color = withAlpha(ink.color, 0.05f * baseAlpha)
            canvas.drawCircle(x, y, r * 1.22f, paint)
        }

        if (dry < 0.05f) {
            paint.color = withAlpha(ink.color, baseAlpha)
            canvas.drawCircle(x, y, r, paint)
            return
        }

        // 飞白：笔毫逐根绘制，每根是否沾墨由沿笔画方向连续的噪声决定，形成丝状留白
        if (dry < 0.9f) {
            paint.color = withAlpha(ink.color, baseAlpha * (1f - dry) * 0.55f)
            canvas.drawCircle(x, y, r * (1f - dry * 0.5f), paint)
        }
        val nx = -sin(lastAngle)
        val ny = cos(lastAngle)
        val br = max(0.6f, r * 2f / brush.bristles * 0.9f)
        paint.color = withAlpha(ink.color, min(1f, baseAlpha * 1.05f))
        val phase = along / max(4f, r * 0.9f)
        for (i in 0 until brush.bristles) {
            val noise = smoothNoise(i, phase)
            if (noise < dry * 0.92f) continue
            val o = bristleOffset[i] * w
            canvas.drawCircle(x + nx * o, y + ny * o, br, paint)
        }
    }

    private fun smoothNoise(bristle: Int, phase: Float): Float {
        val i0 = phase.toInt()
        val f = phase - i0
        val base = bristle * 64
        val a = bristleNoise[base + (i0 and 63)]
        val b = bristleNoise[base + ((i0 + 1) and 63)]
        val s = f * f * (3 - 2 * f)
        return a + (b - a) * s
    }

    private fun withAlpha(color: Int, a: Float): Int =
        Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))
}

/** 绘制宣纸/红纸底与字格。 */
object PaperPainter {
    fun draw(canvas: Canvas, w: Int, h: Int, paper: WritePaper, grid: GridStyle, cell: Float, density: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (paper) {
            WritePaper.XUAN -> canvas.drawColor(Color.rgb(0xF5, 0xEE, 0xDC))
            WritePaper.RED, WritePaper.SAJIN -> canvas.drawColor(Color.rgb(0xBE, 0x24, 0x1E))
        }
        val rnd = Random(42)
        // 纤维纹理
        val fibers = (w * h / 900).coerceAtMost(12000)
        p.strokeWidth = max(1f, density * 0.5f)
        for (i in 0 until fibers) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            val a = rnd.nextFloat() * 6.283f
            val l = density * (2f + rnd.nextFloat() * 6f)
            p.color = if (paper == WritePaper.XUAN) Color.argb(14, 120, 90, 40) else Color.argb(16, 255, 220, 200)
            canvas.drawLine(x, y, x + cos(a) * l, y + sin(a) * l, p)
        }
        if (paper == WritePaper.SAJIN) {
            for (i in 0 until (w * h / 5000).coerceAtMost(2500)) {
                val x = rnd.nextFloat() * w
                val y = rnd.nextFloat() * h
                val s = density * (0.6f + rnd.nextFloat() * rnd.nextFloat() * 4f)
                p.color = Color.argb(150 + rnd.nextInt(90), 0xE8, 0xC4, 0x62)
                canvas.drawRect(x, y, x + s * (0.6f + rnd.nextFloat()), y + s, p)
            }
        }
        if (grid == GridStyle.NONE) return
        val lineColor = if (paper == WritePaper.XUAN) Color.argb(110, 0xC0, 0x3A, 0x2B) else Color.argb(110, 0xF2, 0xD0, 0x8C)
        p.color = lineColor
        p.style = Paint.Style.STROKE
        val cols = max(1, (w / cell).toInt())
        val rows = max(1, (h / cell).toInt())
        val ox = (w - cols * cell) / 2f
        val oy = (h - rows * cell) / 2f
        val dash = android.graphics.DashPathEffect(floatArrayOf(density * 4, density * 4), 0f)
        for (r in 0 until rows) for (c in 0 until cols) {
            val rect = RectF(ox + c * cell, oy + r * cell, ox + (c + 1) * cell, oy + (r + 1) * cell)
            p.pathEffect = null
            p.strokeWidth = density * 1.2f
            canvas.drawRect(rect, p)
            p.pathEffect = dash
            p.strokeWidth = density * 0.8f
            when (grid) {
                GridStyle.TIAN, GridStyle.MI -> {
                    canvas.drawLine(rect.centerX(), rect.top, rect.centerX(), rect.bottom, p)
                    canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), p)
                    if (grid == GridStyle.MI) {
                        canvas.drawLine(rect.left, rect.top, rect.right, rect.bottom, p)
                        canvas.drawLine(rect.right, rect.top, rect.left, rect.bottom, p)
                    }
                }
                GridStyle.JIU -> {
                    for (k in 1..2) {
                        val fx = rect.left + rect.width() * k / 3f
                        val fy = rect.top + rect.height() * k / 3f
                        canvas.drawLine(fx, rect.top, fx, rect.bottom, p)
                        canvas.drawLine(rect.left, fy, rect.right, fy, p)
                    }
                }
                GridStyle.NONE -> Unit
            }
        }
        p.pathEffect = null
    }

    /** 临摹字：在每个格子里画浅色的范字。 */
    fun drawTrace(canvas: Canvas, w: Int, h: Int, text: String, typeface: Typeface, cell: Float, paper: WritePaper) {
        if (text.isEmpty()) return
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            textSize = cell * 0.82f
            color = if (paper == WritePaper.XUAN) Color.argb(46, 40, 30, 20) else Color.argb(60, 255, 230, 200)
        }
        val cols = max(1, (w / cell).toInt())
        val rows = max(1, (h / cell).toInt())
        val ox = (w - cols * cell) / 2f
        val oy = (h - rows * cell) / 2f
        val fm = p.fontMetrics
        // 竖排，从右往左，与传统书写方向一致
        var idx = 0
        for (c in cols - 1 downTo 0) for (r in 0 until rows) {
            if (idx >= text.length) return
            val cx = ox + (c + 0.5f) * cell
            val cy = oy + (r + 0.5f) * cell
            canvas.drawText(text[idx].toString(), cx, cy - (fm.ascent + fm.descent) / 2f, p)
            idx++
        }
    }
}

/** 印章：朱文方印，带一点残破感。 */
object SealPainter {
    fun draw(canvas: Canvas, s: SealRecord, typeface: Typeface) {
        val rnd = Random(s.seed)
        val half = s.sizePx / 2f
        canvas.save()
        canvas.rotate((rnd.nextFloat() - 0.5f) * 4f, s.x, s.y)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(225, 0xC0, 0x22, 0x1A)
        val rect = RectF(s.x - half, s.y - half, s.x + half, s.y + half)
        canvas.drawRoundRect(rect, half * 0.08f, half * 0.08f, p)
        // 白文：在红底上用纸色写字
        val chars = s.text.take(4)
        p.color = Color.rgb(0xF5, 0xEE, 0xDC)
        p.typeface = typeface
        p.textAlign = Paint.Align.CENTER
        val fm0 = { pp: Paint -> pp.fontMetrics }
        when (chars.length) {
            1 -> {
                p.textSize = s.sizePx * 0.78f
                val fm = fm0(p)
                canvas.drawText(chars, s.x, s.y - (fm.ascent + fm.descent) / 2, p)
            }
            2 -> {
                p.textSize = s.sizePx * 0.44f
                val fm = fm0(p)
                // 竖排，从上到下
                canvas.drawText(chars[0].toString(), s.x, s.y - half * 0.45f - (fm.ascent + fm.descent) / 2, p)
                canvas.drawText(chars[1].toString(), s.x, s.y + half * 0.45f - (fm.ascent + fm.descent) / 2, p)
            }
            else -> {
                // 三四字：右列先读，自上而下
                p.textSize = s.sizePx * 0.42f
                val fm = fm0(p)
                val pos = listOf(
                    Pair(s.x + half * 0.45f, s.y - half * 0.45f),
                    Pair(s.x + half * 0.45f, s.y + half * 0.45f),
                    Pair(s.x - half * 0.45f, s.y - half * 0.45f),
                    Pair(s.x - half * 0.45f, s.y + half * 0.45f),
                )
                for ((i, ch) in chars.withIndex()) {
                    val (x, y) = pos[i]
                    canvas.drawText(ch.toString(), x, y - (fm.ascent + fm.descent) / 2, p)
                }
            }
        }
        // 残破：随机擦掉一些小点，像钤印时的不均匀
        p.color = Color.argb(150, 0xF5, 0xEE, 0xDC)
        for (i in 0 until 40) {
            val x = rect.left + rnd.nextFloat() * rect.width()
            val y = rect.top + rnd.nextFloat() * rect.height()
            canvas.drawCircle(x, y, s.sizePx * 0.006f * (1 + rnd.nextFloat() * 2), p)
        }
        // 边缘略微虚化
        p.style = Paint.Style.STROKE
        p.strokeWidth = s.sizePx * 0.02f
        p.color = Color.argb(60, 0xF5, 0xEE, 0xDC)
        canvas.drawRoundRect(rect, half * 0.08f, half * 0.08f, p)
        canvas.restore()
    }
}
