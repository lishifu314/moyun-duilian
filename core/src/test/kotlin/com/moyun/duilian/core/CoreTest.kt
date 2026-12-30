package com.moyun.duilian.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {

    @Test
    fun tones() {
        assertEquals(Tone.PING, ToneDictionary.tone('春'))
        assertEquals(Tone.ZE, ToneDictionary.tone('寿'))
        assertEquals(Tone.PING, ToneDictionary.tone('国'))
        assertEquals(Tone.ZE, ToneDictionary.tone('国', ToneStandard.CLASSICAL))
    }

    @Test
    fun presetsArePaired() {
        for (cp in PresetCouplets.all) {
            val r = PingzeChecker.check(cp.upper, cp.lower)
            val errs = r.items.filter { it.level == CheckItem.Level.ERROR }
            assertTrue("${cp.upper} / ${cp.lower}: $errs", errs.isEmpty())
            println("${r.score}\t${cp.upper} / ${cp.lower}\t" + r.items.filter { it.level != CheckItem.Level.OK }.joinToString { it.message })
        }
    }

    @Test
    fun swappedIsDetected() {
        val r = PingzeChecker.check("春满乾坤福满门", "天增岁月人增寿")
        assertTrue(r.suggestSwap)
    }

    @Test
    fun combinationsExistForEveryTheme() {
        for (cat in listOf(Category.SPRING, Category.WEDDING, Category.LONGEVITY, Category.BUSINESS, Category.STUDY, Category.HOME)) {
            val list = OfflineGenerator.combinations(cat)
            println("$cat: ${list.size} 副，例：${list.take(3).joinToString { it.upper + "/" + it.lower }}")
            assertTrue("$cat 没有可用组合", list.size >= 10)
        }
    }

    @Test
    fun acrosticAndKeywords() {
        val r = OfflineGenerator.generate(GenerateRequest(Category.SPRING, acrostic = "春瑞"))
        println(r)
        assertTrue(r.isNotEmpty())
        assertTrue(r.all { it.upper.startsWith("春") && it.lower.startsWith("瑞") })
        val k = OfflineGenerator.generate(GenerateRequest(Category.SPRING, keywords = "梅", count = 3))
        assertTrue(k.first().let { (it.upper + it.lower).contains('梅') })
    }
}
