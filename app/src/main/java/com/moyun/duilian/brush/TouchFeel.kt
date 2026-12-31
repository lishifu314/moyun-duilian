package com.moyun.duilian.brush

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.pow
import kotlin.math.sin

/**
 * 让屏幕上的笔更像毛笔的几样输入：
 * - 手写笔：压力决定按多深；笔身放斜时笔肚贴纸更多（侧锋），按下的深度再加一些。
 * - 手指：没有压力，按快慢和停留估算；设备报告接触面积时，压得重、指腹铺开，笔也压得深。
 * - 震动：落笔轻轻一下，按到很深（顿笔）时再轻轻一下，可以在设置里关掉；也遵从系统的触感反馈开关。
 */
object TouchFeel {

    fun isStylus(e: MotionEvent): Boolean = e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS

    /** 手写笔：压力加上倾斜（弧度，0 是笔竖直）。手指返回 -1，交给笔触模型按速度估算。 */
    fun pressure(e: MotionEvent, h: Int = -1): Float {
        if (!isStylus(e)) return -1f
        val p = (if (h < 0) e.pressure else e.getHistoricalPressure(h)).coerceIn(0f, 1f)
        val tilt = if (h < 0) e.getAxisValue(MotionEvent.AXIS_TILT) else e.getHistoricalAxisValue(MotionEvent.AXIS_TILT, h)
        val lean = sin(tilt.coerceIn(0f, 1.3f)).pow(1.5f)
        return (p + (1f - p) * 0.4f * lean).coerceIn(0f, 1f)
    }

    /** 手指接触面积：相对落笔那一刻的倍数。设备不报告、或者是手写笔时返回 0。 */
    class Contact {
        private var base = 0f

        fun begin(e: MotionEvent) {
            base = if (isStylus(e)) 0f else major(e, -1)
        }

        fun ratio(e: MotionEvent, h: Int = -1): Float {
            if (base <= 0f || isStylus(e)) return 0f
            val m = major(e, h)
            return if (m <= 0f) 0f else (m / base).coerceIn(0.5f, 2.5f)
        }

        private fun major(e: MotionEvent, h: Int): Float {
            val m = if (h < 0) e.touchMajor else e.getHistoricalTouchMajor(h)
            if (m > 0f) return m
            return if (h < 0) e.size else e.getHistoricalSize(h)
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
}
