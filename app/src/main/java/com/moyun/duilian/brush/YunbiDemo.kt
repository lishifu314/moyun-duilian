package com.moyun.duilian.brush

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Region
import com.moyun.duilian.core.Bihua
import com.moyun.duilian.core.Pt
import com.moyun.duilian.core.Stage
import com.moyun.duilian.core.YSample
import com.moyun.duilian.core.Yunbi
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 一个字的运笔教学数据：每一笔是哪种楷书笔画、字形沿中线的粗细、完整的运笔示范轨迹。
 * 粗细从字形轮廓上量出来（楷体字形本身就带着提按），和典型写法混合后决定示范时按多深。
 */
class Teach(val data: StrokeData) {
    /** 这个字最粗处的半宽（1024 字格），示范墨迹按它定粗细，才和范字一样粗。 */
    var rMax: Float = 44f
        private set
    val medians: List<List<Pt>> = data.medians.map { m -> m.map { Pt(it.x, it.y) } }
    val kinds: List<Bihua> = medians.indices.map { Yunbi.classify(medians[it], medians, it) }
    val widths: List<FloatArray?> = runCatching { measureWidths() }.getOrElse { List(data.count) { null } }
    val plans: List<List<YSample>> = medians.indices.map { Yunbi.plan(medians[it], kinds[it], widths[it]) }

    /** 每一笔示范要多久（毫秒）。 */
    fun duration(i: Int): Float = plans[i].lastOrNull()?.t ?: 0f

    private fun measureWidths(): List<FloatArray?> {
        val clip = Region(-80, -80, 1110, 1110)
        val raw = data.outlines.mapIndexed { i, o ->
            val region = Region().apply { setPath(o, clip) }
            val r = Yunbi.resample(medians[i], SAMPLES)
            if (r.size < 2) return@mapIndexed null
            val w = FloatArray(r.size) { k ->
                val a = r[max(0, k - 1)]
                val b = r[min(r.size - 1, k + 1)]
                val dl = hypot(b.x - a.x, b.y - a.y)
                if (dl < 1e-3f) return@FloatArray Float.NaN
                val nx = -(b.y - a.y) / dl
                val ny = (b.x - a.x) / dl
                val c = r[k]
                if (!region.contains(c.x.toInt(), c.y.toInt())) return@FloatArray Float.NaN
                var sum = 0f
                for (sign in intArrayOf(1, -1)) {
                    var d = 0f
                    while (d < 240f && region.contains((c.x + nx * d * sign).toInt(), (c.y + ny * d * sign).toInt())) d += 3f
                    sum += d
                }
                sum
            }
            // 中线偶尔擦到轮廓外：用邻近的值补上
            for (k in w.indices) if (w[k].isNaN()) {
                val left = (k - 1 downTo 0).firstOrNull { !w[it].isNaN() }?.let { w[it] }
                val right = (k + 1 until w.size).firstOrNull { !w[it].isNaN() }?.let { w[it] }
                w[k] = left ?: right ?: 0f
            }
            if (w.all { it <= 0f }) null else w
        }
        val top = raw.filterNotNull().maxOfOrNull { a -> a.max() } ?: return raw
        if (top <= 0f) return raw
        rMax = (top / 2f).coerceIn(18f, YunbiPainter.R_MAX)
        return raw.map { a -> a?.let { FloatArray(it.size) { k -> (it[k] / top).coerceIn(0f, 1f) } } }
    }

    companion object {
        private const val SAMPLES = 24
        private val cache = object : LinkedHashMap<StrokeData, Teach>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<StrokeData, Teach>?) = size > 24
        }

        fun of(d: StrokeData): Teach = synchronized(cache) { cache.getOrPut(d) { Teach(d) } }
    }
}

/**
 * 画运笔示范：墨迹按按下的深浅变粗变细，笔尖处画一支毛笔（笔毫、笔管随行笔方向倾斜，按得深笔毫铺开），
 * 另有一圈表示笔肚着纸的范围。都在 1024 字格坐标里画，调用前先把画布平移缩放到字格上。
 */
object YunbiPainter {

    /** 字形最粗处的半宽（字格单位），示范墨迹按这个比例铺开。 */
    const val R_MAX = 66f

    private val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val brushPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    /** 时刻 t 的状态：位置、深浅、阶段、行进方向。 */
    class At(val x: Float, val y: Float, val press: Float, val stage: Stage, val dx: Float, val dy: Float, val done: Boolean)

    fun at(plan: List<YSample>, t: Float): At? {
        if (plan.isEmpty()) return null
        var i = plan.indexOfFirst { it.t >= t }
        val done = i < 0
        if (done) i = plan.lastIndex
        val b = plan[i]
        val a = plan[max(0, i - 1)]
        val f = if (b.t > a.t) ((t - a.t) / (b.t - a.t)).coerceIn(0f, 1f) else 1f
        // 行进方向：往前找一段有位移的
        var k = max(0, i - 1)
        while (k > 0 && hypot(b.x - plan[k].x, b.y - plan[k].y) < 6f) k--
        val dl = hypot(b.x - plan[k].x, b.y - plan[k].y)
        val dx = if (dl > 1e-3f) (b.x - plan[k].x) / dl else 0f
        val dy = if (dl > 1e-3f) (b.y - plan[k].y) / dl else 0f
        return At(
            a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, a.press + (b.press - a.press) * f,
            if (done) Stage.SHOU else b.stage, dx, dy, done,
        )
    }

    private val sweep = Path()

    /**
     * 画到时刻 t 为止的墨迹。
     *
     * 有字形轮廓时，墨迹就是这一笔的楷书轮廓，随笔尖走到哪里展开到哪里：起笔的方折、顿笔的笔肚、
     * 撇捺的出锋都照字形来，不再用一串圆点拼（半透明圆点叠在一起会出现一颗颗深色的点）。
     * 没有轮廓时，把沿途的圆并成一个形状一次画完，颜色同样均匀。
     */
    fun drawInk(c: Canvas, plan: List<YSample>, t: Float, color: Int, rMax: Float = R_MAX, outline: Path? = null) {
        if (plan.size < 2) return
        inkPaint.color = color
        val whole = t >= plan.last().t
        if (outline != null && whole) {
            c.drawPath(outline, inkPaint)
            return
        }
        sweep.reset()
        sweep.fillType = Path.FillType.WINDING
        // 展开范围：轮廓模式下要盖住整笔的宽度，所以用比笔肚大的圆
        val grow = if (outline != null) 1.45f else 1f
        for (i in 1 until plan.size) {
            val a = plan[i - 1]
            if (a.t > t) break
            val b = plan[i]
            val f = if (b.t > a.t) ((t - a.t) / (b.t - a.t)).coerceIn(0f, 1f) else 1f
            val ex = a.x + (b.x - a.x) * f
            val ey = a.y + (b.y - a.y) * f
            val ep = a.press + (b.press - a.press) * f
            val dist = hypot(ex - a.x, ey - a.y)
            val r0 = if (outline != null) rMax * grow else radius(a.press, rMax)
            val step = max(3f, r0 * 0.35f)
            val n = max(1, (dist / step).toInt())
            for (k in 0..n) {
                val g = k / n.toFloat()
                val r = if (outline != null) rMax * grow else radius(a.press + (ep - a.press) * g, rMax)
                if (r > 0.4f) sweep.addCircle(a.x + (ex - a.x) * g, a.y + (ey - a.y) * g, r, Path.Direction.CW)
            }
        }
        if (sweep.isEmpty) return
        if (outline != null) {
            c.save()
            c.clipPath(sweep)
            c.drawPath(outline, inkPaint)
            c.restore()
        } else {
            c.drawPath(sweep, inkPaint)
        }
    }

    fun radius(p: Float, rMax: Float = R_MAX): Float = if (p <= 0.01f) 0f else rMax * (0.08f + 0.92f * p.coerceIn(0f, 1f).pow(0.9f))

    /**
     * 笔尖处的毛笔。笔管默认向右上（右手执笔，从上往下看略带透视），行笔时管顶朝前进方向倾一点，笔毫拖在后面；
     * 按得越深，笔毫越短越宽（压弯铺开）。
     */
    fun drawBrush(c: Canvas, s: At, rMax: Float = R_MAX) {
        val p = s.press.coerceIn(0f, 1f)
        // 笔管方向：右上为基准，向行进方向倾
        var ax = 0.38f + s.dx * 0.34f
        var ay = -1f + s.dy * 0.34f
        val al = hypot(ax, ay)
        ax /= al; ay /= al
        val nx = -ay
        val ny = ax
        val headLen = 170f * (1f - 0.32f * p)
        val headW = 34f * (1f + 0.75f * p)
        val bx = s.x + ax * headLen
        val by = s.y + ay * headLen
        // 笔毫：笔尖 → 笔肚 → 笔根
        path.reset()
        path.moveTo(s.x, s.y)
        path.quadTo(s.x + ax * headLen * 0.45f + nx * headW * 1.25f, s.y + ay * headLen * 0.45f + ny * headW * 1.25f, bx + nx * headW * 0.7f, by + ny * headW * 0.7f)
        path.lineTo(bx - nx * headW * 0.7f, by - ny * headW * 0.7f)
        path.quadTo(s.x + ax * headLen * 0.45f - nx * headW * 1.25f, s.y + ay * headLen * 0.45f - ny * headW * 1.25f, s.x, s.y)
        path.close()
        brushPaint.style = Paint.Style.FILL
        brushPaint.color = Color.argb(235, 0x2A, 0x23, 0x1E)
        c.drawPath(path, brushPaint)
        // 笔毫上半截没蘸墨的部分
        val mx = s.x + ax * headLen * 0.62f
        val my = s.y + ay * headLen * 0.62f
        path.reset()
        path.moveTo(mx + nx * headW * 0.95f, my + ny * headW * 0.95f)
        path.lineTo(bx + nx * headW * 0.7f, by + ny * headW * 0.7f)
        path.lineTo(bx - nx * headW * 0.7f, by - ny * headW * 0.7f)
        path.lineTo(mx - nx * headW * 0.95f, my - ny * headW * 0.95f)
        path.close()
        brushPaint.color = Color.argb(235, 0xB8, 0x95, 0x6A)
        c.drawPath(path, brushPaint)
        // 笔管
        brushPaint.style = Paint.Style.STROKE
        brushPaint.strokeCap = Paint.Cap.ROUND
        brushPaint.strokeWidth = 30f
        brushPaint.color = Color.argb(240, 0x5A, 0x3B, 0x22)
        c.drawLine(bx, by, bx + ax * 46f, by + ay * 46f, brushPaint)
        brushPaint.strokeWidth = 24f
        brushPaint.color = Color.argb(235, 0xC9, 0xA4, 0x6A)
        val tx = bx + ax * 520f
        val ty = by + ay * 520f
        c.drawLine(bx + ax * 46f, by + ay * 46f, tx, ty, brushPaint)
        // 竹节
        brushPaint.strokeWidth = 4f
        brushPaint.color = Color.argb(200, 0x7A, 0x55, 0x30)
        for (f in floatArrayOf(0.35f, 0.7f)) {
            val jx = bx + ax * (46f + 474f * f)
            val jy = by + ay * (46f + 474f * f)
            c.drawLine(jx - nx * 13f, jy - ny * 13f, jx + nx * 13f, jy + ny * 13f, brushPaint)
        }
    }

    /** 一笔的字幕，例如「第2笔 横（勒）· 起笔 · 藏锋逆入」。 */
    fun caption(index: Int, kind: Bihua, stage: Stage): String =
        "第${index + 1}笔 ${kind.label}（${kind.fa}）· ${stage.label} · ${kind.method(stage)}"
}
