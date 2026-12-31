package com.moyun.duilian.brush

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * 毛笔笔触模型。
 *
 * - 笔头：笔尖先触纸，压下后笔肚才铺开，笔尖拖在笔肚后面；起笔、转折、收笔的锋都由此而来。
 * - 粗细：手写笔用压力；手指用速度（越快越细）与停留时间（按住慢慢压开）。
 * - 墨量：每走一段消耗墨，墨少时笔毫分叉出现「飞白」，墨尽则只剩干擦痕。
 * - 晕染：宣纸上慢行且墨足时，边缘有一圈淡淡的洇墨。
 *
 * 每一笔按插值后的轨迹「盖印」笔尖到笔肚的水滴形，墨少时笔肚改为按笔毫逐根绘制。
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
    /** 笔锋粗细倍数（用户可调，1 = 这支笔的标准粗细）。 */
    sizeScale: Float = 1f,
    /** 墨色浓淡倍数（用户可调，1 = 这种墨的标准浓度）。 */
    inkStrength: Float = 1f,
) {
    var inkLeft: Float = startInk
        private set

    private val rnd = Random(seed)
    private val maxW = brush.sizeDp * density * sizeScale.coerceIn(0.3f, 3f)
    private val inkAlpha = (ink.alpha * inkStrength).coerceIn(0.12f, 1f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bristleNoise = FloatArray(brush.bristles * 64) { rnd.nextFloat() }
    private val bristleOffset = FloatArray(brush.bristles) { i ->
        val base = if (brush.bristles == 1) 0f else i / (brush.bristles - 1f) - 0.5f
        base + (rnd.nextFloat() - 0.5f) * 0.06f
    }

    private var lastX = 0f
    private var lastY = 0f
    private var lastT = 0L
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
        paint.color = withAlpha(ink.color, inkAlpha * (0.55f + 0.45f * min(1f, inkLeft * 2.2f)))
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

    // ---------------------------------------------------------------- 笔头物理
    //
    // 把毛笔看成：手（输入点）带着笔肚中心 H 走，笔尖 T 像拴在 H 后面的一缕毫，被拖着走。
    // depth 是笔压下去的程度（0 只是笔尖沾纸，1 是笔肚全压开）：
    //  - 手写笔：跟着压力走；手指：越慢压得越深，按住不动会慢慢压开。
    //  - 压下需要时间（毫要弯下去），所以刚碰纸只有一个小尖点，不会一落笔就是大圆点。
    // 每一步盖的印是笔肚圆与笔尖小圆的外包形（水滴形），于是起笔尖、转折有棱角、
    // 提笔时笔肚先离纸、笔尖最后离开，自然拉出锋。
    // 所有计算只用记录下来的点与时间，回放作品时和书写时一模一样。

    private var hx = 0f
    private var hy = 0f
    private var tx = 0f
    private var ty = 0f
    private var depth = 0f

    /** 笔头现在按下去多深（0 只碰纸，1 按到笔根），给运笔指点和震动用。 */
    val currentDepth: Float get() = depth

    /** 手指接触面积相对落笔时的倍数（0 = 设备不报告）。手指压得重，接触面变大，笔也压得深。 */
    private var contact = 0f
    /** 手写笔倾斜：笔毫铺向的方向乘倾斜程度（0..1）。 */
    private var leanX = 0f
    private var leanY = 0f
    private var vx = 0f
    private var vy = 0f
    private var lastPr = -1f
    private val hull = Path()

    private fun radius(d: Float): Float {
        val dd = d.coerceIn(0f, 1f)
        return maxW * 0.5f * (0.9f * dd.pow(0.85f) + 0.1f * min(1f, dd * 14f))
    }

    /** 笔尖能拖在笔肚后面多远：软毫、压得深就长。 */
    private fun contactLen(d: Float): Float = maxW * (0.32f + 0.62f * brush.softness) * d.coerceIn(0f, 1f).pow(0.7f)

    private fun targetDepth(pr: Float): Float {
        if (pr >= 0f) {
            val p = pr.coerceIn(0f, 1f)
            return 0.04f + 0.96f * p.pow(1.15f)
        }
        val vn = speed / max(0.5f, density) // dp/ms
        val press = if (contact > 0f) ((contact - 1f) * 0.8f).coerceIn(-0.25f, 0.3f) else 0f
        return (0.84f - vn * 0.34f * (0.5f + brush.softness) + press).coerceIn(0.2f, 0.96f)
    }

    private fun updateDepth(dt: Float, pr: Float, lifting: Boolean) {
        if (dt <= 0f) return
        val stylus = pr >= 0f
        val tgt = if (lifting) 0f else targetDepth(pr)
        val tau = when {
            lifting -> if (stylus) 18f else 26f
            // 手指：停着压得慢（轻点只是一小点），边走边压就快，起笔的尖不会拖太长
            tgt > depth -> if (stylus) 30f else 130f / (1f + speed / max(0.5f, density) * 5f)
            else -> if (stylus) 24f else 80f
        }
        depth += (tgt - depth) * (1f - exp(-dt / tau))
    }

    private fun updateTip(dt: Float) {
        val len = contactLen(depth)
        var dx = tx - hx
        var dy = ty - hy
        val dl = hypot(dx, dy)
        if (dl > len) {
            val k = if (dl > 1e-4f) len / dl else 0f
            dx *= k; dy *= k
            tx = hx + dx; ty = hy + dy
        }
        // 毫有弹性：停下时笔尖慢慢回到笔肚下面。笔杆放斜时（侧锋），笔毫倒向一边，笔尖停在那一侧
        val relax = (1f - exp(-dt / 240f)) * 0.6f
        val restX = hx + leanX * len * 0.9f
        val restY = hy + leanY * len * 0.9f
        tx += (restX - tx) * relax
        ty += (restY - ty) * relax
        if (leanX != 0f || leanY != 0f) {
            // 侧锋时笔毫贴着纸往倒的那一边铺：笔尖向那边拉得更快
            val pull = (1f - exp(-dt / 70f)) * hypot(leanX, leanY)
            tx += (restX - tx) * pull
            ty += (restY - ty) * pull
        }
    }

    /** 笔肚从当前位置走到 (x, y)，用时 dt 毫秒，途中按间距盖印。 */
    private fun moveTo(x: Float, y: Float, dt: Float, pr: Float, lifting: Boolean = false) {
        val dist = hypot(x - hx, y - hy)
        val spacing = max(0.7f, radius(depth) * 0.22f)
        val n = max(1, ceil(max(dist / spacing, dt / 12f)).toInt()).coerceAtMost(600)
        val sx = (x - hx) / n
        val sy = (y - hy) / n
        val sdt = dt / n
        val seg = hypot(sx, sy)
        if (seg > 0.01f) lastAngle = atan2(sy, sx)
        for (i in 1..n) {
            hx += sx; hy += sy
            updateDepth(sdt, pr, lifting)
            updateTip(sdt)
            travelled += seg
            val w = radius(depth) * 2f
            consume(seg + sdt * 0.02f * density, w)
            prevW = w
            footprint(travelled)
        }
    }

    fun add(p: InkPoint) {
        val t = if (count == 0) p.t else max(p.t, lastT)
        contact = p.contact
        leanX = p.leanX
        leanY = p.leanY
        if (count == 0) {
            lastX = p.x; lastY = p.y; lastT = t
            prevRawX = p.x; prevRawY = p.y; prevMidX = p.x; prevMidY = p.y
            hx = p.x; hy = p.y; tx = p.x; ty = p.y
            lastPr = p.pressure
            // 刚碰纸：只是笔尖一点
            depth = if (p.pressure >= 0f) min(0.08f, targetDepth(p.pressure)) else 0.05f
            prevW = radius(depth) * 2f
            footprint(0f)
            count = 1
            return
        }
        val dx = p.x - prevRawX
        val dy = p.y - prevRawY
        val dist = hypot(dx, dy)
        val dt = (t - lastT).toFloat()
        if (dist < 0.6f) {
            // 停笔不动：笔慢慢压下，墨往四周铺开
            if (dt > 0f) {
                speed *= exp(-dt / 60f)
                vx *= exp(-dt / 60f); vy *= exp(-dt / 60f)
                moveTo(hx, hy, dt, p.pressure)
                lastT = t
                lastPr = p.pressure
            }
            return
        }
        val dtc = max(1f, dt)
        val v = dist / dtc // px/ms
        speed += (v - speed) * 0.35f
        vx += (dx / dtc - vx) * 0.35f
        vy += (dy / dtc - vy) * 0.35f

        val midX = (prevRawX + p.x) / 2f
        val midY = (prevRawY + p.y) / 2f
        drawQuad(prevMidX, prevMidY, prevRawX, prevRawY, midX, midY, dt, lastPr, p.pressure)
        prevMidX = midX; prevMidY = midY
        prevRawX = p.x; prevRawY = p.y
        lastT = t
        lastPr = p.pressure
        count++
    }

    /** 收笔：手顺势再走一小段，笔肚离纸收拢，笔尖最后离开。快写拉出长锋，慢写收得圆。 */
    fun finish() {
        if (count == 0) return
        drawQuad(prevMidX, prevMidY, prevRawX, prevRawY, prevRawX, prevRawY, 8f, lastPr, lastPr)
        val maxTravel = maxW * 1.3f
        var gone = 0f
        var i = 0
        while (depth > 0.012f && i < 40) {
            val dt = 6f
            val f = exp(-i * dt / 45f)
            var mx = vx * f * dt
            var my = vy * f * dt
            val d = hypot(mx, my)
            if (gone + d > maxTravel) {
                val k = max(0f, maxTravel - gone) / max(d, 1e-4f)
                mx *= k; my *= k
            }
            gone += hypot(mx, my)
            moveTo(hx + mx, hy + my, dt, lastPr, lifting = true)
            i++
        }
    }

    private fun drawQuad(
        x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float,
        dt: Float, pr0: Float, pr1: Float,
    ) {
        val approx = hypot(cx - x0, cy - y0) + hypot(x1 - cx, y1 - cy)
        if (approx < 0.01f) {
            if (dt > 0f) moveTo(hx, hy, dt, pr1)
            return
        }
        val step = max(1.2f, radius(depth) * 0.5f)
        val n = max(1, (approx / step).toInt())
        for (i in 1..n) {
            val t = i / n.toFloat()
            val mt = 1 - t
            val x = mt * mt * x0 + 2 * mt * t * cx + t * t * x1
            val y = mt * mt * y0 + 2 * mt * t * cy + t * t * y1
            val pr = if (pr0 >= 0f && pr1 >= 0f) pr0 + (pr1 - pr0) * t else pr1
            moveTo(x, y, dt / n, pr)
        }
    }

    private fun consume(seg: Float, w: Float) {
        // 粗笔费墨；满墨大约能写 3~6 个大字
        val cost = seg * w / (maxW * maxW * 260f * brush.capacity)
        inkLeft = max(0f, inkLeft - cost)
    }

    /** 一个印：笔尖到笔肚的水滴形外包，再在笔肚上画毫纹、墨色厚薄、飞白。 */
    private fun footprint(along: Float) {
        val rb = radius(depth)
        if (rb < 0.25f) return
        val rt = max(0.35f, rb * 0.1f)
        markDirty(tx, ty, rt)
        val wet = inkLeft
        val dry = ((0.42f - wet) / 0.42f).coerceIn(0f, 1f)
        val baseAlpha = inkAlpha * (0.55f + 0.45f * min(1f, wet * 2.2f))
        val d = hypot(tx - hx, ty - hy)
        if (d > rb * 0.25f) {
            hullPath(hx, hy, rb * 0.92f, tx, ty, rt)
            // 拖在后面的笔尖墨少，干笔时更淡
            paint.color = withAlpha(ink.color, baseAlpha * (1f - dry * 0.75f) * 0.9f)
            canvas.drawPath(hull, paint)
        }
        val lean = hypot(leanX, leanY)
        if (lean > 0.05f) {
            // 侧锋：笔杆放斜，笔毫倒向一边贴着纸，墨从笔肚向那一侧铺开，那一侧边缘利、另一侧圆
            val reach = contactLen(depth) * lean * 1.1f
            val sx = hx + leanX / lean * reach
            val sy = hy + leanY / lean * reach
            markDirty(sx, sy, rb * 0.5f)
            hullPath(hx, hy, rb * 0.9f, sx, sy, rb * 0.45f)
            paint.color = withAlpha(ink.color, baseAlpha * (1f - dry * 0.6f) * 0.92f)
            canvas.drawPath(hull, paint)
        }
        stamp(hx, hy, rb * 2f, along)
    }

    /** 两个圆的外公切线围成的形状（含两圆）。 */
    private fun hullPath(x1: Float, y1: Float, r1: Float, x2: Float, y2: Float, r2: Float) {
        hull.rewind()
        val d = hypot(x2 - x1, y2 - y1)
        if (d <= abs(r1 - r2) + 0.01f) {
            hull.addCircle(x1, y1, max(r1, r2), Path.Direction.CW)
            return
        }
        val a = atan2(y2 - y1, x2 - x1)
        val b = acos(((r1 - r2) / d).coerceIn(-1f, 1f))
        val c1 = cos(a + b); val s1 = sin(a + b)
        val c2 = cos(a - b); val s2 = sin(a - b)
        hull.moveTo(x1 + r1 * c1, y1 + r1 * s1)
        hull.lineTo(x2 + r2 * c1, y2 + r2 * s1)
        hull.lineTo(x2 + r2 * c2, y2 + r2 * s2)
        hull.lineTo(x1 + r1 * c2, y1 + r1 * s2)
        hull.close()
        hull.addCircle(x2, y2, r2, Path.Direction.CW)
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
        val baseAlpha = inkAlpha * (0.55f + 0.45f * min(1f, wet * 2.2f))
        val nx = -sin(lastAngle)
        val ny = cos(lastAngle)

        // 洇墨：宣纸 + 墨足 + 慢，边缘一圈不规则的淡晕
        if (bleed && wet > 0.55f && speed < 0.35f && ink != InkTone.GOLD) {
            // 晕的宽窄沿笔画连续起伏，不会一团一团
            val halo = 1.08f + 0.16f * smoothNoise(brush.bristles - 1, along / max(4f, r * 1.4f))
            paint.color = withAlpha(ink.color, 0.035f * baseAlpha)
            canvas.drawCircle(x, y, r * halo, paint)
        }

        if (dry < 0.05f) {
            // 笔肚：整圆，边缘平滑；毫纹画成笔画以内、沿笔画连续的细浅线，不再在边上点点
            paint.color = withAlpha(ink.color, baseAlpha)
            canvas.drawCircle(x, y, r, paint)
            core(x, y, r)
            streaks(x, y, w, nx, ny, along, 0f, baseAlpha)
            return
        }

        // 飞白：笔毫逐根画成连续的丝，是否沾墨由沿笔画方向连续的噪声决定
        if (dry < 0.9f) {
            // 底下一层淡墨，宽度收得少一点，丝和底色之间不留一圈硬边
            paint.color = withAlpha(ink.color, baseAlpha * (1f - dry) * 0.5f)
            canvas.drawCircle(x, y, r * (1f - dry * 0.3f), paint)
        }
        streaks(x, y, w, nx, ny, along, dry, baseAlpha)
    }

    private val bPrevX = FloatArray(brush.bristles)
    private val bPrevY = FloatArray(brush.bristles)
    private val bOn = BooleanArray(brush.bristles)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

    /**
     * 每根笔毫从上一印连到这一印，画成一条线：
     * 墨足时是笔画以内几道略浅的毫纹；墨少时是一丝丝的飞白。线都落在笔画轮廓以内。
     */
    private fun streaks(x: Float, y: Float, w: Float, nx: Float, ny: Float, along: Float, dry: Float, baseAlpha: Float) {
        val r = w / 2f
        val wetMode = dry < 0.05f
        // 飞白的丝要长：沿笔画方向的噪声变化得慢，一根毫一旦沾墨/断墨，会持续一段，不会一闪一闪变成虚线点
        val phase = if (wetMode) along / max(4f, r * 0.9f) else along / max(14f, w * 1.6f)
        val hair = max(0.5f, w / brush.bristles)
        val (lightC, lightA) = coreColor()
        for (i in 0 until brush.bristles) {
            val noise = smoothNoise(i, phase)
            val off = bristleOffset[i].coerceIn(-0.5f, 0.5f) * 0.86f
            val edge = (abs(off) / 0.43f).coerceIn(0f, 1f)
            val bx = x + nx * off * w
            val by = y + ny * off * w
            val on = if (wetMode) {
                noise > 0.62f
            } else {
                // 墨少时边上的毫先干；有回差，免得在阈值附近反复断续
                val th = dry * (0.8f + 0.3f * edge)
                if (bOn[i]) noise >= th - 0.1f else noise >= th + 0.1f
            }
            if (on && bOn[i] && hypot(bx - bPrevX[i], by - bPrevY[i]) < r * 1.6f) {
                if (wetMode) {
                    line.color = withAlpha(lightC, lightA * 0.55f)
                    line.strokeWidth = hair * 0.45f
                } else {
                    // 每根毫粗细固定（不随噪声跳），边上的毫墨淡一些，丝不会一节粗一节细像串珠
                    line.color = withAlpha(ink.color, baseAlpha * (0.92f - 0.3f * edge))
                    line.strokeWidth = hair * (1.05f + 0.35f * bristleWidth[i])
                }
                canvas.drawLine(bPrevX[i], bPrevY[i], bx, by, line)
            }
            bPrevX[i] = bx; bPrevY[i] = by; bOn[i] = on
        }
    }

    private val bristleWidth = FloatArray(brush.bristles) { i -> (kotlin.math.sin(i * 12.9898f + 3.1f) * 0.5f + 0.5f) }

    private fun coreColor(): kotlin.Pair<Int, Float> = when (ink) {
        InkTone.THICK -> 0xFF2C2824.toInt() to 0.16f
        InkTone.LIGHT -> 0xFF6B6760.toInt() to 0.22f
        InkTone.CINNABAR -> 0xFFD8432C.toInt() to 0.22f
        InkTone.GOLD -> 0xFFF7E6A8.toInt() to 0.34f
    }

    /** 笔画中线稍浅的一层，墨色有了厚薄；泥金在中线是亮光，像金粉的反光。 */
    private fun core(x: Float, y: Float, r: Float) {
        val (c, a) = coreColor()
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
