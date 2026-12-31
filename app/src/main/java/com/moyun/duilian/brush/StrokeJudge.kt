package com.moyun.duilian.brush

import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/** 基本笔画，附运笔要领。 */
enum class StrokeKind(val label: String, val tip: String) {
    DIAN("点", "点：轻轻落笔，向右下一按，像石块落地，收笔往回一提，不要拖长。"),
    HENG("横", "横：笔尖先向左一顶再落下（逆锋起笔），向右平稳行笔、略向上斜，到头轻轻一顿再收回。"),
    SHU("竖", "竖：笔尖先向上一顶再落下，稍按后垂直往下走，不要歪；收笔或停住回锋（垂露），或边走边提成尖（悬针）。"),
    PIE("撇", "撇：落笔稍按，向左下走，越走越轻，最后把笔尖送出去，形成尖尾。"),
    NA("捺", "捺：轻起笔向右下走，越走越按得重，到捺脚处顿一下，再向右平着提笔出尖。"),
    TI("提", "提：先按一下，然后快速向右上方挑出去，干脆利落。"),
    ZHE("折", "折：走到转角处先稍提笔，再向下用力一按换方向，转角要方、要有力。"),
    GOU("钩", "钩：走到钩的地方先停一下蓄力，再朝钩的方向快速踢出，笔尖收尖。"),
    ;

    companion object {
        /** 按中线的走向粗略判断是哪种笔画（坐标 y 向下）。 */
        fun of(m: List<PointF>): StrokeKind {
            if (m.size < 2) return DIAN
            var len = 0f
            for (k in 1 until m.size) len += hypot(m[k].x - m[k - 1].x, m[k].y - m[k - 1].y)
            val dx = m.last().x - m.first().x
            val dy = m.last().y - m.first().y
            // 转折：中途方向变化很大
            var maxTurn = 0f
            var turnAt = 0f
            var acc = 0f
            for (k in 1 until m.size - 1) {
                val ax = m[k].x - m[k - 1].x; val ay = m[k].y - m[k - 1].y
                val bx = m[k + 1].x - m[k].x; val by = m[k + 1].y - m[k].y
                val la = hypot(ax, ay); val lb = hypot(bx, by)
                acc += la
                if (la < 1f || lb < 1f) continue
                val cos = ((ax * bx + ay * by) / (la * lb)).coerceIn(-1f, 1f)
                val turn = acos(cos)
                if (turn > maxTurn) { maxTurn = turn; turnAt = acc / len }
            }
            if (len < 150f) return if (dx > 0 && dy < 0) TI else DIAN
            if (maxTurn > 1.1f) return if (turnAt > 0.72f) GOU else ZHE
            val ax = abs(dx); val ay = abs(dy)
            return when {
                ax > ay * 2.2f -> if (dx > 0) (if (dy < -ax * 0.25f) TI else HENG) else HENG
                ay > ax * 2.2f -> SHU
                dx < 0 && dy > 0 -> PIE
                dx > 0 && dy > 0 -> NA
                dx > 0 && dy < 0 -> TI
                else -> PIE
            }
        }
    }
}

/**
 * 比较用户写的一笔和标准中线（都在 1024 字格坐标里），给出具体的指点。
 * 只看位置与走向，不苛求粗细，所以初学者也能一步步跟下来。
 */
object StrokeJudge {

    data class Result(val good: Boolean, val retry: Boolean, val text: String)

    private const val N = 24

    fun judge(user: List<PointF>, median: List<PointF>): Result {
        val kind = StrokeKind.of(median)
        if (user.size < 2 || length(user) < 18f) {
            return Result(false, true, "这一下只点了个点。按住往${dirWord(median.first(), median.last())}拉，写出「${kind.label}」")
        }
        val u = resample(user)
        val m = resample(median)
        val mLen = max(40f, length(median))
        val uLen = length(user)

        // 方向反了：从终点写到了起点
        val fwd = dist(u.first(), m.first()) + dist(u.last(), m.last())
        val rev = dist(u.first(), m.last()) + dist(u.last(), m.first())
        if (mLen > 160f && rev < fwd * 0.6f) {
            return Result(false, true, "方向反了：「${kind.label}」要从${where(m.first())}起笔，往${dirWord(m.first(), m.last())}写")
        }

        var avg = 0f
        for (k in 0 until N) avg += dist(u[k], m[k])
        avg /= N
        val start = dist(u.first(), m.first())
        val end = dist(u.last(), m.last())

        if (avg > 230f) {
            return Result(false, true, "这一笔离红色的位置太远了，看准起笔的红点，从那里往${dirWord(m.first(), m.last())}写")
        }

        val notes = ArrayList<String>()
        if (start > 120f) notes += "起笔偏${offsetWord(u.first(), m.first())}了"
        val ratio = uLen / mLen
        if (ratio < 0.65f) notes += "写短了，再往${dirWord(m.first(), m.last())}多走一些"
        else if (ratio > 1.5f) notes += "写长了，到箭头处就收笔"
        else if (end > 140f) notes += "收笔偏${offsetWord(u.last(), m.last())}了"
        if (notes.isEmpty() && avg > 95f) notes += "整体偏${offsetWord(centroid(u), centroid(m))}了一些"

        return if (notes.isEmpty()) {
            Result(true, false, praise(kind))
        } else {
            Result(false, false, notes.joinToString("，") + "。" + kind.tip.substringAfter('：'))
        }
    }

    private fun praise(kind: StrokeKind) = when (kind) {
        StrokeKind.HENG -> "这一横写得平稳，好"
        StrokeKind.SHU -> "这一竖很直，好"
        StrokeKind.PIE -> "撇的走向对了，好"
        StrokeKind.NA -> "捺写出来了，好"
        StrokeKind.DIAN -> "点得到位，好"
        StrokeKind.TI -> "提得利落，好"
        StrokeKind.ZHE -> "转折到位，好"
        StrokeKind.GOU -> "钩写对了，好"
    }

    // ---------------------------------------------------------------- 工具

    fun length(p: List<PointF>): Float {
        var l = 0f
        for (k in 1 until p.size) l += hypot(p[k].x - p[k - 1].x, p[k].y - p[k - 1].y)
        return l
    }

    private fun resample(p: List<PointF>): List<PointF> {
        val total = length(p)
        if (total <= 0f) return List(N) { p.first() }
        val out = ArrayList<PointF>(N)
        val step = total / (N - 1)
        var acc = 0f
        var k = 1
        out += p.first()
        var prev = p.first()
        var target = step
        while (out.size < N - 1 && k < p.size) {
            val seg = hypot(p[k].x - prev.x, p[k].y - prev.y)
            if (acc + seg >= target && seg > 0f) {
                val r = (target - acc) / seg
                val q = PointF(prev.x + (p[k].x - prev.x) * r, prev.y + (p[k].y - prev.y) * r)
                out += q
                acc = target
                prev = q
                target += step
            } else {
                acc += seg
                prev = p[k]
                k++
            }
        }
        while (out.size < N) out += p.last()
        return out
    }

    private fun dist(a: PointF, b: PointF) = hypot(a.x - b.x, a.y - b.y)

    private fun centroid(p: List<PointF>): PointF {
        var x = 0f; var y = 0f
        for (q in p) { x += q.x; y += q.y }
        return PointF(x / p.size, y / p.size)
    }

    /** 实际点相对目标点偏到了哪边。 */
    private fun offsetWord(actual: PointF, target: PointF): String {
        val dx = actual.x - target.x
        val dy = actual.y - target.y
        val h = if (abs(dx) > 50f) (if (dx > 0) "右" else "左") else ""
        val v = if (abs(dy) > 50f) (if (dy > 0) "下" else "上") else ""
        return when {
            h.isNotEmpty() && v.isNotEmpty() -> if (abs(dx) > abs(dy) * 2) h else if (abs(dy) > abs(dx) * 2) v else h + v
            h.isNotEmpty() -> h
            v.isNotEmpty() -> v
            else -> "一点"
        }
    }

    /** 从 a 到 b 的走向，用于「往右下写」。 */
    private fun dirWord(a: PointF, b: PointF): String {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val l = sqrt(dx * dx + dy * dy)
        if (l < 1f) return "下"
        val h = if (abs(dx) / l > 0.38f) (if (dx > 0) "右" else "左") else ""
        val v = if (abs(dy) / l > 0.38f) (if (dy > 0) "下" else "上") else ""
        return (h + v).ifEmpty { "下" }
    }

    /** 字格里的大致方位。 */
    private fun where(p: PointF): String {
        val col = when { p.x < 1024f / 3 -> "左"; p.x > 1024f * 2 / 3 -> "右"; else -> "中" }
        val row = when { p.y < 1024f / 3 -> "上"; p.y > 1024f * 2 / 3 -> "下"; else -> "中" }
        return when {
            row == "中" && col == "中" -> "正中"
            row == "中" -> "${col}边"
            col == "中" -> "${row}边"
            else -> "$col$row"
        }.let { if (it.length == 2 && it[1] in "上下") it + "方" else it }
    }

}
