package com.moyun.duilian.core

import kotlin.random.Random

/** 生成请求。 */
data class GenerateRequest(
    val category: Category = Category.SPRING,
    /** 希望出现在联中的字词，可空。 */
    val keywords: String = "",
    /** 藏头：两个字，分别作为上联、下联的首字，可空。 */
    val acrostic: String = "",
    val count: Int = 6,
    val seed: Long = System.nanoTime(),
)

/**
 * 离线生成：用按「平平仄仄平平仄 / 仄仄平平仄仄平」排好的对仗词组拼出七言联，
 * 再用格律检查过滤掉不合格的组合，并与预设名联一起按关键字、藏头排序。
 * 不需要联网，结果有限但都合格律；想要更丰富的结果可以在设置里接入大模型。
 */
object OfflineGenerator {

    /** 一组对仗词：up 用于上联，down 用于下联。 */
    private data class Pair(val up: String, val down: String)

    private class Bank(val a: List<Pair>, val b: List<Pair>, val c: List<Pair>)

    private fun p(vararg s: String) = s.toList().chunked(2).map { Pair(it[0], it[1]) }

    // A 组：上联第 2 字平，下联第 2 字仄
    // B 组：上联第 4 字仄，下联第 4 字平
    // C 组：上联「x平仄」，下联「x仄平」
    private val banks: Map<Category, Bank> = mapOf(
        Category.SPRING to Bank(
            a = p("春风", "瑞雪", "红梅", "绿柳", "千门", "万户", "新年", "旧岁", "江山", "岁月", "春光", "喜气", "祥云", "紫气", "金龙", "玉凤"),
            b = p("送暖", "迎春", "报喜", "添祥", "献瑞", "呈祥", "映日", "飘香", "吐艳", "生辉", "入户", "盈门"),
            c = p("千家乐", "万户兴", "人增寿", "福满门", "山河秀", "日月新", "千山秀", "万象新", "家家喜", "处处春", "年年好", "步步高", "春常在", "福永临"),
        ),
        Category.WEDDING to Bank(
            a = p("鸳鸯", "琴瑟", "良缘", "佳偶", "花开", "月满", "红妆", "彩凤"),
            b = p("并蒂", "齐眉", "结彩", "同心", "比翼", "和鸣"),
            c = p("千年好", "百岁欢", "情长久", "月永圆", "春常驻", "爱永存"),
        ),
        Category.LONGEVITY to Bank(
            a = p("松龄", "鹤寿", "青松", "翠柏", "南山", "北斗", "蟠桃", "寿酒", "椿庭", "萱草", "金萱", "玉树"),
            b = p("不老", "长春", "添寿", "增辉", "献瑞", "呈祥", "益寿", "延年", "映日", "凌云"),
            c = p("千秋寿", "百岁春", "人增寿", "福满门", "年年好", "步步高", "春常在", "福永临"),
        ),
        Category.BUSINESS to Bank(
            a = p("财源", "生意", "宏图", "大业", "金银", "宝地"),
            b = p("广进", "兴隆", "茂盛", "亨通", "报喜", "呈祥"),
            c = p("千家旺", "万客来", "年年旺", "日日兴", "通四海", "达三江"),
        ),
        Category.STUDY to Bank(
            a = p("书山", "学海", "青灯", "黄卷", "诗书", "翰墨"),
            b = p("有路", "无涯", "养性", "怡情", "载道", "传家"),
            c = p("勤为径", "苦作舟", "心常乐", "志自高", "人增智", "德益馨"),
        ),
        Category.INSPIRE to Bank(
            a = p("鹏程", "骏业", "青云", "大道", "长风", "巨浪", "宏图", "远志", "雄心", "壮志", "书山", "学海"),
            b = p("万里", "千秋", "直上", "长驱", "破浪", "凌云", "奋翼", "扬帆", "有路", "无涯"),
            c = p("凌云志", "逐梦心", "冲天起", "踏浪行", "千秋业", "万古功", "争朝夕", "惜寸阴", "前程远", "后劲足"),
        ),
        Category.GRADUATION to Bank(
            a = p("鹏程", "骥足", "蟾宫", "雁塔", "青云", "金榜", "书香", "桃李", "寒窗", "学府"),
            b = p("万里", "千山", "折桂", "题名", "得意", "生辉", "报喜", "传捷", "苦读", "高登"),
            c = p("前程远", "后福多", "鹏程展", "骏业兴", "登高第", "展鸿才", "千家贺", "满门荣", "人皆喜", "梦已圆"),
        ),
        Category.BIRTH to Bank(
            a = p("麟儿", "玉树", "弄璋", "添丁", "新苗", "喜气", "祥光", "春风"),
            b = p("降世", "临门", "报喜", "呈祥", "吐秀", "生辉", "入户", "盈庭"),
            c = p("家声振", "福气多", "千家喜", "百福临", "门庭旺", "岁月新", "人增寿", "福满门"),
        ),
        Category.HOME to Bank(
            a = p("新居", "吉第", "乔迁", "喜庆", "华堂", "锦户", "新宅", "华第"),
            b = p("报喜", "添祥", "映日", "生辉", "入户", "盈门"),
            c = p("人丁旺", "百业兴", "千家乐", "万户兴", "家家喜", "处处春"),
        ),
    )

    /** 有自己词库的主题；其余主题（名联、生肖）借用春联词库。 */
    val themes: List<Category> get() = banks.keys.toList()

    /** 所有拼合后格律无误的七言联（按主题）。 */
    fun combinations(category: Category, standard: ToneStandard = ToneStandard.MODERN): List<Couplet> {
        val bank = banks[category] ?: banks.getValue(Category.SPRING)
        val out = ArrayList<Couplet>()
        for (a in bank.a) for (b in bank.b) for (c in bank.c) {
            val up = a.up + b.up + c.up
            val down = a.down + b.down + c.down
            if (!wellFormed(up, down, standard)) continue
            out += Couplet(up, down, "", category, "离线生成")
        }
        return out
    }

    private fun wellFormed(up: String, down: String, standard: ToneStandard): Boolean {
        if (up.toSet().size != up.length || down.toSet().size != down.length) return false
        if (up.toSet().intersect(down.toSet()).isNotEmpty()) return false
        val r = PingzeChecker.check(up, down, standard)
        return r.errorCount == 0 && r.warnCount == 0
    }

    fun generate(req: GenerateRequest): List<Couplet> {
        val rnd = Random(req.seed)
        val pool = (PresetCouplets.byCategory(req.category) + combinations(req.category)).shuffled(rnd)
        val heads = PingzeChecker.clean(req.acrostic)
        val keys = PingzeChecker.clean(req.keywords).toSet()

        val filtered = if (heads.length >= 2) {
            pool.filter { it.upper.firstOrNull() == heads[0] && it.lower.firstOrNull() == heads[1] }
        } else pool

        val ranked = filtered.distinctBy { it.id }.sortedByDescending { cp ->
            if (keys.isEmpty()) 0 else (cp.upper + cp.lower + cp.horizontal).count { it in keys }
        }
        val hs = PresetCouplets.horizontals[req.category] ?: PresetCouplets.horizontals.getValue(Category.SPRING)
        return ranked.take(req.count).map { cp ->
            if (cp.horizontal.isBlank()) cp.copy(horizontal = hs[rnd.nextInt(hs.size)]) else cp
        }
    }
}
