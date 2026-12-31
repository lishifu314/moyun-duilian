package com.moyun.duilian.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * 运笔：楷书基本笔画怎么起笔、行笔、收笔。
 *
 * 笔法要点按传统「永字八法」（侧、勒、努、趯、策、掠、啄、磔）和常见楷书入门讲法整理：
 * 起笔分藏锋（逆入）与露锋（顺入），行笔讲中锋与提按，收笔分回锋（顿后收回）与出锋（边走边提成尖）。
 * 坐标与笔顺库一致：1024 见方的字格，y 向下。
 */
data class Pt(val x: Float, val y: Float)

enum class Stage(val label: String) { QI("起笔"), XING("行笔"), SHOU("收笔") }

/** 起笔方式。 */
enum class Entry(val label: String) { CANG("藏锋逆入"), LU("露锋顺入") }

/** 收笔方式。 */
enum class Exit(val label: String) {
    HUI("顿笔回锋"),
    CHU("提笔出锋"),
    DUN_CHU("顿后平出"),
    ZHU("驻笔回收"),
    GOU("驻锋踢出"),
}

/** 楷书基本笔画。fa 是它在「永字八法」里的名字。 */
enum class Bihua(
    val label: String,
    val fa: String,
    val entry: Entry,
    val exit: Exit,
    val qi: String,
    val xing: String,
    val shou: String,
) {
    DIAN(
        "点", "侧", Entry.LU, Exit.ZHU,
        "笔尖顺势从左上轻轻落下，露一点锋。",
        "向右下边走边按，由轻到重，像高处落下的石块。",
        "按到最重处稍停，再向左上回锋收笔，点要饱满。",
    ),
    HENG(
        "横", "勒", Entry.CANG, Exit.HUI,
        "笔尖先向左逆入，再向右下一顿，把锋藏在里面。",
        "笔杆竖直、中锋向右推，略向右上斜；中段稍提，走得匀而稳。",
        "到头向右下一顿，再向左回锋收笔，不要一甩就走。",
    ),
    SHU(
        "垂露竖", "努", Entry.CANG, Exit.HUI,
        "笔尖先向上逆入，再向右下一顿。",
        "中锋往下走，稍稍提笔，竖要直而有力，不要歪。",
        "到底稍顿，向上回锋，末端圆润，像垂下的露珠。",
    ),
    XUANZHEN(
        "悬针竖", "努", Entry.CANG, Exit.CHU,
        "笔尖先向上逆入，再向右下一顿。",
        "中锋往下走，前段稳，到后段逐渐加快。",
        "最后一段边走边提，把笔锋送出去，末端尖如针。",
    ),
    TI(
        "提", "策", Entry.CANG, Exit.CHU,
        "落笔向右下顿按，先把笔压住。",
        "借着按下去的势，迅速向右上挑，由重到轻。",
        "笔锋送尽成尖，干脆利落，不回锋。",
    ),
    PIE(
        "长撇", "掠", Entry.CANG, Exit.CHU,
        "笔尖向上逆入，向右下一顿。",
        "向左下行笔，由慢到快、由重到轻，略带弧度。",
        "力送到笔尖，撇出尖锋，不能甩笔。",
    ),
    DUANPIE(
        "短撇", "啄", Entry.LU, Exit.CHU,
        "落笔稍按，锋向右上。",
        "短而快，向左下迅速撇出，像鸟啄食。",
        "锋尖短而锐，收得干净。",
    ),
    NA(
        "捺", "磔", Entry.LU, Exit.DUN_CHU,
        "轻轻落笔，笔尖顺势入纸。",
        "向右下由轻到重，边走边铺开笔毫，行笔稍慢。",
        "到捺脚处重按一顿，再向右平着出锋，边走边提成尖。",
    ),
    ZHE(
        "折", "勒努", Entry.CANG, Exit.HUI,
        "和横一样，笔尖先逆入，再向右下一顿。",
        "写到转角处先稍提笔，再向右下一顿，换个方向往下走（提、顿、转）。",
        "竖到底稍顿回锋；转角要方而不臃肿。",
    ),
    GOU(
        "钩", "趯", Entry.CANG, Exit.GOU,
        "笔尖先逆入，再一顿，把笔压住。",
        "主笔中锋行笔，到出钩处先停住，把笔锋聚拢蓄势。",
        "向钩的方向快速踢出，力在锋尖，钩短而锐。",
    ),
    ;

    /**
     * 唐代欧阳询《八诀》里对这一笔的比喻（据《历代书法论文选》所收），给出这一笔该有的「势」。
     */
    val jue: String
        get() = when (this) {
            DIAN -> "「丶」如高峰之坠石：点要有从高处砸下来的分量。"
            HENG -> "「一」若千里之阵云：横要平展舒长，起伏含蓄。"
            SHU, XUANZHEN -> "「丨」如万岁之枯藤：竖要坚韧挺拔，不能软。"
            PIE, DUANPIE -> "「丿」如利剑截断犀象之角牙：撇要果断锋利。"
            NA -> "「乀」一波常三过笔：捺要一波三折，轻、重、出锋三次变化。"
            ZHE -> "劲松倒折，落挂石崖：转折要像老松折断，硬朗有力。"
            GOU -> "如万钧之弩发：钩要蓄足了力再弹出去。"
            TI -> "提像策马扬鞭，借势一挑即走（「策」即马鞭）。"
        }

    /** 名家同一笔的写法对照：欧阳询（欧体）、颜真卿（颜体）、柳公权（柳体）。 */
    val mingjia: String
        get() = when (this) {
            DIAN -> "欧体点小而峻，像三角；颜体点圆厚饱满；柳体点方中带圆、清劲。"
            HENG -> "欧体横细劲，起笔方切、略向右上；颜体横细竖粗，起收藏锋圆厚；柳体横瘦硬，两头顿得重、中段提得细。"
            SHU, XUANZHEN -> "欧体竖挺直细劲；颜体竖粗壮，左右两竖常微微向内弯成相向之势；柳体竖瘦硬，骨力外露。"
            PIE, DUANPIE -> "欧体撇长而劲挺，出锋尖锐；颜体撇圆劲有弧度；柳体撇挺拔，起笔重、末端锐利。"
            NA -> "欧体捺脚含蓄，出锋短；颜体捺脚重按、粗壮厚实再出锋；柳体捺挺拔，捺脚棱角分明。"
            ZHE -> "欧体折处方折，先提后顿；颜体转处多圆转、外圆内方；柳体折角棱角分明。"
            GOU -> "欧体钩短而锐；颜体钩先顿成圆厚的钩头再出，短而饱满；柳体钩挺拔，出钩短促有力。"
            TI -> "欧体提短促劲挺；颜体提起笔重、出锋圆；柳体提瘦劲锋利。"
        }

    fun tip(stage: Stage): String = when (stage) {
        Stage.QI -> qi
        Stage.XING -> xing
        Stage.SHOU -> shou
    }

    /** 这一段的笔法名，例如「藏锋逆入」「中锋行笔」「顿笔回锋」。 */
    fun method(stage: Stage): String = when (stage) {
        Stage.QI -> entry.label
        Stage.XING -> when (this) {
            ZHE -> "提顿转折"
            GOU -> "驻锋蓄势"
            NA, DIAN -> "由轻到重"
            PIE, TI, DUANPIE -> "由重到轻"
            else -> "中锋行笔"
        }
        Stage.SHOU -> exit.label
    }
}

/** 示范轨迹上的一个点：位置、按下深浅（0 只碰纸，1 按到笔根）、时间（毫秒）、所处阶段。 */
data class YSample(val x: Float, val y: Float, val press: Float, val t: Float, val stage: Stage)

/** 用户写的一点：位置（字格坐标）、时间（毫秒）、实际按下深浅（来自笔触模型）。 */
data class UserPt(val x: Float, val y: Float, val t: Long, val depth: Float)

/** 写完一笔后的一条指点。 */
data class Note(val stage: Stage, val ok: Boolean, val text: String)

object Yunbi {

    private const val N = 48

    /** 示范的基础速度（字格单位/毫秒）：一条 600 单位的横大约写 1.1 秒。 */
    const val V0 = 0.55f

    // ---------------------------------------------------------------- 判断笔画种类

    /** 按中线走向判断楷书笔画；all 和 index 用来区分悬针竖（最后一笔、往下伸到最底）。 */
    fun classify(m: List<Pt>, all: List<List<Pt>> = listOf(m), index: Int = 0): Bihua {
        if (m.size < 2) return Bihua.DIAN
        val len = length(m)
        val dx = m.last().x - m.first().x
        val dy = m.last().y - m.first().y
        val r = resample(m, N)
        val (turn, at) = maxTurn(r)
        val ax = abs(dx)
        val ay = abs(dy)
        if (len < 150f) return when {
            ax > ay * 2.2f -> if (dx > 0 && dy < -ax * 0.25f) Bihua.TI else Bihua.HENG
            ay > ax * 2.2f -> Bihua.SHU
            dx > 0 && dy < -ax * 0.3f -> Bihua.TI
            else -> Bihua.DIAN
        }
        if (turn > 1.1f) return if (at > 0.72f) Bihua.GOU else Bihua.ZHE
        // 圆转的折（如「日」「口」的横折）：前后两段的走向相差很大
        val (chord, chordAt) = chordTurn(r)
        if (chord > 1.5f && chordAt in 0.2f..0.8f) return Bihua.ZHE
        if (dx > 0 && dy > 0 && len < 280f) return Bihua.DIAN
        return when {
            ax > ay * 2.2f -> if (dx > 0 && dy < -ax * 0.25f) Bihua.TI else Bihua.HENG
            ay > ax * 2.2f -> {
                val lowest = all.withIndex().filter { it.index != index }.maxOfOrNull { s -> s.value.maxOf { it.y } } ?: 0f
                val last = index == all.lastIndex && all.size > 1
                if (last && m.last().y >= lowest - 8f && m.last().y > 760f) Bihua.XUANZHEN else Bihua.SHU
            }
            dx < 0 && dy > 0 -> if (len < 300f) Bihua.DUANPIE else Bihua.PIE
            dx > 0 && dy > 0 -> Bihua.NA
            dx > 0 && dy < 0 -> Bihua.TI
            else -> Bihua.PIE
        }
    }

    // ---------------------------------------------------------------- 理想的提按与快慢

    /** 某种笔画走到 u（0..1）时该按多深。widths 是字形沿中线的粗细（已归一到 0..1），没有就用典型写法。 */
    fun press(kind: Bihua, u: Float, widths: FloatArray? = null, corner: Float? = null): Float {
        val s = sin(PI.toFloat() * u)
        val def = when (kind) {
            Bihua.HENG -> 0.86f - 0.3f * s
            Bihua.SHU -> 0.86f - 0.22f * s
            Bihua.XUANZHEN -> if (u < 0.62f) 0.86f - 0.2f * (u / 0.62f) else 0.66f * (1f - (u - 0.62f) / 0.38f).pow(1.2f) + 0.04f
            Bihua.PIE -> 0.86f * (1f - u).pow(0.9f) + 0.05f
            Bihua.DUANPIE -> 0.8f * (1f - u) + 0.06f
            Bihua.TI -> 0.94f * (1f - u).pow(1.1f) + 0.04f
            Bihua.NA -> if (u < 0.82f) 0.22f + 0.78f * (u / 0.82f).pow(1.3f) else 1f - (u - 0.82f) / 0.18f * 0.86f
            Bihua.DIAN -> 0.3f + 0.66f * min(1f, u / 0.72f)
            Bihua.ZHE -> 0.82f - 0.24f * s
            Bihua.GOU -> {
                val c = corner ?: 0.82f
                if (u < c) 0.84f - 0.2f * sin(PI.toFloat() * u / c) else 0.9f * (1f - (u - c) / (1f - c)).pow(1.1f) + 0.04f
            }
        }
        val w = widths?.let { sampleAt(it, u) }
        // 有字形粗细时以字形为主（示范的墨要落在范字里），典型写法只调两头的轻重
        val p = if (w == null) def else def * 0.35f + w * 0.65f
        return p.coerceIn(0.03f, 1f)
    }

    /** 某种笔画走到 u 时的相对快慢（1 = 匀速）。 */
    fun speed(kind: Bihua, u: Float, corner: Float? = null): Float = when (kind) {
        Bihua.HENG, Bihua.SHU, Bihua.ZHE -> 0.72f + 0.38f * sin(PI.toFloat() * u)
        Bihua.XUANZHEN -> if (u < 0.6f) 0.9f else 0.9f + (u - 0.6f) * 2f
        Bihua.PIE -> 0.7f + 1.1f * u
        Bihua.DUANPIE -> 1.4f
        Bihua.TI -> 1.2f + 0.9f * u
        Bihua.NA -> 0.95f - 0.4f * u
        Bihua.DIAN -> 0.5f
        Bihua.GOU -> if (u < (corner ?: 0.82f)) 0.85f else 2.1f
    }

    // ---------------------------------------------------------------- 示范轨迹

    /**
     * 一笔的完整运笔示范：先起笔（藏锋逆入或露锋顺入），再沿中线行笔（按理想的提按与快慢），
     * 最后收笔（回锋、出锋、顿后平出……）。返回按时间排列的点。
     */
    fun plan(median: List<Pt>, kind: Bihua, widths: FloatArray? = null): List<YSample> {
        val out = ArrayList<YSample>(N + 16)
        if (median.isEmpty()) return out
        val r = if (median.size < 2 || length(median) < 2f) List(N) { median.first() } else resample(median, N)
        var t = 0f
        fun put(x: Float, y: Float, p: Float, dt: Float, st: Stage) {
            t += max(0f, dt)
            out += YSample(x, y, p.coerceIn(0f, 1f), t, st)
        }
        val n = r.size
        val d0 = dir(r[0], r[min(4, n - 1)])
        val d1 = dir(r[max(0, n - 5)], r[n - 1])
        val corner = if (kind == Bihua.ZHE || kind == Bihua.GOU) maxTurn(r).let { (a, u) -> if (a > 0.7f) u else null } else null
        val cornerIdx = corner?.let { Math.round(it * (n - 1)) }
        val p0 = press(kind, 0f, widths, corner)
        val r0 = r[0]

        // 起笔
        when (kind.entry) {
            Entry.CANG -> {
                put(r0.x + d0.x * 26f, r0.y + d0.y * 26f, 0.04f, 0f, Stage.QI)
                // 逆锋：笔尖先往反方向走一小段
                put(r0.x - d0.x * 18f, r0.y - d0.y * 18f, 0.16f, 170f, Stage.QI)
                // 折回来往右下一顿（藏锋），在起点按住
                put(r0.x + 4f, r0.y + 6f, p0 * 0.75f, 130f, Stage.QI)
                put(r0.x, r0.y, p0, 150f, Stage.QI)
            }
            Entry.LU -> {
                put(r0.x - d0.x * 30f, r0.y - d0.y * 30f, 0.02f, 0f, Stage.QI)
                put(r0.x, r0.y, p0, 150f, Stage.QI)
            }
        }

        // 行笔
        val footIdx = if (kind == Bihua.NA) Math.round(0.82f * (n - 1)) else -1
        for (i in 1 until n) {
            val u = i / (n - 1f)
            val st = when {
                u < 0.12f -> Stage.QI
                u > 0.86f -> Stage.SHOU
                else -> Stage.XING
            }
            val seg = hypot(r[i].x - r[i - 1].x, r[i].y - r[i - 1].y)
            val v = V0 * speed(kind, u, corner)
            var p = press(kind, u, widths, corner)
            if (cornerIdx != null && i in (cornerIdx - 2) until cornerIdx) p *= 0.72f // 转角前先提
            put(r[i].x, r[i].y, p, seg / v, st)
            if (cornerIdx != null && i == cornerIdx) {
                // 转角处顿一下（钩：驻锋蓄势）
                put(r[i].x + 3f, r[i].y + 4f, max(p, 0.9f), if (kind == Bihua.GOU) 200f else 150f, Stage.XING)
            }
            if (i == footIdx) put(r[i].x + 2f, r[i].y + 3f, 1f, 180f, Stage.SHOU)
        }

        // 收笔
        val e = r[n - 1]
        when (kind.exit) {
            Exit.HUI -> {
                // 向右下一顿，再往回收
                put(e.x + 6f, e.y + 8f, 0.92f, 120f, Stage.SHOU)
                put(e.x + 6f, e.y + 8f, 0.95f, 140f, Stage.SHOU)
                put(e.x - d1.x * 22f, e.y - d1.y * 22f, 0.28f, 170f, Stage.SHOU)
                put(e.x - d1.x * 26f, e.y - d1.y * 26f, 0f, 60f, Stage.SHOU)
            }
            Exit.CHU, Exit.GOU -> put(e.x + d1.x * 18f, e.y + d1.y * 18f, 0f, 18f / (V0 * 2f), Stage.SHOU)
            Exit.DUN_CHU -> {
                // 捺脚之后向右平出
                val fx = if (abs(d1.x) < 0.2f) 1f else d1.x
                val fy = d1.y * 0.3f
                val l = hypot(fx, fy)
                put(e.x + fx / l * 36f, e.y + fy / l * 36f, 0f, 36f / (V0 * 1.4f), Stage.SHOU)
            }
            Exit.ZHU -> {
                put(e.x, e.y, 0.95f, 130f, Stage.SHOU)
                put(e.x - d1.x * 16f, e.y - d1.y * 16f, 0f, 120f, Stage.SHOU)
            }
        }
        return out
    }

    /** 当前点走到这一笔的百分之几（投影到中线上）。 */
    fun progress(median: List<Pt>, x: Float, y: Float): Float {
        if (median.size < 2) return 0f
        val total = length(median)
        if (total <= 0f) return 0f
        var acc = 0f
        var best = Float.MAX_VALUE
        var bestAt = 0f
        for (k in 1 until median.size) {
            val a = median[k - 1]
            val b = median[k]
            val sx = b.x - a.x
            val sy = b.y - a.y
            val l2 = sx * sx + sy * sy
            val f = if (l2 <= 0f) 0f else (((x - a.x) * sx + (y - a.y) * sy) / l2).coerceIn(0f, 1f)
            val px = a.x + sx * f
            val py = a.y + sy * f
            val d = hypot(x - px, y - py)
            val segLen = kotlin.math.sqrt(l2)
            if (d < best) { best = d; bestAt = acc + segLen * f }
            acc += segLen
        }
        return (bestAt / total).coerceIn(0f, 1f)
    }

    fun stageAt(u: Float): Stage = when {
        u < 0.15f -> Stage.QI
        u > 0.85f -> Stage.SHOU
        else -> Stage.XING
    }

    // ---------------------------------------------------------------- 写完一笔的指点

    /**
     * 看用户这一笔的起笔、行笔、收笔：按下深浅用笔触模型里实际的值（手写笔来自压力，手指来自快慢与停留），
     * 所以说的就是纸上墨迹的样子。阈值放得比较宽，只指出明显的问题。
     */
    fun analyze(user: List<UserPt>, kind: Bihua): List<Note> {
        if (user.size < 3) return emptyList()
        // 按用户自己的笔迹长度分段，比投影到中线更稳
        val acc = FloatArray(user.size)
        for (k in 1 until user.size) acc[k] = acc[k - 1] + hypot(user[k].x - user[k - 1].x, user[k].y - user[k - 1].y)
        val len = acc.last()
        if (len < 20f) return emptyList()
        val s = FloatArray(user.size) { acc[it] / len }
        val t0 = user.first().t
        val tEnd = user.last().t
        val maxD = max(0.05f, user.maxOf { it.depth })

        fun window(a: Float, b: Float) = user.indices.filter { s[it] in a..b }
        fun avgD(idx: List<Int>) = if (idx.isEmpty()) 0f else idx.map { user[it].depth }.average().toFloat()
        fun peakD(idx: List<Int>) = idx.maxOfOrNull { user[it].depth } ?: 0f
        fun speedOver(a: Float, b: Float): Float {
            val i0 = user.indices.firstOrNull { s[it] >= a } ?: return 0f
            val i1 = user.indices.lastOrNull { s[it] <= b } ?: return 0f
            val dt = (user[i1].t - user[i0].t).toFloat()
            return if (dt <= 0f) 0f else (acc[i1] - acc[i0]) / dt
        }

        val startDwell = (user.indices.firstOrNull { acc[it] > len * 0.04f }?.let { user[it].t } ?: tEnd) - t0
        val endFrom = user.indices.firstOrNull { s[it] >= 0.96f } ?: user.lastIndex
        val endDwell = tEnd - user[endFrom].t
        val startPeak = peakD(window(0f, 0.15f))
        val startAvg = avgD(window(0f, 0.08f))
        val midAvg = avgD(window(0.3f, 0.7f)).takeIf { it > 0f } ?: avgD(window(0.2f, 0.8f))
        val footPeak = peakD(window(0.62f, 0.94f))
        val endPeak = peakD(window(0.85f, 1f))
        val endAvg = avgD(window(0.93f, 1f)).takeIf { it > 0f } ?: user.last().depth
        val moveTime = (tEnd - t0 - startDwell - endDwell).coerceAtLeast(1L)
        val avgSpeed = len / moveTime
        val early = speedOver(0.15f, 0.45f)
        val late = speedOver(0.55f, 0.88f)

        val notes = ArrayList<Note>(3)

        // 起笔
        notes += if (kind.entry == Entry.CANG) {
            if (startPeak >= midAvg * 1.1f || startDwell >= 90L) Note(Stage.QI, true, "起笔按住了，有${kind.entry.label}的意思")
            else Note(Stage.QI, false, "起笔太轻太快：落笔后先往下按一按、停一下再走")
        } else {
            if (startAvg <= maxD * 0.75f) Note(Stage.QI, true, "起笔轻，笔尖先着纸，好")
            else Note(Stage.QI, false, "起笔轻一点，先让笔尖碰纸，再慢慢按下去")
        }

        // 行笔
        notes += when {
            avgSpeed > 2.6f -> Note(Stage.XING, false, "行笔太快了，毛笔要稳稳地推着走")
            avgSpeed < 0.08f -> Note(Stage.XING, false, "走得太慢，墨会洇成一团，匀速往前走")
            kind == Bihua.PIE || kind == Bihua.TI ->
                if (late >= early * 1.05f || endAvg <= maxD * 0.5f) Note(Stage.XING, true, "由重到轻、越走越快，顺势送出去了")
                else Note(Stage.XING, false, "${kind.label}要越走越快、越走越轻，顺势送出去")
            kind == Bihua.NA ->
                if (footPeak >= max(startAvg, 0.05f) * 1.2f) Note(Stage.XING, true, "由轻到重，笔毫铺开了")
                else Note(Stage.XING, false, "捺要越写越重，边走边把笔按下去")
            kind == Bihua.DIAN || kind == Bihua.DUANPIE -> Note(Stage.XING, true, "行笔干脆")
            else ->
                if (midAvg <= max(startPeak, endPeak) * 0.95f) Note(Stage.XING, true, "两头重、中间稍提，提按有了")
                else Note(Stage.XING, false, "中段稍微提一点、走匀一点，两头再按下去，笔画才有粗细变化")
        }

        // 收笔
        notes += when (kind.exit) {
            Exit.HUI ->
                if (endDwell >= 90L || endPeak >= midAvg * 1.1f) Note(Stage.SHOU, true, "收笔有顿，回锋收住了")
                else Note(Stage.SHOU, false, "收笔要停一停、按一下再收回，不要一甩就走")
            Exit.CHU, Exit.GOU ->
                if (endAvg <= maxD * 0.6f) Note(Stage.SHOU, true, "出锋成尖，好")
                else Note(Stage.SHOU, false, "收笔要边走边提，把笔锋送出去成尖，不要停在原地按")
            Exit.DUN_CHU -> when {
                footPeak < maxD * 0.8f -> Note(Stage.SHOU, false, "到捺脚处要重按一顿")
                endAvg > footPeak * 0.75f -> Note(Stage.SHOU, false, "顿完要向右平着提笔，出一个尖")
                else -> Note(Stage.SHOU, true, "捺脚顿得住，出锋平稳")
            }
            Exit.ZHU ->
                if (endDwell >= 60L || endPeak >= maxD * 0.85f) Note(Stage.SHOU, true, "点收得饱满")
                else Note(Stage.SHOU, false, "点到最后稍停一下再收")
        }
        return notes
    }

    // ---------------------------------------------------------------- 工具

    fun length(p: List<Pt>): Float {
        var l = 0f
        for (k in 1 until p.size) l += hypot(p[k].x - p[k - 1].x, p[k].y - p[k - 1].y)
        return l
    }

    fun resample(p: List<Pt>, n: Int): List<Pt> {
        val total = length(p)
        if (p.isEmpty()) return emptyList()
        if (total <= 0f) return List(n) { p.first() }
        val out = ArrayList<Pt>(n)
        out += p.first()
        val step = total / (n - 1)
        var target = step
        var acc = 0f
        for (k in 1 until p.size) {
            val a = p[k - 1]
            val b = p[k]
            val seg = hypot(b.x - a.x, b.y - a.y)
            while (seg > 0f && acc + seg >= target && out.size < n - 1) {
                val f = (target - acc) / seg
                out += Pt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
                target += step
            }
            acc += seg
        }
        while (out.size < n) out += p.last()
        return out
    }

    private fun dir(a: Pt, b: Pt): Pt {
        val l = hypot(b.x - a.x, b.y - a.y)
        return if (l < 1e-3f) Pt(1f, 0f) else Pt((b.x - a.x) / l, (b.y - a.y) / l)
    }

    /** 重采样后的中线上转得最急的地方：返回（转角弧度，位置 0..1）。 */
    private fun maxTurn(r: List<Pt>): Pair<Float, Float> {
        var best = 0f
        var at = 0f
        val w = 3
        for (k in w until r.size - w) {
            val a = dir(r[k - w], r[k])
            val b = dir(r[k], r[k + w])
            val c = (a.x * b.x + a.y * b.y).coerceIn(-1f, 1f)
            val turn = acos(c)
            if (turn > best) { best = turn; at = k / (r.size - 1f) }
        }
        return best to at
    }

    /** 从起点到 k 与从 k 到终点两段走向的最大夹角（两段都至少占全长的 15%）。 */
    private fun chordTurn(r: List<Pt>): Pair<Float, Float> {
        var best = 0f
        var at = 0f
        val n = r.size
        if (n < 4) return 0f to 0f
        for (k in (n * 0.15f).toInt()..(n * 0.85f).toInt()) {
            val a = dir(r[0], r[k])
            val b = dir(r[k], r[n - 1])
            val turn = acos((a.x * b.x + a.y * b.y).coerceIn(-1f, 1f))
            if (turn > best) { best = turn; at = k / (n - 1f) }
        }
        return best to at
    }

    private fun sampleAt(w: FloatArray, u: Float): Float {
        if (w.isEmpty()) return 0f
        if (w.size == 1) return w[0]
        val f = u.coerceIn(0f, 1f) * (w.size - 1)
        val i = f.toInt().coerceAtMost(w.size - 2)
        val r = f - i
        return w[i] * (1 - r) + w[i + 1] * r
    }
}
