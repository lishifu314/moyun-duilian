package com.moyun.duilian.core

/** 单条检查结果。 */
data class CheckItem(val level: Level, val message: String) {
    enum class Level { OK, WARN, ERROR }
}

/** 整副对联的检查报告。 */
data class CheckReport(
    val items: List<CheckItem>,
    val upperTones: List<Tone>,
    val lowerTones: List<Tone>,
    /** 若上下联放反了（上联平收、下联仄收），给出调换建议。 */
    val suggestSwap: Boolean,
) {
    val errorCount: Int get() = items.count { it.level == CheckItem.Level.ERROR }
    val warnCount: Int get() = items.count { it.level == CheckItem.Level.WARN }
    val score: Int get() = (100 - errorCount * 25 - warnCount * 8).coerceIn(0, 100)
}

/**
 * 对联格律检查：字数相等、仄起平收、节奏点平仄相对、同位重字。
 * 只做规则层面的提示，供创作参考，不代替人工推敲。
 */
object PingzeChecker {

    private val PUNCT = Regex("[\\s，。、；：！？,.;:!?·\"“”‘’（）()《》]")

    fun clean(s: String): String = s.replace(PUNCT, "")

    fun tones(s: String, standard: ToneStandard): List<Tone> =
        clean(s).map { ToneDictionary.tone(it, standard) }

    fun check(upperRaw: String, lowerRaw: String, standard: ToneStandard = ToneStandard.MODERN): CheckReport {
        val up = clean(upperRaw)
        val down = clean(lowerRaw)
        val ut = up.map { ToneDictionary.tone(it, standard) }
        val dt = down.map { ToneDictionary.tone(it, standard) }
        val items = mutableListOf<CheckItem>()
        var swap = false

        if (up.isEmpty() || down.isEmpty()) {
            items += CheckItem(CheckItem.Level.ERROR, "上联和下联都需要填写")
            return CheckReport(items, ut, dt, false)
        }

        if (up.length != down.length) {
            items += CheckItem(CheckItem.Level.ERROR, "字数不等：上联 ${up.length} 字，下联 ${down.length} 字")
        } else {
            items += CheckItem(CheckItem.Level.OK, "字数相等，各 ${up.length} 字")
        }

        val ue = ut.last()
        val de = dt.last()
        when {
            ue.isZe() && de.isPing() ->
                items += CheckItem(CheckItem.Level.OK, "上仄下平：上联末字「${up.last()}」仄，下联末字「${down.last()}」平")
            ue.isPing() && de.isZe() && ue != Tone.EITHER && de != Tone.EITHER -> {
                items += CheckItem(CheckItem.Level.ERROR, "上下联可能放反了：上联应以仄声收尾，下联应以平声收尾")
                swap = true
            }
            else -> {
                if (!ue.isZe()) items += CheckItem(CheckItem.Level.WARN, "上联末字「${up.last()}」宜用仄声")
                if (!de.isPing()) items += CheckItem(CheckItem.Level.WARN, "下联末字「${down.last()}」宜用平声")
            }
        }

        if (up.length == down.length && up.length >= 4) {
            // 节奏点：每两字一顿，取第 2、4、6… 字（从 1 开始），末字已单独检查
            val bad = mutableListOf<Int>()
            var i = 1
            while (i < up.length - 1) {
                val a = ut[i]
                val b = dt[i]
                if (a != Tone.EITHER && b != Tone.EITHER && a != Tone.UNKNOWN && b != Tone.UNKNOWN && a == b) bad += i
                i += 2
            }
            if (bad.isEmpty()) {
                items += CheckItem(CheckItem.Level.OK, "节奏点平仄相对")
            } else {
                val pos = bad.joinToString("、") { "第${it + 1}字（${up[it]}/${down[it]}）" }
                items += CheckItem(CheckItem.Level.WARN, "节奏点平仄未相对：$pos")
            }
        }

        if (up.length == down.length) {
            val same = up.indices.filter { up[it] == down[it] && !isReduplicated(up, it) }
            if (same.isNotEmpty()) {
                val pos = same.joinToString("、") { "第${it + 1}字「${up[it]}」" }
                items += CheckItem(CheckItem.Level.WARN, "同一位置用了相同的字：$pos")
            }
        }

        val shared = up.toSet().intersect(down.toSet()).filter { c -> up.indexOf(c) != down.indexOf(c) }
        if (shared.isNotEmpty()) {
            items += CheckItem(CheckItem.Level.WARN, "上下联有重复字：${shared.joinToString("")}（有意为之可忽略）")
        }

        return CheckReport(items, ut, dt, swap)
    }

    private fun isReduplicated(s: String, i: Int): Boolean =
        (i > 0 && s[i - 1] == s[i]) || (i < s.length - 1 && s[i + 1] == s[i])
}

fun Tone.isPing() = this == Tone.PING || this == Tone.EITHER
fun Tone.isZe() = this == Tone.ZE || this == Tone.EITHER
fun Tone.symbol() = when (this) {
    Tone.PING -> "平"
    Tone.ZE -> "仄"
    Tone.EITHER -> "中"
    Tone.UNKNOWN -> "·"
}
