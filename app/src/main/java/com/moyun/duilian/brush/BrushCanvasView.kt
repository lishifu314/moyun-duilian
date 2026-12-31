package com.moyun.duilian.brush

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Picture
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import androidx.input.motionprediction.MotionEventPredictor
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.render.PaperStyle
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** 临摹提示：无、字体范字、笔顺描红。 */
enum class TraceMode(val label: String) { NONE("不临摹"), FONT("范字"), STROKES("笔顺描红") }

/**
 * 手写画布。显示一张纸（上联、下联、横批或福字），可整条看，也可逐字放大写。
 *
 * 流畅的做法：
 * 1. 写完的墨迹存在 Sheet 的图块里（每格一块），屏幕上只是贴图，不重算；
 * 2. 正在写的这一笔画在屏幕大小的「活动层」上，活动层再切成 256 像素的小块，
 *    每来一批点只更新碰到的一两块，GPU 上传量很小；
 * 3. 读取 MotionEvent 的历史点，高刷屏和手写笔不丢点；按下时 requestUnbufferedDispatch 降低延迟；
 * 4. 用 MotionEventPredictor 预测下一两帧的位置，直接在屏幕画布上画一小段预测墨，下一帧自动消失。
 */
class BrushCanvasView(context: Context) : View(context) {

    interface Listener {
        fun onInkChanged(ink: Float)
        fun onInkEmpty()
        fun onSealPlaced()
        fun onStrokeEnd()
        fun onDemoFinished()
    }

    var listener: Listener? = null

    var brush: BrushType = BrushType.DA_KAI
    var inkTone: InkTone = InkTone.THICK
    /** 笔锋粗细、墨色浓淡（用户在墨宝面板里拖滑杆调）。 */
    var brushSize: Float = 1f
    var inkStrength: Float = 1f
    var sealMode = false
    var sealText = "墨韵"

    var ink: Float = 1f
        private set

    private val density = resources.displayMetrics.density

    // ------------------------------------------------------------ 绑定的纸
    private var sheet: Sheet? = null
    private var geometry: SheetGeometry? = null
    private var paper: PaperStyle = PaperStyle.XUAN
    private var grid: GridStyle = GridStyle.MI
    private var traceMode: TraceMode = TraceMode.FONT
    private var traceText: String = ""
    private var traceTypeface: Typeface = Typeface.DEFAULT
    private var traceStrokes: Map<Char, StrokeData> = emptyMap()
    private var focus: Int = -1

    /** 被底部面板等遮住的边距（像素），纸会避开这些区域居中。 */
    private var insetTop = 0f
    private var insetBottom = 0f
    private var insetEnd = 0f

    // ------------------------------------------------------------ 视口
    private var s = 1f
    private var ox = 0f
    private var oy = 0f
    private var animator: ValueAnimator? = null
    private var animating = false

    // ------------------------------------------------------------ 位图
    private var desk: Bitmap? = null
    private var paperBmp: Bitmap? = null
    private var paperBmpScale = 1f
    private var viewBg: Bitmap? = null
    private var viewBgValid = false
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val clip = Path()
    private val matrix = Matrix()

    // ------------------------------------------------------------ 正在写的一笔
    private val liveTiles = HashMap<Int, Bitmap>()
    private val liveCanvas = Canvas()
    private val picture = Picture()
    private var current: StrokeBuilder? = null
    private var currentPoints = ArrayList<InkPoint>()
    private var currentInkStart = 1f
    private var currentSeed = 0
    private var currentScale = 1f

    private val predictor: MotionEventPredictor? = runCatching { MotionEventPredictor.newInstance(this) }.getOrNull()
    private val predX = FloatArray(8)
    private val predY = FloatArray(8)
    private var predN = 0

    private val sealTypeface: Typeface by lazy { CalligraphyFont.typeface(context, CalligraphyFont.SONG) }

    // ------------------------------------------------------------ 笔顺与运笔演示
    private var demo: StrokeData? = null
    private var demoTeach: Teach? = null
    private var demoStart = 0L
    private var demoDurations = LongArray(0)
    private val demoPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    /** 测试用：固定演示的时钟（毫秒）。 */
    var clock: (() -> Long)? = null
    private fun now(): Long = clock?.invoke() ?: SystemClock.uptimeMillis()

    /** 演示的那一格不铺范字：范字是另一套字体，和演示的字形对不上。 */
    private var hiddenTraceCell = -1

    // ------------------------------------------------------------ 手感
    private val haptics = TouchFeel.Haptics(this)
    var hapticsOn: Boolean
        get() = haptics.enabled
        set(v) { haptics.enabled = v }
    private val contact = TouchFeel.Contact()
    private var holdContact = 0f
    private var holdLeanX = 0f
    private var holdLeanY = 0f

    init {
        isFocusable = true
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    // ============================================================ 配置

    fun setInsets(top: Float, bottom: Float, end: Float) {
        if (top == insetTop && bottom == insetBottom && end == insetEnd) return
        insetTop = top; insetBottom = bottom; insetEnd = end
        relayout(animate = true)
    }

    fun bind(
        sheet: Sheet,
        geometry: SheetGeometry,
        paper: PaperStyle,
        grid: GridStyle,
        traceMode: TraceMode,
        traceText: String,
        traceTypeface: Typeface,
        traceStrokes: Map<Char, StrokeData>,
        focus: Int,
    ) {
        val sheetChanged = this.sheet !== sheet || this.geometry?.n != geometry.n
        val paperChanged = sheetChanged || this.paper != paper
        val focusChanged = this.focus != focus
        val guideChanged = this.grid != grid || this.traceMode != traceMode || this.traceText != traceText ||
            this.traceTypeface != traceTypeface || this.traceStrokes != traceStrokes
        if (!sheetChanged && !paperChanged && !focusChanged && !guideChanged) return
        if (sheetChanged) cancelStroke()
        this.sheet = sheet
        this.geometry = geometry
        this.paper = paper
        this.grid = grid
        this.traceMode = traceMode
        this.traceText = traceText
        this.traceTypeface = traceTypeface
        this.traceStrokes = traceStrokes
        this.focus = focus
        if (paperChanged) buildPaperBitmap()
        if (sheetChanged || focusChanged) {
            stopDemo()
            relayout(animate = !sheetChanged)
        } else {
            viewBgValid = false
            invalidate()
        }
    }

    fun dip() {
        ink = 1f
        listener?.onInkChanged(ink)
    }

    fun undo() {
        val sh = sheet ?: return
        if (sh.undo(sealTypeface)) invalidate()
    }

    fun clear() {
        sheet?.clear()
        invalidate()
    }

    // ============================================================ 视口与背景

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        desk?.recycle()
        desk = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { SheetPainter.drawDesk(Canvas(it), w, h, density) }
        viewBg?.recycle()
        viewBg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        clearLive()
        relayout(animate = false)
    }

    private fun targetViewport(): FloatArray? {
        val g = geometry ?: return null
        if (width <= 0 || height <= 0) return null
        val pad = 18f * density
        val aw = width - insetEnd - 2 * pad
        val ah = height - insetTop - insetBottom - 2 * pad
        if (aw <= 0 || ah <= 0) return null
        val r = if (focus >= 0) g.focusRect(focus) else RectF(0f, 0f, g.width, g.height)
        val sc = min(aw / r.width(), ah / r.height())
        val cx = pad + aw / 2f
        val cy = insetTop + pad + ah / 2f
        return floatArrayOf(sc, cx - r.centerX() * sc, cy - r.centerY() * sc)
    }

    private fun relayout(animate: Boolean) {
        val t = targetViewport() ?: return
        // 图块分辨率：按逐字放大时一格的大小来定，写完的字始终清晰
        sheet?.let { sh ->
            val g = geometry
            if (g != null) {
                val pad = 18f * density
                val fr = g.focusRect(0)
                val fs = min((width - insetEnd - 2 * pad) / fr.width(), (height - insetTop - insetBottom - 2 * pad) / fr.height())
                sh.ensureTilePx(ceil(max(fs, t[0])).toInt(), sealTypeface)
            }
        }
        animator?.cancel()
        if (!animate || s <= 0f || current != null) {
            s = t[0]; ox = t[1]; oy = t[2]
            animating = false
            viewBgValid = false
            invalidate()
            return
        }
        val s0 = s; val x0 = ox; val y0 = oy
        animating = true
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280
            interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
            addUpdateListener {
                val f = it.animatedValue as Float
                s = s0 + (t[0] - s0) * f
                ox = x0 + (t[1] - x0) * f
                oy = y0 + (t[2] - y0) * f
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    s = t[0]; ox = t[1]; oy = t[2]
                    animating = false
                    viewBgValid = false
                    invalidate()
                }
            })
            start()
        }
    }

    private fun buildPaperBitmap() {
        val g = geometry ?: return
        paperBmp?.recycle()
        // 每格约 400 像素，整张不超过约 800 万像素
        var sc = 400f
        val area = g.width * g.height
        if (area * sc * sc > 8_000_000f) sc = kotlin.math.sqrt(8_000_000f / area)
        paperBmpScale = sc
        val w = ceil(g.width * sc).toInt()
        val h = ceil(g.height * sc).toInt()
        paperBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            SheetPainter.drawPaper(Canvas(it), g, 0f, 0f, sc, paper, seed = g.target.ordinal + 1, shadow = false)
        }
        viewBgValid = false
    }

    private fun drawPaper(c: Canvas) {
        val g = geometry ?: return
        val pb = paperBmp ?: return
        // 纸影
        val r = SheetPainter.paperRect(g, ox, oy, s)
        shadowPaint.color = Color.argb(70, 0, 0, 0)
        if (g.isDiamond) {
            c.save()
            c.rotate(45f, r.centerX(), r.centerY())
            val half = r.width() / 2f / 1.4142f
            c.drawRect(r.centerX() - half + s * 0.03f, r.centerY() - half + s * 0.05f, r.centerX() + half + s * 0.05f, r.centerY() + half + s * 0.06f, shadowPaint)
            c.restore()
        } else {
            c.drawRect(r.left + s * 0.02f, r.top + s * 0.04f, r.right + s * 0.04f, r.bottom + s * 0.05f, shadowPaint)
        }
        matrix.reset()
        matrix.setScale(s / paperBmpScale, s / paperBmpScale)
        matrix.postTranslate(ox, oy)
        c.drawBitmap(pb, matrix, bmpPaint)
    }

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        maskFilter = android.graphics.BlurMaskFilter(10f * resources.displayMetrics.density, android.graphics.BlurMaskFilter.Blur.NORMAL)
    }

    private fun rebuildViewBg() {
        val bg = viewBg ?: return
        val g = geometry ?: return
        val c = Canvas(bg)
        desk?.let { c.drawBitmap(it, 0f, 0f, null) } ?: c.drawColor(Color.rgb(0x2E, 0x29, 0x25))
        drawPaper(c)
        SheetPainter.drawGrid(c, g, ox, oy, s, grid, paper, density, highlight = if (focus >= 0) -1 else -1)
        when (traceMode) {
            TraceMode.FONT -> for (i in 0 until min(g.n, traceText.length)) {
                if (i != hiddenTraceCell) SheetPainter.drawTraceCell(c, g, ox, oy, s, i, traceText[i], traceTypeface, paper)
            }
            TraceMode.STROKES -> drawStrokeTrace(c, g)
            TraceMode.NONE -> Unit
        }
        viewBgValid = true
    }

    private val tracePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }

    /** 笔顺描红：浅色字形轮廓 + 每笔起笔处标序号。 */
    private fun drawStrokeTrace(c: Canvas, g: SheetGeometry) {
        val red = paper.red || g.isDiamond
        for (i in 0 until min(g.n, traceText.length)) {
            val data = traceStrokes[traceText[i]]
            val cr = g.cell(i)
            if (data == null) {
                // 笔顺库里没有的字（如繁体、生僻字）只在这一格用范字代替
                SheetPainter.drawTraceCell(c, g, ox, oy, s, i, traceText[i], traceTypeface, paper)
                continue
            }
            c.save()
            c.translate(ox + cr.left * s, oy + cr.top * s)
            val k = cr.width() * s / 1024f
            c.scale(k, k)
            tracePaint.style = Paint.Style.FILL
            tracePaint.color = if (red) Color.argb(70, 255, 230, 200) else Color.argb(48, 180, 40, 30)
            for (o in data.outlines) c.drawPath(o, tracePaint)
            numPaint.textSize = 64f
            numPaint.color = if (red) Color.argb(170, 255, 236, 200) else Color.argb(150, 190, 50, 40)
            for ((n, m) in data.medians.withIndex()) {
                val p0 = m.firstOrNull() ?: continue
                c.drawText((n + 1).toString(), p0.x, p0.y + 22f, numPaint)
            }
            c.restore()
        }
    }

    private fun paperClip(): Path {
        val g = geometry ?: return clip
        clip.reset()
        val r = SheetPainter.paperRect(g, ox, oy, s)
        if (g.isDiamond) {
            clip.moveTo(r.centerX(), r.top)
            clip.lineTo(r.right, r.centerY())
            clip.lineTo(r.centerX(), r.bottom)
            clip.lineTo(r.left, r.centerY())
            clip.close()
        } else {
            clip.addRect(r, Path.Direction.CW)
        }
        return clip
    }

    // ============================================================ 绘制

    override fun onDraw(canvas: Canvas) {
        val sh = sheet ?: run { canvas.drawColor(Color.rgb(0x2E, 0x29, 0x25)); return }
        if (animating) {
            desk?.let { canvas.drawBitmap(it, 0f, 0f, null) }
            drawPaper(canvas)
        } else {
            if (!viewBgValid) rebuildViewBg()
            viewBg?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        }
        canvas.save()
        canvas.clipPath(paperClip())
        sh.drawInk(canvas, ox, oy, s)
        for ((k, b) in liveTiles) {
            canvas.drawBitmap(b, (k % LIVE_COLS) * LIVE_T.toFloat(), (k / LIVE_COLS) * LIVE_T.toFloat(), null)
        }
        val cur = current
        if (cur != null && predN > 0) cur.previewTo(canvas, predX, predY, predN)
        canvas.restore()
        if (demo != null) drawDemo(canvas)
        drawHover(canvas)
    }

    // ============================================================ 书写

    /** 正在写字的那个触点（手写笔在用时，手指、手掌的触点不出墨）。 */
    private var activeId = -1
    private val hover = TouchFeel.Hover()
    private val hoverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if (hover.on(event)) { invalidate(); return true }
        return super.onHoverEvent(event)
    }

    /** 悬停时画出笔尖会落在哪里、大概多粗，侧锋时偏向笔毫铺开的一侧。 */
    private fun drawHover(c: Canvas) {
        if (!hover.visible || current != null) return
        val r = max(3f * density, brush.sizeDp * s / CELL_REF * brushSize.coerceIn(0.3f, 3f) * 0.4f)
        hoverPaint.strokeWidth = 1.2f * density
        hoverPaint.color = if (paper.red) Color.argb(170, 255, 236, 200) else Color.argb(150, 60, 40, 30)
        c.drawCircle(hover.x, hover.y, r, hoverPaint)
        c.drawCircle(hover.x, hover.y, 1.6f * density, hoverPaint)
        if (hover.lean[0] != 0f || hover.lean[1] != 0f) {
            c.drawLine(hover.x, hover.y, hover.x + hover.lean[0] * r * 1.6f, hover.y + hover.lean[1] * r * 1.6f, hoverPaint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val sh = sheet ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                TouchFeel.observe(event, i)
                hover.visible = false
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) requestUnbufferedDispatch(event)
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                // 手指先碰了屏幕，接着笔落下：换成用笔写，手指那一笔作废
                val b0 = current
                if (b0 != null && TouchFeel.isStylus(event, i) && event.findPointerIndex(activeId).let { it >= 0 && !TouchFeel.isStylus(event, it) }) {
                    cancelStroke()
                }
                if (current != null || !TouchFeel.accepts(event, i)) return true
                if (animating) animator?.end()
                if (demo != null) stopDemo()
                if (sealMode) {
                    sh.add(SealRecord((event.getX(i) - ox) / s, (event.getY(i) - oy) / s, sealText, 0.2f, sealText.hashCode()), sealTypeface)
                    sealMode = false
                    listener?.onSealPlaced()
                    invalidate()
                    return true
                }
                activeId = event.getPointerId(i)
                if (ink <= 0.001f) listener?.onInkEmpty()
                predictor?.record(event)
                contact.begin(event, i)
                haptics.down()
                currentSeed = Random.nextInt()
                currentInkStart = ink
                currentScale = s
                currentPoints = ArrayList(256)
                current = StrokeBuilder(liveCanvas, brush, inkTone, s / CELL_REF, ink, currentSeed, paper == PaperStyle.XUAN, brushSize, inkStrength)
                addPoints(event, i, includeHistory = false)
                removeCallbacks(holdTick)
                postDelayed(holdTick, 16)
            }
            MotionEvent.ACTION_MOVE -> {
                val b = current ?: return true
                val i = event.findPointerIndex(activeId)
                if (i < 0) return true
                TouchFeel.observe(event, i)
                predictor?.record(event)
                addPoints(event, i, includeHistory = true)
                ink = b.inkLeft
                predict()
                reportInk()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val b = current ?: return true
                val i = event.actionIndex
                if (event.getPointerId(i) != activeId) return true
                activeId = -1
                // 系统判定这是误触（比如手掌），整笔不要
                if (Build.VERSION.SDK_INT >= 33 && event.flags and MotionEvent.FLAG_CANCELED != 0) { cancelStroke(); invalidate(); return true }
                addPoints(event, i, includeHistory = true)
                commitStroke(b)
            }
            MotionEvent.ACTION_CANCEL -> {
                val b = current ?: return true
                activeId = -1
                if (Build.VERSION.SDK_INT >= 33 && event.flags and MotionEvent.FLAG_CANCELED != 0) { cancelStroke(); invalidate(); return true }
                commitStroke(b)
            }
        }
        return true
    }

    private fun addPoints(e: MotionEvent, i: Int, includeHistory: Boolean) {
        val b = current ?: return
        b.resetDirty()
        val rec = picture.beginRecording(width, height)
        b.canvas = rec
        if (includeHistory) {
            for (h in 0 until e.historySize) {
                val lv = TouchFeel.leanVector(e, h, i)
                addPoint(b, e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h), TouchFeel.pressure(e, h, i), contact.ratio(e, h, i), lv[0], lv[1])
            }
        }
        val lv = TouchFeel.leanVector(e, -1, i)
        addPoint(b, e.getX(i), e.getY(i), e.eventTime, TouchFeel.pressure(e, -1, i), contact.ratio(e, -1, i), lv[0], lv[1])
        picture.endRecording()
        flushPicture(b.dirty)
        haptics.depth(b.currentDepth)
    }

    private fun addPoint(b: StrokeBuilder, x: Float, y: Float, t: Long, pr: Float, ct: Float = holdContact, lx: Float = holdLeanX, ly: Float = holdLeanY) {
        currentPoints += InkPoint((x - ox) / currentScale, (y - oy) / currentScale, t, pr, ct, lx, ly)
        b.add(InkPoint(x, y, t, pr, ct, lx, ly))
        holdX = x; holdY = y; holdPr = pr; holdContact = ct; holdLeanX = lx; holdLeanY = ly; holdT = SystemClock.uptimeMillis()
    }

    // 按住不动时系统不一定发移动事件；每帧补一个原地的点（也记进笔画），笔才会慢慢压开、墨慢慢洇出
    private var holdX = 0f
    private var holdY = 0f
    private var holdPr = -1f
    private var holdT = 0L
    private val holdTick = object : Runnable {
        override fun run() {
            val b = current ?: return
            val now = SystemClock.uptimeMillis()
            if (now - holdT >= 24) {
                b.resetDirty()
                val rec = picture.beginRecording(width, height)
                b.canvas = rec
                addPoint(b, holdX, holdY, now, holdPr)
                picture.endRecording()
                flushPicture(b.dirty)
                haptics.depth(b.currentDepth)
                ink = b.inkLeft
            }
            postDelayed(this, 16)
        }
    }

    /** 把刚录下的一小段墨回放到它碰到的活动层小块上。 */
    private fun flushPicture(dirty: RectF) {
        if (dirty.isEmpty || width <= 0) return
        val c0 = max(0, floor(dirty.left / LIVE_T).toInt())
        val r0 = max(0, floor(dirty.top / LIVE_T).toInt())
        val c1 = min((width - 1) / LIVE_T, floor(dirty.right / LIVE_T).toInt())
        val r1 = min((height - 1) / LIVE_T, floor(dirty.bottom / LIVE_T).toInt())
        for (r in r0..r1) for (c in c0..c1) {
            val k = r * LIVE_COLS + c
            val bmp = liveTiles.getOrPut(k) { Bitmap.createBitmap(LIVE_T, LIVE_T, Bitmap.Config.ARGB_8888) }
            liveCanvas.setBitmap(bmp)
            liveCanvas.save()
            liveCanvas.translate(-c * LIVE_T.toFloat(), -r * LIVE_T.toFloat())
            liveCanvas.drawPicture(picture)
            liveCanvas.restore()
        }
        liveCanvas.setBitmap(null)
        invalidate()
    }

    private fun commitStroke(b: StrokeBuilder) {
        removeCallbacks(holdTick)
        b.resetDirty()
        val rec = picture.beginRecording(width, height)
        b.canvas = rec
        b.finish()
        picture.endRecording()
        ink = b.inkLeft
        current = null
        predN = 0
        val sh = sheet
        if (sh != null && currentPoints.isNotEmpty()) {
            sh.add(StrokeRecord(currentPoints, b.brush, b.ink, currentInkStart, currentSeed, currentScale, paper == PaperStyle.XUAN, brushSize, inkStrength), sealTypeface)
        }
        clearLive()
        listener?.onInkChanged(ink)
        listener?.onStrokeEnd()
        invalidate()
    }

    private fun cancelStroke() {
        removeCallbacks(holdTick)
        current = null
        predN = 0
        clearLive()
    }

    private fun clearLive() {
        liveTiles.values.forEach { it.recycle() }
        liveTiles.clear()
    }

    private fun predict() {
        predN = 0
        val pe = predictor?.predict() ?: return
        val n = min(predX.size, pe.historySize + 1)
        var k = 0
        for (h in 0 until pe.historySize) {
            if (k >= n - 1) break
            predX[k] = pe.getHistoricalX(h); predY[k] = pe.getHistoricalY(h); k++
        }
        predX[k] = pe.x; predY[k] = pe.y; k++
        // 预测点离笔尖太远时不画，避免甩出一道
        val b = current
        if (b != null && hypot(pe.x - b.tipX, pe.y - b.tipY) > 60f * density) { pe.recycle(); return }
        predN = k
        pe.recycle()
    }

    private var lastInkReport = 0L
    private fun reportInk() {
        val now = SystemClock.uptimeMillis()
        if (now - lastInkReport > 120) {
            lastInkReport = now
            listener?.onInkChanged(ink)
        }
    }

    // ============================================================ 笔顺演示

    private var demoQueue: List<kotlin.Pair<Int, StrokeData>> = emptyList()
    private var demoCell = 0

    /** 按顺序演示若干格的笔顺：整条模式下一字接一字写完。 */
    fun playStrokeOrder(items: List<kotlin.Pair<Int, StrokeData>>) {
        if (items.isEmpty()) return
        demoQueue = items.drop(1)
        startDemo(items[0].first, items[0].second)
    }

    fun playStrokeOrder(data: StrokeData) {
        playStrokeOrder(listOf(kotlin.Pair(if (focus >= 0) focus else 0, data)))
    }

    private fun startDemo(cell: Int, data: StrokeData) {
        demoCell = cell
        demo = data
        val t = Teach.of(data)
        demoTeach = t
        demoDurations = LongArray(data.count) { i -> t.duration(i).toLong() }
        demoStart = now()
        if (hiddenTraceCell != cell) {
            hiddenTraceCell = cell
            viewBgValid = false
        }
        postInvalidateOnAnimation()
    }

    fun stopDemo() {
        demoQueue = emptyList()
        if (hiddenTraceCell >= 0) {
            hiddenTraceCell = -1
            viewBgValid = false
        }
        if (demo == null) return
        demo = null
        demoTeach = null
        listener?.onDemoFinished()
        invalidate()
    }

    /** 演示：毛笔按楷书笔法一笔一笔写，墨迹随提按变粗变细；底部字幕写这一笔、这一段的笔法。 */
    private fun drawDemo(c: Canvas) {
        val d = demo ?: return
        val tc = demoTeach ?: return
        val g = geometry ?: return
        val cr = g.cell(demoCell.coerceIn(0, g.n - 1))
        val elapsed = now() - demoStart
        c.save()
        c.translate(ox + cr.left * s, oy + cr.top * s)
        val k = cr.width() * s / 1024f
        c.scale(k, k)
        val red = paper.red || g.isDiamond
        val doneColor = if (red) Color.argb(235, 0x1C, 0x18, 0x15) else Color.argb(235, 0xB8, 0x24, 0x1C)
        val guide = if (red) Color.argb(80, 255, 235, 210) else Color.argb(52, 120, 40, 30)
        demoPaint.style = Paint.Style.FILL
        demoPaint.color = guide
        for (o in d.outlines) c.drawPath(o, demoPaint)
        var t = elapsed
        var finished = true
        var caption: String? = null
        for (i in 0 until d.count) {
            val dur = demoDurations[i]
            if (t >= dur + GAP) {
                YunbiPainter.drawInk(c, tc.plans[i], Float.MAX_VALUE, doneColor, tc.rMax, d.outlines[i])
                t -= dur + GAP
                continue
            }
            finished = false
            if (t > 0) {
                YunbiPainter.drawInk(c, tc.plans[i], t.toFloat(), doneColor, tc.rMax, d.outlines[i])
                YunbiPainter.at(tc.plans[i], t.toFloat())?.let { at ->
                    if (!at.done) YunbiPainter.drawBrush(c, at, tc.rMax)
                    caption = "「${d.char}」" + YunbiPainter.caption(i, tc.kinds[i], at.stage)
                }
            }
            break
        }
        c.restore()
        caption?.let { drawDemoCaption(c, it) }
        if (!finished) {
            postInvalidateOnAnimation()
        } else if (demoQueue.isNotEmpty() && elapsed > totalDemo() + 500) {
            val next = demoQueue.first()
            demoQueue = demoQueue.drop(1)
            startDemo(next.first, next.second)
        } else if (elapsed > totalDemo() + 1400) {
            demo = null
            demoTeach = null
            hiddenTraceCell = -1
            viewBgValid = false
            listener?.onDemoFinished()
            invalidate()
        } else {
            postInvalidateOnAnimation()
        }
    }

    private fun drawDemoCaption(c: Canvas, text: String) {
        capPaint.textSize = 14f * density
        val w = capPaint.measureText(text) + 28f * density
        val cx = (width - insetEnd) / 2f
        val y = height - insetBottom - 24f * density
        demoPaint.style = Paint.Style.FILL
        demoPaint.color = Color.argb(215, 0x23, 0x1C, 0x18)
        c.drawRoundRect(cx - w / 2f, y - 22f * density, cx + w / 2f, y + 10f * density, 16f * density, 16f * density, demoPaint)
        capPaint.color = Color.rgb(0xF6, 0xE7, 0xC8)
        c.drawText(text, cx, y, capPaint)
    }

    private fun totalDemo(): Long = demoDurations.sum() + GAP * demoDurations.size

    companion object {
        private const val LIVE_T = 256
        private const val LIVE_COLS = 64
        private const val GAP = 140L
    }
}
