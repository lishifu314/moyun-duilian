package com.moyun.duilian.brush

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.view.MotionEvent
import android.view.View
import androidx.input.motionprediction.MotionEventPredictor
import com.moyun.duilian.fonts.CalligraphyFont
import kotlin.math.max
import kotlin.random.Random

/**
 * 手写画布。
 *
 * 流畅的做法：
 * 1. 墨迹画在一张离屏位图上，每次只增量画新来的点，onDraw 只是贴图；
 * 2. 读取 MotionEvent 的历史点（getHistoricalX），高刷屏和手写笔不丢点；
 * 3. 按下时 requestUnbufferedDispatch，跳过系统按帧合批，降低延迟；
 * 4. 用 MotionEventPredictor 预测下一两帧的位置，先画一段「预览墨」，抬笔或新点到达后丢弃。
 */
class BrushCanvasView(context: Context) : View(context) {

    interface Listener {
        fun onInkChanged(ink: Float)
        fun onStrokeCountChanged(count: Int)
        fun onInkEmpty()
        fun onSealPlaced()
    }

    var listener: Listener? = null

    var brush: BrushType = BrushType.ZHONG_KAI
    var inkTone: InkTone = InkTone.THICK
    var paper: WritePaper = WritePaper.XUAN
        set(value) { field = value; rebuildBackground(); invalidate() }
    var grid: GridStyle = GridStyle.MI
        set(value) { field = value; rebuildBackground(); invalidate() }
    var traceText: String = ""
        set(value) { field = value; rebuildBackground(); invalidate() }
    var traceFont: CalligraphyFont = CalligraphyFont.KAI
        set(value) { field = value; rebuildBackground(); invalidate() }
    /** 字格边长（dp） */
    var cellDp: Float = 150f
        set(value) { field = value; rebuildBackground(); invalidate() }

    /** 盖章模式：下一次点按放置印章 */
    var sealMode = false
    var sealText = "墨韵"

    var ink: Float = 1f
        private set

    private val density = resources.displayMetrics.density
    private var inkLayer: Bitmap? = null
    private var inkCanvas: Canvas? = null
    private var background: Bitmap? = null
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val strokes = ArrayList<Any>() // StrokeRecord 或 SealRecord，按时间顺序
    private var current: StrokeBuilder? = null
    private var currentPoints = ArrayList<InkPoint>()
    private var currentInkStart = 1f
    private var currentSeed = 0

    private val predictor: MotionEventPredictor? = runCatching { MotionEventPredictor.newInstance(this) }.getOrNull()
    private var predicted: MotionEvent? = null
    private var previewLayer: Bitmap? = null
    private var previewCanvas: Canvas? = null

    private val sealTypeface: Typeface by lazy { CalligraphyFont.typeface(context, CalligraphyFont.SONG) }

    init {
        isFocusable = true
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    fun dip() {
        ink = 1f
        listener?.onInkChanged(ink)
    }

    fun undo() {
        if (strokes.isEmpty()) return
        strokes.removeAt(strokes.size - 1)
        redrawAll()
        listener?.onStrokeCountChanged(strokes.size)
    }

    fun clear() {
        strokes.clear()
        redrawAll()
        listener?.onStrokeCountChanged(0)
    }

    val strokeCount: Int get() = strokes.size

    /** 导出：纸 + 墨（可选不含字格与临摹字）。 */
    fun export(includeGuides: Boolean): Bitmap {
        val w = max(1, width)
        val h = max(1, height)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        if (includeGuides) {
            background?.let { c.drawBitmap(it, 0f, 0f, null) }
        } else {
            PaperPainter.draw(c, w, h, paper, GridStyle.NONE, cellDp * density, density)
        }
        inkLayer?.let { c.drawBitmap(it, 0f, 0f, null) }
        return out
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        inkLayer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        inkCanvas = Canvas(inkLayer!!)
        previewLayer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        previewCanvas = Canvas(previewLayer!!)
        rebuildBackground()
        redrawAll()
    }

    private fun rebuildBackground() {
        if (width <= 0 || height <= 0) return
        val bg = background?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bg)
        val cell = cellDp * density
        PaperPainter.draw(c, width, height, paper, grid, cell, density)
        PaperPainter.drawTrace(c, width, height, traceText, CalligraphyFont.typeface(context, traceFont), cell, paper)
        background = bg
    }

    private fun redrawAll() {
        val layer = inkLayer ?: return
        layer.eraseColor(0)
        val c = inkCanvas ?: return
        for (s in strokes) {
            when (s) {
                is StrokeRecord -> {
                    val b = StrokeBuilder(c, s.brush, s.ink, s.density, s.inkAtStart, s.seed, paper == WritePaper.XUAN)
                    s.points.forEach(b::add)
                    b.finish()
                }
                is SealRecord -> SealPainter.draw(c, s, sealTypeface)
            }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        background?.let { canvas.drawBitmap(it, 0f, 0f, bitmapPaint) }
        inkLayer?.let { canvas.drawBitmap(it, 0f, 0f, bitmapPaint) }
        if (predicted != null) previewLayer?.let { canvas.drawBitmap(it, 0f, 0f, bitmapPaint) }
    }

    private fun pressureOf(e: MotionEvent, pos: Int = -1): Float {
        val stylus = e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS
        if (!stylus) return -1f
        return if (pos < 0) e.pressure else e.getHistoricalPressure(pos)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val c = inkCanvas ?: return false
        // 只认第一根手指，避免手掌误触
        if (event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER) return true

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) requestUnbufferedDispatch(event)
                parent?.requestDisallowInterceptTouchEvent(true)
                if (sealMode) {
                    val seal = SealRecord(event.x, event.y, sealText, max(cellDp * density * 0.38f, 44f * density), Random.nextInt())
                    SealPainter.draw(c, seal, sealTypeface)
                    strokes += seal
                    sealMode = false
                    listener?.onSealPlaced()
                    listener?.onStrokeCountChanged(strokes.size)
                    invalidate()
                    return true
                }
                if (ink <= 0.001f) listener?.onInkEmpty()
                predictor?.record(event)
                currentSeed = Random.nextInt()
                currentInkStart = ink
                currentPoints = ArrayList()
                current = StrokeBuilder(c, brush, inkTone, density, ink, currentSeed, paper == WritePaper.XUAN)
                addPoint(InkPoint(event.x, event.y, event.eventTime, pressureOf(event)))
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val b = current ?: return true
                predictor?.record(event)
                for (h in 0 until event.historySize) {
                    addPoint(InkPoint(event.getHistoricalX(h), event.getHistoricalY(h), event.getHistoricalEventTime(h), pressureOf(event, h)))
                }
                addPoint(InkPoint(event.x, event.y, event.eventTime, pressureOf(event)))
                ink = b.inkLeft
                drawPrediction()
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val b = current ?: return true
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    addPoint(InkPoint(event.x, event.y, event.eventTime, pressureOf(event)))
                }
                b.finish()
                ink = b.inkLeft
                strokes += StrokeRecord(currentPoints, b.brush, b.ink, currentInkStart, currentSeed, density)
                current = null
                predicted?.recycle()
                predicted = null
                listener?.onInkChanged(ink)
                listener?.onStrokeCountChanged(strokes.size)
                invalidate()
            }
        }
        return true
    }

    private fun addPoint(p: InkPoint) {
        currentPoints += p
        current?.add(p)
    }

    private var lastInkReport = 0L

    /** 预测墨：画在单独的预览层上，用一支临时笔从最后一点画到预测点，不耗墨、不入记录。 */
    private fun drawPrediction() {
        val pl = previewLayer ?: return
        val pc = previewCanvas ?: return
        predicted?.recycle()
        predicted = predictor?.predict()
        pl.eraseColor(0)
        val pe = predicted ?: return
        val last = currentPoints.lastOrNull() ?: return
        val temp = StrokeBuilder(pc, brush, inkTone, density, ink, currentSeed, false)
        temp.add(last)
        temp.add(InkPoint(pe.x, pe.y, pe.eventTime.coerceAtLeast(last.t + 8), last.pressure))
        // 节流上报墨量，避免每个点都触发界面重组
        val now = System.currentTimeMillis()
        if (now - lastInkReport > 120) {
            lastInkReport = now
            listener?.onInkChanged(ink)
        }
    }
}
