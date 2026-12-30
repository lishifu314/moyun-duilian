package com.moyun.duilian.core

import net.sourceforge.pinyin4j.PinyinHelper

/** 平仄类别。EITHER 表示多音字读音分属平仄两类，可平可仄。 */
enum class Tone { PING, ZE, EITHER, UNKNOWN }

/** 声律标准：新韵按普通话四声，古韵（平水韵思路）把入声字归仄。 */
enum class ToneStandard(val label: String) { MODERN("新韵"), CLASSICAL("古韵") }

object ToneDictionary {

    /**
     * 普通话读作一声、二声但古代属入声的常用字。古韵模式下这些字一律按仄声处理。
     * 只收常用字，并非完整入声表。
     */
    private val RU_SHENG: Set<Char> = (
        "一七八出发托拍说割喝摘拙屈曲缺削约切失湿只织汁吃黑屋哭秃突激积击揖惜昔夕息析悉膝熄锡吸鸭压押劈漆戚剥泼摸脱桌捉拆塔插杀刷搭掐刮憋鳖贴帖歇噎接揭叔督粥" +
            "十石拾实食蚀识直值植殖侄执职白宅择泽则责贼德得革格隔阁国合盒核活学觉足族卒独读毒牍熟俗孰赎局菊橘级极及吉急即集籍疾辑嫉习席袭媳达答拔罚乏伐阀杂札别蝶叠碟杰节结洁竭截劫协胁舌折哲佛服伏福幅蝠薄博伯驳膊勃笛敌嫡狄涤迪竹烛逐轴卓浊酌灼昨"
        ).toSet()

    private val cache = HashMap<Char, Tone>()

    fun isHan(c: Char): Boolean = c.code in 0x4E00..0x9FFF || c.code in 0x3400..0x4DBF

    fun tone(c: Char, standard: ToneStandard = ToneStandard.MODERN): Tone {
        if (!isHan(c)) return Tone.UNKNOWN
        if (standard == ToneStandard.CLASSICAL && c in RU_SHENG) return Tone.ZE
        return synchronized(cache) { cache.getOrPut(c) { lookup(c) } }
    }

    private fun lookup(c: Char): Tone {
        val readings = try {
            PinyinHelper.toHanyuPinyinStringArray(c)
        } catch (e: Exception) {
            null
        } ?: return Tone.UNKNOWN
        var ping = false
        var ze = false
        for (r in readings.toSet()) {
            when (r.lastOrNull()) {
                '1', '2' -> ping = true
                '3', '4' -> ze = true
                // 轻声（5）不参与判断
            }
        }
        return when {
            ping && ze -> Tone.EITHER
            ping -> Tone.PING
            ze -> Tone.ZE
            else -> Tone.UNKNOWN
        }
    }

    /** 拼音，取第一个读音，带声调数字，例如 "chun1"。 */
    fun pinyin(c: Char): String? = try {
        PinyinHelper.toHanyuPinyinStringArray(c)?.firstOrNull()
    } catch (e: Exception) {
        null
    }
}
