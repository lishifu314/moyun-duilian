package com.moyun.duilian.brush

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * 让屏幕上的笔更像毛笔的几样输入：
 * - 手写笔：压力决定按多深（压感曲线可调轻重）；笔身放斜时笔肚贴纸更多（侧锋），笔毫倒向笔杆的另一侧。
 * - 手指：没有压力，按快慢和停留估算；设备报告接触面积时，压得重、指腹铺开，笔也压得深。
 * - 手写笔在用时，手指和手掌碰到屏幕不出墨（防误触，可关）。
 * - 震动：落笔轻轻一下，按到很深（顿笔）时再轻轻一下，可以在设置里关掉；也遵从系统的触感反馈开关。
 *
 * 笔支持哪些（压感、倾斜、方位、悬停）不靠猜：边写边看笔真的报上来了什么，没有的就自动退回手指的算法。
 */
object TouchFeel {

    /** 这支笔实际报上来的能力。 */
    data class Caps(
        val stylus: Boolean = false,
        val name: String = "",
        val pressure: Boolean = false,
        val tilt: Boolean = false,
        val orientation: Boolean = false,
        val hover: Boolean = false,
        /** 笔有压感轴，但写下来压力一直不变（很多被动笔只报 0 或 1）。 */
        val pressureFlat: Boolean = false,
    )

    var caps by mutableStateOf(Caps())
        private set

    /** 压感曲线：1 是原样；大于 1 要按得更重才粗（手重的人用），小于 1 轻轻一按就粗。 */
    var curve = 1f

    /** 手写笔在用时，手指和手掌不出墨。 */
    var rejectFingers = true

    private var samples = 0
    private var pMin = 2f
    private var pMax = -1f
    private var tiltMax = 0f
    private var orientSpread = 0f
    private var orientFirst = Float.NaN

    fun isStylus(e: MotionEvent, i: Int = 0): Boolean = e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS

    /** 这个触点能不能写字：笔一直能；手指在「手写笔在用 + 防误触」时不能。 */
    fun accepts(e: MotionEvent, i: Int): Boolean {
        val tool = e.getToolType(i)
        if (tool == MotionEvent.TOOL_TYPE_STYLUS) return true
        if (tool == MotionEvent.TOOL_TYPE_ERASER) return false
        return !(rejectFingers && caps.stylus)
    }

    /** 记下笔报上来的数值，判断它真的支持什么。 */
    fun observe(e: MotionEvent, i: Int) {
        if (!isStylus(e, i)) return
        var c = caps
        if (!c.stylus) c = c.copy(stylus = true, name = e.device?.name.orEmpty())
        val p = e.getPressure(i)
        samples++
        pMin = minOf(pMin, p); pMax = maxOf(pMax, p)
        val tilt = e.getAxisValue(MotionEvent.AXIS_TILT, i)
        tiltMax = maxOf(tiltMax, abs(tilt))
        val o = e.getOrientation(i)
        if (orientFirst.isNaN()) orientFirst = o
        orientSpread = maxOf(orientSpread, abs(o - orientFirst))
        val range = e.device?.getMotionRange(MotionEvent.AXIS_PRESSURE, InputDevice.SOURCE_STYLUS)
        val varies = pMax - pMin > 0.06f
        c = c.copy(
            pressure = c.pressure || varies,
            pressureFlat = !varies && samples > 60 && range != null,
            tilt = c.tilt || tiltMax > 0.05f,
            orientation = c.orientation || orientSpread > 0.05f,
        )
        if (c != caps) caps = c
    }

    /** 忘掉检测到的笔（测试用）。 */
    fun reset() {
        caps = Caps(); samples = 0; pMin = 2f; pMax = -1f; tiltMax = 0f; orientSpread = 0f; orientFirst = Float.NaN
    }

    fun hovered(e: MotionEvent) {
        if (isStylus(e) && !caps.hover) caps = caps.copy(hover = true, stylus = true)
    }

    /** 手写笔：压力（过一遍压感曲线）加上倾斜。手指、或笔其实不报压力时返回 -1，交给笔触模型按速度估算。 */
    fun pressure(e: MotionEvent, h: Int = -1, i: Int = 0): Float {
        if (!isStylus(e, i) || !caps.pressure) return -1f
        val raw = (if (h < 0) e.getPressure(i) else e.getHistoricalPressure(i, h)).coerceIn(0f, 1f)
        val p = raw.pow(curve.coerceIn(0.4f, 2.5f))
        val lean = lean(e, h, i)
        return (p + (1f - p) * 0.4f * lean.pow(1.5f)).coerceIn(0f, 1f)
    }

    /** 倾斜程度 0..1（0 是笔竖直）。不支持倾斜时为 0。 */
    fun lean(e: MotionEvent, h: Int = -1, i: Int = 0): Float {
        if (!isStylus(e, i) || !caps.tilt) return 0f
        val tilt = if (h < 0) e.getAxisValue(MotionEvent.AXIS_TILT, i) else e.getHistoricalAxisValue(MotionEvent.AXIS_TILT, i, h)
        return sin(tilt.coerceIn(0f, 1.3f))
    }

    /**
     * 侧锋：笔杆倒向哪边，笔毫就铺向另一边。返回笔毫铺开方向乘倾斜程度（屏幕坐标，y 向下）。
     * 笔不报方位时，只用倾斜加粗，不定方向。笔杆接近竖直（中锋）时为 0。
     */
    fun leanVector(e: MotionEvent, h: Int = -1, i: Int = 0): FloatArray {
        val l = lean(e, h, i)
        if (l < 0.25f || !caps.orientation) return ZERO
        val o = if (h < 0) e.getOrientation(i) else e.getHistoricalOrientation(i, h)
        // orientation：0 = 笔顶朝屏幕上方，正值向右转。笔顶朝 (sin o, -cos o)，笔毫铺向相反方向
        val k = ((l - 0.25f) / 0.6f).coerceIn(0f, 1f)
        return floatArrayOf(-sin(o) * k, cos(o) * k)
    }

    private val ZERO = floatArrayOf(0f, 0f)

    /** 手指接触面积：相对落笔那一刻的倍数。设备不报告、或者是手写笔时返回 0。 */
    class Contact {
        private var base = 0f

        fun begin(e: MotionEvent, i: Int = 0) {
            base = if (isStylus(e, i)) 0f else major(e, -1, i)
        }

        fun ratio(e: MotionEvent, h: Int = -1, i: Int = 0): Float {
            if (base <= 0f || isStylus(e, i)) return 0f
            val m = major(e, h, i)
            return if (m <= 0f) 0f else (m / base).coerceIn(0.5f, 2.5f)
        }

        private fun major(e: MotionEvent, h: Int, i: Int): Float {
            val m = if (h < 0) e.getTouchMajor(i) else e.getHistoricalTouchMajor(i, h)
            if (m > 0f) return m
            return if (h < 0) e.getSize(i) else e.getHistoricalSize(i, h)
        }
    }

    /** 轻微震动。enabled 为 false 时什么也不做。 */
    class Haptics(private val view: View) {
        var enabled = true
        private var heavy = false
        private var last = 0L

        fun down() {
            heavy = false
            if (enabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }

        /** 笔按下的深度；从浅按到很深时（顿笔）轻轻一下。 */
        fun depth(d: Float) {
            if (!enabled) return
            val now = SystemClock.uptimeMillis()
            if (!heavy && d > 0.8f && now - last > 260) {
                heavy = true
                last = now
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            } else if (heavy && d < 0.55f) {
                heavy = false
            }
        }
    }

    /** 悬停时屏幕上画一个小圈，表示笔尖落下的位置和大概的粗细。 */
    class Hover {
        var x = 0f
        var y = 0f
        var visible = false
        var lean = FloatArray(2)

        /** 处理悬停事件；返回 true 表示要重画。 */
        fun on(e: MotionEvent): Boolean {
            if (!isStylus(e)) return false
            hovered(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                    x = e.x; y = e.y; visible = true
                    lean = leanVector(e)
                }
                MotionEvent.ACTION_HOVER_EXIT -> visible = false
                else -> return false
            }
            return true
        }
    }
}
