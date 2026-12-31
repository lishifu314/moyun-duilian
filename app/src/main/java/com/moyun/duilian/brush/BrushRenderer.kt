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
    var canvas: Canvas,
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

    /** 自上次 resetDirty 以来画到的范围（像素），用于只刷新碰到的图块。 */
    val dirty = RectF()
    private var dirtyEmpty = true

    fun resetDirty() {
        dirtyEmpty = true
        dirty.setEmpty()
    }

    private fun markDirty(x: Float, y: Float, r: Float) {
        val rr = r * 1.3f + 2f
        if (dirtyEmpty) {
            dirty.set(x - rr, y - rr, x + rr, y + rr)
            dirtyEmpty = false
        } else {
            dirty.union(x - rr, y - rr, x + rr, y + rr)
        }
    }

    /** 当前笔锋末端，用于画预测墨。 */
    val tipX get() = prevRawX
    val tipY get() = prevRawY
    val tipWidth get() = prevW
    val started get() = count > 0

    /**
     * 预测墨：从笔尖到预测点画一段实心墨，不改变笔的状态、不耗墨。
     * 直接画在屏幕画布上，下一帧自动消失。
     */
    fun previewTo(target: Canvas, xs: FloatArray, ys: FloatArray, n: Int) {
        if (count == 0 || n == 0) return
        paint.color = withAlpha(ink.color, ink.alpha * (0.55f + 0.45f * min(1f, inkLeft * 2.2f)))
        var px = prevRawX
        var py = prevRawY
        val r = max(0.5f, prevW / 2f)
        for (k in 0 until n) {
            val d = hypot(xs[k] - px, ys[k] - py)
            val steps = max(1, (d / max(0.8f, r * 0.3f)).toInt())
            for (i in 1..steps) {
                val f = i / steps.toFloat()
                target.drawCircle(px + (xs[k] - px) * f, py + (ys[k] - py) * f, r, paint)
            }
            px = xs[k]; py = ys[k]
        }
    }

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

    private fun stamp(x: Float, y: Float, w0: Float, along: Float) {
        if (w0 < 0.3f) return
        // 手腕的细微抖动：宽度沿笔画缓慢起伏，边缘不会像尺子画的一样平
        val wobble = smoothNoise(0, along / max(6f, maxW * 0.9f)) - 0.5f
        val w = w0 * (1f + wobble * 0.07f)
        val r = w / 2f
        markDirty(x, y, r)
        val wet = inkLeft
        val dry = ((0.42f - wet) / 0.42f).coerceIn(0f, 1f)
        val baseAlpha = ink.alpha * (0.55f + 0.45f * min(1f, wet * 2.2f))
        val nx = -sin(lastAngle)
        val ny = cos(lastAngle)

        // 洇墨：宣纸 + 墨足 + 慢，边缘一圈不规则的淡晕
        if (bleed && wet > 0.55f && speed < 0.35f && ink != InkTone.GOLD) {
            paint.color = withAlpha(ink.color, 0.045f * baseAlpha)
            canvas.drawCircle(x, y, r * 1.2f, paint)
            val k = (along / max(2f, r * 0.5f)).toInt()
            val a = bristleNoise[(k * 7).mod(bristleNoise.size)] * 6.283f
            paint.color = withAlpha(ink.color, 0.06f * baseAlpha)
            canvas.drawCircle(x + cos(a) * r * 1.05f, y + sin(a) * r * 1.05f, r * 0.32f, paint)
        }

        if (dry < 0.05f) {
            // 笔肚：略小于笔宽，外缘交给笔毫画，于是边上有一丝丝毫纹
            paint.color = withAlpha(ink.color, baseAlpha)
            canvas.drawCircle(x, y, r * 0.9f, paint)
            val br = max(0.5f, r * 2f / brush.bristles * 0.75f)
            paint.color = withAlpha(ink.color, baseAlpha * 0.92f)
            val phase = along / max(4f, r * 0.7f)
            for (i in 0 until brush.bristles) {
                val off = bristleOffset[i]
                if (off > -0.3f && off < 0.3f) continue
                // 外侧的毫偶尔不着纸，留下极细的缝
                if (smoothNoise(i, phase) < 0.12f) continue
                val o = off * w * 1.02f
                canvas.drawCircle(x + nx * o, y + ny * o, br, paint)
            }
            // 墨在笔画中间略薄、边缘积得厚：中线一层稍浅的墨色
            core(x, y, r)
            return
        }

        // 飞白：笔毫逐根绘制，每根是否沾墨由沿笔画方向连续的噪声决定，形成丝状留白
        if (dry < 0.9f) {
            paint.color = withAlpha(ink.color, baseAlpha * (1f - dry) * 0.55f)
            canvas.drawCircle(x, y, r * (1f - dry * 0.5f), paint)
        }
        val br = max(0.6f, r * 2f / brush.bristles * 0.9f)
        paint.color = withAlpha(ink.color, min(1f, baseAlpha * 1.05f))
        val phase = along / max(4f, r * 0.9f)
        for (i in 0 until brush.bristles) {
            val noise = smoothNoise(i, phase)
            if (noise < dry * 0.92f) continue
            val o = bristleOffset[i] * w
            // 干笔时毫尖蹭纸，粗细不一
            canvas.drawCircle(x + nx * o, y + ny * o, br * (0.6f + noise * 0.6f), paint)
        }
    }

    /** 笔画中线稍浅的一层，墨色有了厚薄；泥金在中线是亮光，像金粉的反光。 */
    private fun core(x: Float, y: Float, r: Float) {
        val (c, a) = when (ink) {
            InkTone.THICK -> 0xFF2C2824.toInt() to 0.16f
            InkTone.LIGHT -> 0xFF6B6760.toInt() to 0.22f
            InkTone.CINNABAR -> 0xFFD8432C.toInt() to 0.22f
            InkTone.GOLD -> 0xFFF7E6A8.toInt() to 0.34f
        }
        paint.color = withAlpha(c, a)
        canvas.drawCircle(x, y, r * 0.5f, paint)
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

/** 印章：白文方印，带一点残破感。x、y 为中心，size 为边长（像素）。 */
object SealPainter {
    fun draw(canvas: Canvas, x: Float, y: Float, size: Float, text: String, seed: Int, typeface: Typeface) {
        val rnd = Random(seed)
        val half = size / 2f
        canvas.save()
        canvas.rotate((rnd.nextFloat() - 0.5f) * 4f, x, y)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(228, 0xC0, 0x22, 0x1A)
        val rect = RectF(x - half, y - half, x + half, y + half)
        canvas.drawRoundRect(rect, half * 0.08f, half * 0.08f, p)
        val chars = text.take(4)
        p.color = Color.rgb(0xF5, 0xEE, 0xDC)
        p.typeface = typeface
        p.textAlign = Paint.Align.CENTER
        fun put(ch: Char, cx: Float, cy: Float) {
            val fm = p.fontMetrics
            canvas.drawText(ch.toString(), cx, cy - (fm.ascent + fm.descent) / 2, p)
        }
        when (chars.length) {
            0 -> Unit
            1 -> { p.textSize = size * 0.78f; put(chars[0], x, y) }
            2 -> {
                p.textSize = size * 0.44f
                put(chars[0], x, y - half * 0.45f)
                put(chars[1], x, y + half * 0.45f)
            }
            else -> {
                // 三四字：右列先读，自上而下
                p.textSize = size * 0.42f
                val pos = listOf(
                    x + half * 0.45f to y - half * 0.45f,
                    x + half * 0.45f to y + half * 0.45f,
                    x - half * 0.45f to y - half * 0.45f,
                    x - half * 0.45f to y + half * 0.45f,
                )
                for ((i, ch) in chars.withIndex()) put(ch, pos[i].first, pos[i].second)
            }
        }
        // 钤印时的不均匀
        p.color = Color.argb(150, 0xF5, 0xEE, 0xDC)
        for (i in 0 until 40) {
            canvas.drawCircle(rect.left + rnd.nextFloat() * rect.width(), rect.top + rnd.nextFloat() * rect.height(), size * 0.006f * (1 + rnd.nextFloat() * 2), p)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = size * 0.02f
        p.color = Color.argb(60, 0xF5, 0xEE, 0xDC)
        canvas.drawRoundRect(rect, half * 0.08f, half * 0.08f, p)
        canvas.restore()
    }
}
