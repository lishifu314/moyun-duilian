package com.moyun.duilian.brush

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * 「跟我学写」用的单字练习格：米字格里浅浅铺着字形，当前该写的一笔标成朱红，
 * 带起笔圆点、序号和运笔方向箭头。用户用毛笔写完一笔后，和标准中线比较起笔、收笔、
 * 方向和长短，给出一句具体的指点，再提示下一笔。
 */
class PracticeView(context: Context) : View(context) {

    interface Listener {
        /** 当前该写第 [index] 笔（从 0 起），共 [total] 笔；[kind] 是这一笔的笔画名。 */
        fun onStep(index: Int, total: Int, kind: StrokeKind)
        /** 写完一笔后的指点。good 为 false 时这一笔已擦掉，请重写。 */
        fun onFeedback(text: String, good: Boolean)
        /** 整个字写完。 */
        fun onCharDone(goodStrokes: Int, total: Int)
    }

    var listener: Listener? = null
    var brush: BrushType = BrushType.ZHONG_KAI
    var inkTone: InkTone = InkTone.THICK
    var brushSize: Float = 1f
    var inkStrength: Float = 1f

    var data: StrokeData? = null
        private set
    private var fallbackChar: Char = ' '
    var fallbackTypeface: Typeface = Typeface.SERIF

    /** 当前该写的笔序。 */
    var step = 0
        private set
    private var goodCount = 0

    // ---------------------------------------------------------------- 几何
    private var cell = 0f
    private var ox = 0f
    private var oy = 0f

    private var ink: Bitmap? = null
    private var inkCanvas = Canvas()
    private val history = ArrayList<Bitmap>()

    private val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val fontPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()

    fun setChar(c: Char, d: StrokeData?) {
        fallbackChar = c
        data = d
        reset()
    }

    /** 从头写这个字。 */
    fun reset() {
        stopDemo()
        step = 0
        goodCount = 0
        history.forEach { it.recycle() }
        history.clear()
        ink?.eraseColor(Color.TRANSPARENT)
        announce()
        invalidate()
    }

    /** 擦掉上一笔，回到那一笔重写。 */
    fun undo(): Boolean {
        val last = history.removeLastOrNull() ?: return false
        ink?.let { Canvas(it).apply { drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR); drawBitmap(last, 0f, 0f, null) } }
        last.recycle()
        step = max(0, step - 1)
        announce()
        invalidate()
        return true
    }

    private fun announce() {
        val d = data ?: return
        if (step < d.count) listener?.onStep(step, d.count, StrokeKind.of(d.medians[step]))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val pad = 12f * resources.displayMetrics.density
        cell = max(1f, min(w, h) - pad * 2)
        ox = (w - cell) / 2f
        oy = (h - cell) / 2f
        if (w > 0 && h > 0) {
            val old = ink
            ink = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { inkCanvas = Canvas(it) }
            if (old != null && old.width == w && old.height == h) inkCanvas.drawBitmap(old, 0f, 0f, null)
            old?.recycle()
        }
    }

    // ---------------------------------------------------------------- 绘制

    override fun onDraw(canvas: Canvas) {
        if (cell <= 1f) return
        // 宣纸
        paperPaint.color = Color.rgb(0xF6, 0xEE, 0xDC)
        canvas.drawRoundRect(ox - 6f, oy - 6f, ox + cell + 6f, oy + cell + 6f, 10f, 10f, paperPaint)
        // 米字格
        val red = Color.argb(150, 0xC0, 0x3A, 0x2E)
        gridPaint.color = red
        gridPaint.strokeWidth = 2.2f
        gridPaint.pathEffect = null
        canvas.drawRect(ox, oy, ox + cell, oy + cell, gridPaint)
        gridPaint.strokeWidth = 1.2f
        gridPaint.pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        canvas.drawLine(ox + cell / 2, oy, ox + cell / 2, oy + cell, gridPaint)
        canvas.drawLine(ox, oy + cell / 2, ox + cell, oy + cell / 2, gridPaint)
        canvas.drawLine(ox, oy, ox + cell, oy + cell, gridPaint)
        canvas.drawLine(ox + cell, oy, ox, oy + cell, gridPaint)

        val d = data
        if (d == null) {
            // 笔顺库里没有的字：只铺范字，照着写
            fontPaint.typeface = fallbackTypeface
            fontPaint.textSize = cell * 0.82f
            fontPaint.color = Color.argb(60, 0xB8, 0x24, 0x1C)
            val fm = fontPaint.fontMetrics
            canvas.drawText(fallbackChar.toString(), ox + cell / 2, oy + cell / 2 - (fm.ascent + fm.descent) / 2, fontPaint)
        } else {
            canvas.save()
            canvas.translate(ox, oy)
            val k = cell / 1024f
            canvas.scale(k, k)
            // 字形底：已写过的笔画淡一些，没写的稍深
            guidePaint.style = Paint.Style.FILL
            for ((i, o) in d.outlines.withIndex()) {
                guidePaint.color = if (i < step) Color.argb(26, 0x80, 0x50, 0x40) else Color.argb(46, 0xB8, 0x24, 0x1C)
                canvas.drawPath(o, guidePaint)
            }
            if (step < d.count && demo < 0) drawCurrentGuide(canvas, d, step)
            canvas.restore()
        }

        ink?.let { canvas.drawBitmap(it, 0f, 0f, null) }

        if (d != null && demo >= 0) drawDemo(canvas, d)
    }

    private fun drawCurrentGuide(c: Canvas, d: StrokeData, i: Int) {
        guidePaint.color = Color.argb(110, 0xD0, 0x30, 0x24)
        c.drawPath(d.outlines[i], guidePaint)
        val m = d.medians[i]
        if (m.size < 2) return
        // 运笔方向：中线虚线 + 末端箭头
        path.reset()
        path.moveTo(m[0].x, m[0].y)
        for (k in 1 until m.size) path.lineTo(m[k].x, m[k].y)
        arrowPaint.color = Color.argb(230, 0xFF, 0xF4, 0xE0)
        arrowPaint.strokeWidth = 9f
        arrowPaint.pathEffect = DashPathEffect(floatArrayOf(26f, 18f), 0f)
        c.drawPath(path, arrowPaint)
        arrowPaint.pathEffect = null
        val a = m[m.size - 1]
        val b = m[max(0, m.size - 3)]
        val ang = atan2(a.y - b.y, a.x - b.x)
        val len = 54f
        path.reset()
        path.moveTo(a.x - len * kotlin.math.cos(ang - 0.5f), a.y - len * kotlin.math.sin(ang - 0.5f))
        path.lineTo(a.x, a.y)
        path.lineTo(a.x - len * kotlin.math.cos(ang + 0.5f), a.y - len * kotlin.math.sin(ang + 0.5f))
        arrowPaint.strokeWidth = 12f
        c.drawPath(path, arrowPaint)
        // 起笔圆点与序号
        guidePaint.color = Color.rgb(0xB8, 0x24, 0x1C)
        c.drawCircle(m[0].x, m[0].y, 40f, guidePaint)
        numPaint.color = Color.WHITE
        numPaint.textSize = 52f
        c.drawText((i + 1).toString(), m[0].x, m[0].y + 18f, numPaint)
    }

    // ---------------------------------------------------------------- 演示这一笔

    private var demo = -1
    private var demoStart = 0L
    private var demoLen = 900L

    /** 慢慢写一遍当前这一笔给用户看。 */
    fun playCurrent() {
        val d = data ?: return
        if (step >= d.count) return
        demo = step
        demoStart = SystemClock.uptimeMillis()
        val m = d.medians[step]
        var len = 0f
        for (k in 1 until m.size) len += hypot(m[k].x - m[k - 1].x, m[k].y - m[k - 1].y)
        demoLen = (500 + len / 1024f * 1600f).toLong()
        postInvalidateOnAnimation()
    }

    private fun stopDemo() {
        demo = -1
    }

    private fun drawDemo(canvas: Canvas, d: StrokeData) {
        val i = demo
        val f = ((SystemClock.uptimeMillis() - demoStart).toFloat() / demoLen).coerceIn(0f, 1f)
        canvas.save()
        canvas.translate(ox, oy)
        val k = cell / 1024f
        canvas.scale(k, k)
        canvas.save()
        canvas.clipPath(d.outlines[i])
        arrowPaint.color = Color.argb(235, 0xB8, 0x24, 0x1C)
        arrowPaint.strokeWidth = 160f
        arrowPaint.pathEffect = null
        val m = d.medians[i]
        val pts = partial(m, f)
        path.reset()
        if (pts.isNotEmpty()) {
            path.moveTo(pts[0].x, pts[0].y)
            for (p in pts) path.lineTo(p.x, p.y)
            canvas.drawPath(path, arrowPaint)
        }
        canvas.restore()
        // 笔尖位置
        pts.lastOrNull()?.let {
            guidePaint.color = Color.argb(200, 0x1C, 0x18, 0x15)
            canvas.drawCircle(it.x, it.y, 22f, guidePaint)
        }
        canvas.restore()
        if (f < 1f) postInvalidateOnAnimation()
        else {
            postDelayed({ demo = -1; invalidate() }, 450)
        }
    }

    // ---------------------------------------------------------------- 书写

    private var current: StrokeBuilder? = null
    private val points = ArrayList<PointF>()
    private var holdX = 0f
    private var holdY = 0f
    private var holdPr = -1f
    private var holdT = 0L

    private val holdTick = object : Runnable {
        override fun run() {
            val b = current ?: return
            val now = SystemClock.uptimeMillis()
            if (now - holdT >= 24) {
                b.add(InkPoint(holdX, holdY, now, holdPr))
                invalidate()
            }
            postDelayed(this, 16)
        }
    }

    private fun pressureOf(e: MotionEvent, h: Int = -1): Float {
        if (e.getToolType(0) != MotionEvent.TOOL_TYPE_STYLUS) return -1f
        return if (h < 0) e.pressure else e.getHistoricalPressure(h)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                beginStroke()
                add(event.x, event.y, event.eventTime, pressureOf(event))
            }
            MotionEvent.ACTION_MOVE -> {
                if (current == null) return true
                for (h in 0 until event.historySize) {
                    add(event.getHistoricalX(h), event.getHistoricalY(h), event.getHistoricalEventTime(h), pressureOf(event, h))
                }
                add(event.x, event.y, event.eventTime, pressureOf(event))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (current == null) return true
                add(event.x, event.y, event.eventTime, pressureOf(event))
                endStroke()
            }
        }
        return true
    }

    /** 以下三个方法也供测试直接调用，模拟一笔。 */
    fun beginStroke() {
        stopDemo()
        val bmp = ink ?: return
        history += bmp.copy(Bitmap.Config.ARGB_8888, false)
        while (history.size > 40) history.removeAt(0).recycle()
        current = StrokeBuilder(inkCanvas, brush, inkTone, cell / CELL_REF, 1f, Random.nextInt(), true, brushSize, inkStrength)
        points.clear()
        removeCallbacks(holdTick)
        postDelayed(holdTick, 16)
    }

    fun add(x: Float, y: Float, t: Long, pr: Float) {
        val b = current ?: return
        b.add(InkPoint(x, y, t, pr))
        points += PointF((x - ox) / cell * 1024f, (y - oy) / cell * 1024f)
        holdX = x; holdY = y; holdPr = pr; holdT = SystemClock.uptimeMillis()
        invalidate()
    }

    fun endStroke() {
        val b = current ?: return
        removeCallbacks(holdTick)
        b.finish()
        current = null
        invalidate()
        judge()
    }

    /** 测试用：把单元格坐标（0..1024）换成视图坐标。 */
    fun toViewX(u: Float) = ox + u / 1024f * cell
    fun toViewY(v: Float) = oy + v / 1024f * cell

    private fun judge() {
        val d = data
        if (d == null) {
            listener?.onFeedback("这个字笔顺库里没有，照着浅红的范字写就好", true)
            return
        }
        if (step >= d.count) {
            listener?.onFeedback("这个字已经写完了，点「从头写」再练一遍", true)
            return
        }
        val r = StrokeJudge.judge(points, d.medians[step])
        if (r.retry) {
            // 偏得太多：擦掉这一笔重写
            history.removeLastOrNull()?.let { prev ->
                ink?.eraseColor(Color.TRANSPARENT)
                inkCanvas.drawBitmap(prev, 0f, 0f, null)
                prev.recycle()
            }
            listener?.onFeedback(r.text, false)
            invalidate()
            return
        }
        if (r.good) goodCount++
        listener?.onFeedback(r.text, true)
        step++
        if (step >= d.count) listener?.onCharDone(goodCount, d.count) else announce()
        invalidate()
    }

    companion object {
        /** 取中线前 f 比例的一段。 */
        fun partial(m: List<PointF>, f: Float): List<PointF> {
            if (m.isEmpty()) return emptyList()
            var total = 0f
            for (k in 1 until m.size) total += hypot(m[k].x - m[k - 1].x, m[k].y - m[k - 1].y)
            val target = total * f
            val out = arrayListOf(m[0])
            var acc = 0f
            for (k in 1 until m.size) {
                val seg = hypot(m[k].x - m[k - 1].x, m[k].y - m[k - 1].y)
                if (acc + seg >= target) {
                    val r = if (seg > 0) (target - acc) / seg else 0f
                    out += PointF(m[k - 1].x + (m[k].x - m[k - 1].x) * r, m[k - 1].y + (m[k].y - m[k - 1].y) * r)
                    return out
                }
                out += m[k]
                acc += seg
            }
            return out
        }
    }
}
