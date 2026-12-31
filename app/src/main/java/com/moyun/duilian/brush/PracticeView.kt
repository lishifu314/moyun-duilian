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
import android.os.Build
import android.view.MotionEvent
import android.view.View
import com.moyun.duilian.core.Bihua
import com.moyun.duilian.core.Note
import com.moyun.duilian.core.Stage
import com.moyun.duilian.core.UserPt
import com.moyun.duilian.core.Yunbi
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * 「跟我学写」用的单字练习格：米字格里浅浅铺着字形，当前该写的一笔标成朱红，
 * 带起笔圆点、序号和运笔方向箭头。
 *
 * 示范不只是笔顺：一支毛笔按楷书笔法写这一笔，起笔怎么入锋、行笔怎么提按快慢、收笔回锋还是出锋，
 * 墨迹随按下的深浅变粗变细，上方字幕写着这一段的笔法，下方是按下深浅的曲线。
 * 用户写完一笔后，先比较位置与走向（偏太多就擦掉重写），再看起笔、行笔、收笔给出运笔指点，
 * 然后自动示范下一笔，一直教到整个字写完。
 */
class PracticeView(context: Context) : View(context) {

    interface Listener {
        /** 当前该写第 [index] 笔（从 0 起），共 [total] 笔；[kind] 是这一笔的楷书笔画。 */
        fun onStep(index: Int, total: Int, kind: Bihua)
        /** 写完一笔后的指点（位置与走向）。good 为 false 时这一笔已擦掉，请重写。 */
        fun onFeedback(text: String, good: Boolean)
        /** 写完一笔后的运笔指点：起笔、行笔、收笔各一条。 */
        fun onTechnique(kind: Bihua, notes: List<Note>) {}
        /** 正在写的这一笔走到了哪一段（起笔、行笔、收笔），用来跟写提示。 */
        fun onStage(stage: Stage, kind: Bihua) {}
        /** 整个字写完。 */
        fun onCharDone(goodStrokes: Int, total: Int)
    }

    var listener: Listener? = null
    var brush: BrushType = BrushType.ZHONG_KAI
    var inkTone: InkTone = InkTone.THICK
    var brushSize: Float = 1f
    var inkStrength: Float = 1f

    /** 写完一笔后自动示范下一笔。 */
    var autoDemo = true
    private val haptics = TouchFeel.Haptics(this)
    var hapticsOn: Boolean
        get() = haptics.enabled
        set(v) { haptics.enabled = v }
    private val contact = TouchFeel.Contact()

    /** 测试用：固定示范的时钟（毫秒）。 */
    var clock: (() -> Long)? = null
    private fun now(): Long = clock?.invoke() ?: SystemClock.uptimeMillis()

    private var teach: Teach? = null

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
    private val fadePaint = Paint().apply { alpha = 50 }

    fun setChar(c: Char, d: StrokeData?) {
        fallbackChar = c
        data = d
        teach = d?.let { Teach.of(it) }
        reset()
    }

    /** 当前这一笔是哪种笔画。 */
    val currentKind: Bihua? get() = teach?.let { t -> t.kinds.getOrNull(step) }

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
        val t = teach ?: return
        if (step < d.count) listener?.onStep(step, d.count, t.kinds[step])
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
            val b = android.graphics.Rect()
            fontPaint.getTextBounds(fallbackChar.toString(), 0, 1, b)
            canvas.drawText(fallbackChar.toString(), ox + cell / 2, oy + cell / 2 - b.exactCenterY(), fontPaint)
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

        // 整字示范时，用户自己写的墨淡下去，示范看得清
        val wholeDemo = demo >= 0 && demoLast > demoFirst
        ink?.let { canvas.drawBitmap(it, 0f, 0f, if (wholeDemo) fadePaint else null) }

        if (d != null && demo >= 0) drawDemo(canvas)
        drawHover(canvas)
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

    // ---------------------------------------------------------------- 运笔示范

    /** 正在示范的笔序；-1 表示没在示范。 */
    var demo = -1
        private set
    private var demoFirst = -1
    private var demoLast = -1
    private var demoStart = 0L
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val meterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

    /** 一支毛笔慢慢写一遍当前这一笔：起笔、行笔、收笔，墨迹随提按变化。 */
    fun playCurrent() {
        val d = data ?: return
        if (step >= d.count) return
        startDemo(step, step)
    }

    /** 从第一笔起把整个字示范一遍。 */
    fun playAll() {
        val d = data ?: return
        startDemo(0, d.count - 1)
    }

    private fun startDemo(from: Int, to: Int) {
        if (teach == null) return
        removeCallbacks(autoNext)
        demo = from
        demoFirst = from
        demoLast = to
        demoStart = now()
        postInvalidateOnAnimation()
    }

    fun stopDemo() {
        demo = -1
        removeCallbacks(autoNext)
    }

    private val autoNext = Runnable { if (current == null && demo < 0) playCurrent() }

    private fun drawDemo(canvas: Canvas) {
        val t = teach ?: return
        val i = demo
        if (i !in t.plans.indices) { demo = -1; return }
        val plan = t.plans[i]
        val elapsed = (now() - demoStart).toFloat()
        canvas.save()
        canvas.translate(ox, oy)
        val k = cell / 1024f
        canvas.scale(k, k)
        // 整字示范时，前面已示范过的笔画保持着墨
        val inkColor = Color.argb(225, 0x1C, 0x18, 0x15)
        for (j in demoFirst until i) YunbiPainter.drawInk(canvas, t.plans[j], Float.MAX_VALUE, inkColor, t.rMax, t.data.outlines[j])
        YunbiPainter.drawInk(canvas, plan, elapsed, Color.argb(235, 0xB8, 0x24, 0x1C), t.rMax, t.data.outlines[i])
        val at = YunbiPainter.at(plan, elapsed)
        if (at != null && !at.done) YunbiPainter.drawBrush(canvas, at, t.rMax)
        canvas.restore()
        // 字幕和提按曲线放在这一笔的另一侧，不挡住正在写的地方
        val my = t.medians[i].let { m -> if (m.isEmpty()) 512f else m.sumOf { it.y.toDouble() }.toFloat() / m.size }
        val top = my > 512f
        val capBottom = if (at != null) drawCaption(canvas, i, t.kinds[i], if (at.done) Stage.SHOU else at.stage, top) else oy
        drawMeter(canvas, plan, elapsed, if (top) capBottom else null)

        val total = t.duration(i)
        when {
            elapsed < total + 350f -> postInvalidateOnAnimation()
            i < demoLast -> { demo = i + 1; demoStart = now(); postInvalidateOnAnimation() }
            else -> postDelayed({ if (demo == i) { demo = -1; invalidate() } }, 500)
        }
    }

    /** 上方字幕：第几笔、哪种笔画（永字八法名）、哪一段、什么笔法，下一行是要领。 */
    private fun drawCaption(c: Canvas, index: Int, kind: Bihua, stage: Stage, atTop: Boolean): Float {
        val dp = resources.displayMetrics.density
        val title = YunbiPainter.caption(index, kind, stage)
        val tip = kind.tip(stage)
        capPaint.textSize = max(13f * dp, cell * 0.042f)
        val lineH = capPaint.textSize * 1.35f
        val lines = listOf(title) + wrap(tip, capPaint, cell - 24f * dp)
        val h = lineH * lines.size + 10f * dp
        // 在下方时让出提按曲线的位置
        val y0 = if (atTop) oy + 6f * dp else oy + cell - 6f * dp - h - cell * 0.1f - 30f * dp
        boxPaint.color = Color.argb(205, 0x23, 0x1C, 0x18)
        c.drawRoundRect(ox + 6f * dp, y0, ox + cell - 6f * dp, y0 + h, 10f * dp, 10f * dp, boxPaint)
        for ((n, l) in lines.withIndex()) {
            capPaint.color = if (n == 0) Color.rgb(0xF2, 0xC9, 0x7A) else Color.argb(240, 0xFF, 0xF6, 0xE8)
            capPaint.isFakeBoldText = n == 0
            c.drawText(l, ox + cell / 2f, y0 + 5f * dp + lineH * (n + 0.78f), capPaint)
        }
        return y0 + h
    }

    /** 下方：按下深浅随时间的曲线，竖线是现在。 */
    private fun drawMeter(c: Canvas, plan: List<com.moyun.duilian.core.YSample>, t: Float, belowY: Float?) {
        if (plan.size < 2) return
        val dp = resources.displayMetrics.density
        val total = plan.last().t
        val w = cell * 0.62f
        val h = cell * 0.1f
        val x0 = ox + (cell - w) / 2f
        // 这一笔在下半格时，曲线跟着字幕放到上面；否则放在最下面
        val y1 = if (belowY != null) belowY + 26f * dp + h else oy + cell - 10f * dp
        val y0 = y1 - h
        boxPaint.color = Color.argb(190, 0x23, 0x1C, 0x18)
        c.drawRoundRect(x0 - 10f * dp, y0 - 18f * dp, x0 + w + 10f * dp, y1 + 4f * dp, 8f * dp, 8f * dp, boxPaint)
        capPaint.textSize = 10.5f * dp
        capPaint.color = Color.argb(220, 0xFF, 0xF0, 0xD8)
        capPaint.isFakeBoldText = false
        c.drawText("按下深浅（上重下轻）", x0 + w / 2f, y0 - 5f * dp, capPaint)
        path.reset()
        for ((n, p) in plan.withIndex()) {
            val x = x0 + w * (p.t / total)
            val y = y1 - h * p.press
            if (n == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        meterPaint.strokeWidth = 2.5f * dp
        meterPaint.color = Color.argb(230, 0xE0, 0x5A, 0x48)
        c.drawPath(path, meterPaint)
        val cx = x0 + w * (t / total).coerceIn(0f, 1f)
        meterPaint.strokeWidth = 2f * dp
        meterPaint.color = Color.argb(240, 0xFF, 0xFF, 0xFF)
        c.drawLine(cx, y0, cx, y1, meterPaint)
    }

    private fun wrap(text: String, p: Paint, width: Float): List<String> {
        val out = ArrayList<String>()
        var start = 0
        while (start < text.length) {
            val n = p.breakText(text, start, text.length, true, width, null).coerceAtLeast(1)
            out += text.substring(start, start + n)
            start += n
        }
        return out
    }

    // ---------------------------------------------------------------- 书写

    private var current: StrokeBuilder? = null
    private val points = ArrayList<PointF>()
    private val userPts = ArrayList<UserPt>()
    private var lastStage: Stage? = null
    private var holdX = 0f
    private var holdY = 0f
    private var holdPr = -1f
    private var holdContact = 0f
    private var holdLeanX = 0f
    private var holdLeanY = 0f
    private var holdT = 0L

    private val holdTick = object : Runnable {
        override fun run() {
            val b = current ?: return
            val now = SystemClock.uptimeMillis()
            if (now - holdT >= 24) {
                b.add(InkPoint(holdX, holdY, now, holdPr, holdContact, holdLeanX, holdLeanY))
                // 按住不动也记下来：起笔、收笔停顿多久，要算进运笔指点里
                userPts += UserPt((holdX - ox) / cell * 1024f, (holdY - oy) / cell * 1024f, now, if (holdPr >= 0f) holdPr else b.currentDepth)
                haptics.depth(b.currentDepth)
                invalidate()
            }
            postDelayed(this, 16)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                TouchFeel.observe(event, i)
                hover.visible = false
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    // 不等下一帧合并，触点一到就处理，笔跟手更紧
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) requestUnbufferedDispatch(event)
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                // 手指先碰到，笔随后落下：手指那一笔作废，改用笔写
                if (current != null && TouchFeel.isStylus(event, i) && event.findPointerIndex(activeId).let { it >= 0 && !TouchFeel.isStylus(event, it) }) {
                    cancelStroke()
                }
                if (current != null || !TouchFeel.accepts(event, i)) return true
                activeId = event.getPointerId(i)
                contact.begin(event, i)
                beginStroke()
                haptics.down()
                addFrom(event, -1, i)
            }
            MotionEvent.ACTION_MOVE -> {
                if (current == null) return true
                val i = event.findPointerIndex(activeId)
                if (i < 0) return true
                TouchFeel.observe(event, i)
                for (h in 0 until event.historySize) addFrom(event, h, i)
                addFrom(event, -1, i)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (current == null) return true
                val i = event.actionIndex
                if (event.actionMasked != MotionEvent.ACTION_CANCEL && event.getPointerId(i) != activeId) return true
                activeId = -1
                if (Build.VERSION.SDK_INT >= 33 && event.flags and MotionEvent.FLAG_CANCELED != 0) { cancelStroke(); return true }
                if (event.actionMasked != MotionEvent.ACTION_CANCEL) addFrom(event, -1, i)
                endStroke()
            }
        }
        return true
    }

    private fun addFrom(e: MotionEvent, h: Int, i: Int) {
        val lv = TouchFeel.leanVector(e, h, i)
        if (h < 0) add(e.getX(i), e.getY(i), e.eventTime, TouchFeel.pressure(e, -1, i), contact.ratio(e, -1, i), lv[0], lv[1])
        else add(e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h), TouchFeel.pressure(e, h, i), contact.ratio(e, h, i), lv[0], lv[1])
    }

    private var activeId = -1
    private val hover = TouchFeel.Hover()
    private val hoverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if (hover.on(event)) { invalidate(); return true }
        return super.onHoverEvent(event)
    }

    private fun drawHover(c: Canvas) {
        if (!hover.visible || current != null) return
        val d = resources.displayMetrics.density
        val r = max(3f * d, brush.sizeDp * (cell / CELL_REF) * brushSize.coerceIn(0.3f, 3f) * 0.4f)
        hoverPaint.strokeWidth = 1.2f * d
        hoverPaint.color = Color.argb(150, 60, 40, 30)
        c.drawCircle(hover.x, hover.y, r, hoverPaint)
        c.drawCircle(hover.x, hover.y, 1.6f * d, hoverPaint)
        if (hover.lean[0] != 0f || hover.lean[1] != 0f) c.drawLine(hover.x, hover.y, hover.x + hover.lean[0] * r * 1.6f, hover.y + hover.lean[1] * r * 1.6f, hoverPaint)
    }

    /** 这一笔不算（系统判定误触，或者手指先碰到后换成了笔）：擦掉，不评。 */
    private fun cancelStroke() {
        removeCallbacks(holdTick)
        current = null
        history.removeLastOrNull()?.let { prev ->
            ink?.eraseColor(Color.TRANSPARENT)
            inkCanvas.drawBitmap(prev, 0f, 0f, null)
            prev.recycle()
        }
        invalidate()
    }

    /** 以下三个方法也供测试直接调用，模拟一笔。 */
    fun beginStroke() {
        stopDemo()
        val bmp = ink ?: return
        history += bmp.copy(Bitmap.Config.ARGB_8888, false)
        while (history.size > 40) history.removeAt(0).recycle()
        current = StrokeBuilder(inkCanvas, brush, inkTone, cell / CELL_REF, 1f, Random.nextInt(), true, brushSize, inkStrength)
        points.clear()
        userPts.clear()
        lastStage = null
        removeCallbacks(holdTick)
        postDelayed(holdTick, 16)
    }

    fun add(x: Float, y: Float, t: Long, pr: Float, contactRatio: Float = 0f, leanX: Float = 0f, leanY: Float = 0f) {
        val b = current ?: return
        b.add(InkPoint(x, y, t, pr, contactRatio, leanX, leanY))
        val ux = (x - ox) / cell * 1024f
        val uy = (y - oy) / cell * 1024f
        points += PointF(ux, uy)
        // 手写笔有压感时，运笔反馈直接看真实的压力；手指按笔触模型估出的深浅
        userPts += UserPt(ux, uy, t, if (pr >= 0f) pr else b.currentDepth)
        haptics.depth(b.currentDepth)
        holdX = x; holdY = y; holdPr = pr; holdContact = contactRatio; holdLeanX = leanX; holdLeanY = leanY; holdT = SystemClock.uptimeMillis()
        // 跟写提示：走到这一笔的哪一段了
        val tc = teach
        if (tc != null && step < tc.medians.size) {
            val st = Yunbi.stageAt(Yunbi.progress(tc.medians[step], ux, uy))
            if (st != lastStage) {
                lastStage = st
                listener?.onStage(st, tc.kinds[step])
            }
        }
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
        teach?.let { tc -> listener?.onTechnique(tc.kinds[step], Yunbi.analyze(userPts.toList(), tc.kinds[step])) }
        step++
        if (step >= d.count) {
            listener?.onCharDone(goodCount, d.count)
        } else {
            announce()
            // 接着示范下一笔，一笔一笔教到写完
            if (autoDemo) postDelayed(autoNext, 900)
        }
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
