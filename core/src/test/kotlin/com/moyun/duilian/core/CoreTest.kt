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
    fun zodiacCoupletsArePaired() {
        assertEquals(Zodiac.GOAT, Zodiac.ofLunarYear(2027))
        assertEquals(Zodiac.HORSE, Zodiac.ofLunarYear(2026))
        assertEquals(Zodiac.RAT, Zodiac.ofLunarYear(2020))
        assertEquals(Zodiac.GOAT, Zodiac.forUpcomingSpring(2026, 12))
        assertEquals(Zodiac.HORSE, Zodiac.forUpcomingSpring(2026, 2))
        for (z in Zodiac.entries) {
            assertTrue("$z 没有春联", z.couplets.size >= 3)
            for (cp in z.couplets) {
                assertTrue("${cp.upper} 没写到生肖", (cp.upper + cp.lower + cp.horizontal).contains(z.animal) || z == Zodiac.GOAT || z == Zodiac.DOG)
                val errs = PingzeChecker.check(cp.upper, cp.lower).items.filter { it.level == CheckItem.Level.ERROR }
                assertTrue("${cp.upper} / ${cp.lower}: $errs", errs.isEmpty())
            }
        }
    }

    @Test
    fun swappedIsDetected() {
        val r = PingzeChecker.check("春满乾坤福满门", "天增岁月人增寿")
        assertTrue(r.suggestSwap)
    }

    @Test
    fun combinationsExistForEveryTheme() {
        assertTrue(OfflineGenerator.themes.containsAll(listOf(Category.INSPIRE, Category.GRADUATION, Category.BIRTH)))
        for (cat in OfflineGenerator.themes) {
            val list = OfflineGenerator.combinations(cat)
            println("$cat: ${list.size} 副，例：${list.take(3).joinToString { it.upper + "/" + it.lower }}")
            assertTrue("$cat 没有可用组合", list.size >= 5)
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

    @Test
    fun everyCategoryHasEnoughPresets() {
        println("预设名联共 ${PresetCouplets.all.size} 副")
        assertTrue("预设名联太少：${PresetCouplets.all.size}", PresetCouplets.all.size >= 110)
        for (cat in Category.entries) {
            val list = PresetCouplets.byCategory(cat)
            println("$cat（${cat.label}）：${list.size} 副")
            assertTrue("$cat 只有 ${list.size} 副", list.size >= 5)
            // 灵感页的网格用 id 当 key，重复会让列表崩溃
            assertEquals("$cat 有重复的联", list.size, list.map { it.id }.toSet().size)
        }
        assertEquals("全部名联有重复", PresetCouplets.all.size, PresetCouplets.all.map { it.id }.toSet().size)
    }

    @Test
    fun generateWorksForEveryCategory() {
        for (cat in Category.entries) {
            val r = OfflineGenerator.generate(GenerateRequest(cat, seed = 42))
            assertEquals("$cat 撰联结果数", 6, r.size)
            assertEquals("$cat 撰联结果重复", r.size, r.map { it.id }.toSet().size)
            assertTrue("$cat 缺横批", r.all { it.horizontal.isNotBlank() })
        }
    }

    /** 笔顺库（app 的 assets）要覆盖所有预设联里的字；读不到文件时直接失败，不能静默跳过。 */
    @Test
    fun strokeLibraryCoversPresets() {
        val f = java.io.File("../app/src/main/assets/strokes/strokes.dat")
        assertTrue("找不到笔顺库：${f.absolutePath}", f.exists())
        val have = HashSet<Char>()
        var bad = 0
        java.util.zip.GZIPInputStream(f.inputStream()).bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                if (line.isEmpty()) continue
                val parts = line.split('\t')
                if (parts.size < 3 || parts[1].split('|').size != parts[2].split(';').size) bad++
                have += line[0]
            }
        }
        println("笔顺库共 ${have.size} 字，格式不对的 $bad 行")
        assertTrue(have.size >= 3700)
        assertEquals(0, bad)
        val texts = Category.entries.flatMap { PresetCouplets.byCategory(it) }.flatMap { listOf(it.upper, it.lower, it.horizontal) } +
            PresetCouplets.horizontals.values.flatten() + listOf("福永一二三十王土干人八大天小心水江口日田中春安康吉祥如意")
        val chars = texts.joinToString("").filter { ToneDictionary.isHan(it) }.toSet()
        val missing = chars.filter { it !in have }
        println("预设与课程用字 ${chars.size} 个，笔顺库缺 ${missing.size} 个：${missing.joinToString("")}")
        val cover = 1.0 - missing.size.toDouble() / chars.size
        assertTrue("笔顺覆盖率只有 ${"%.1f".format(cover * 100)}%：缺 ${missing.joinToString("")}", cover >= 0.97)
        // 常用福字、春字等必须有
        for (c in "福春喜寿财安康吉祥龙门年") assertTrue("笔顺库缺「$c」", c in have)
        // 繁体字目前没有，说明在这里记下来，界面会提示用范字代替
        println("繁体示例：龍 ${if ('龍' in have) "有" else "无"}，財 ${if ('財' in have) "有" else "无"}，壽 ${if ('壽' in have) "有" else "无"}")
    }

    // ---------------------------------------------------------------- 运笔

    private fun medians(ch: Char): List<List<Pt>> {
        val f = java.io.File("../app/src/main/assets/strokes/strokes.dat")
        java.util.zip.GZIPInputStream(f.inputStream()).bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                if (line.isEmpty() || line[0] != ch) continue
                return line.split('\t')[2].split(';').map { seg ->
                    seg.trim().split(' ').map { xy -> val (x, y) = xy.split(','); Pt(x.toFloat(), 900f - y.toFloat()) }
                }
            }
        }
        error("笔顺库没有「$ch」")
    }

    /** 永字八法：永字的五笔分别认成点、钩、折（横撇）、短撇、捺。 */
    @Test
    fun yongStrokesAreClassified() {
        val m = medians('永')
        val kinds = m.indices.map { Yunbi.classify(m[it], m, it) }
        println("永：" + kinds.joinToString(" ") { it.label })
        assertEquals(Bihua.DIAN, kinds[0])
        assertEquals(Bihua.GOU, kinds[1])
        assertEquals(Bihua.ZHE, kinds[2])
        assertEquals(Bihua.DUANPIE, kinds[3])
        assertEquals(Bihua.NA, kinds[4])
        // 十：一横一竖；中：最后一竖是悬针
        val shi = medians('十')
        assertEquals(Bihua.HENG, Yunbi.classify(shi[0], shi, 0))
        val zhong = medians('中')
        println("中：" + zhong.indices.joinToString(" ") { Yunbi.classify(zhong[it], zhong, it).label })
        assertEquals(Bihua.XUANZHEN, Yunbi.classify(zhong.last(), zhong, zhong.lastIndex))
        // 圆转的横折、礻的点、日里的短横
        assertEquals(Bihua.DIAN, Yunbi.classify(medians('福')[0]))
        assertEquals(Bihua.ZHE, Yunbi.classify(medians('福')[1]))
        assertEquals(Bihua.ZHE, Yunbi.classify(medians('春')[6]))
        assertEquals(Bihua.HENG, Yunbi.classify(medians('春')[7]))
        assertEquals(Bihua.ZHE, Yunbi.classify(medians('日')[1]))
        assertEquals(Bihua.ZHE, Yunbi.classify(medians('口')[1]))
        assertEquals(Bihua.PIE, Yunbi.classify(medians('春')[3]))
        assertEquals(Bihua.NA, Yunbi.classify(medians('人')[1]))
        assertEquals(Bihua.GOU, Yunbi.classify(medians('心')[1]))
    }

    /** 示范轨迹按示范的样子写，指点应当全部通过；平平地一拉到底，应当被指出起笔、提按或收笔的问题。 */
    @Test
    fun yunbiPlanPassesItsOwnCheckAndFlatStrokeDoesNot() {
        val chars = "永福春十人小江口"
        for (ch in chars) {
            val m = medians(ch)
            for (i in m.indices) {
                val kind = Yunbi.classify(m[i], m, i)
                val plan = Yunbi.plan(m[i], kind)
                assertTrue("$ch 第${i + 1}笔示范太短", plan.size > 20)
                assertTrue("$ch 第${i + 1}笔时间要递增", plan.zipWithNext().all { (a, b) -> b.t >= a.t })
                assertTrue("$ch 第${i + 1}笔要分三段", plan.map { it.stage }.toSet().size == 3)
                val user = plan.map { UserPt(it.x, it.y, it.t.toLong(), it.press) }
                val notes = Yunbi.analyze(user, kind)
                assertEquals(3, notes.size)
                val bad = notes.filter { !it.ok }
                assertTrue("$ch 第${i + 1}笔（${kind.label}）按示范写却被指出：${bad.joinToString { it.text }}", bad.isEmpty())
            }
        }
        // 一条匀速、不按不提的横
        val flat = (0..40).map { k -> UserPt(200f + k * 15f, 500f, k * 12L, 0.6f) }
        val n = Yunbi.analyze(flat, Bihua.HENG)
        println("平拉的横：" + n.joinToString(" / ") { (if (it.ok) "✓" else "✗") + it.text })
        assertTrue(!n[0].ok && !n[2].ok)
        // 停在原地的撇：收笔没出锋
        val stuck = (0..40).map { k -> UserPt(600f - k * 10f, 300f + k * 10f, k * 15L, 0.3f + k * 0.015f) }
        assertTrue(!Yunbi.analyze(stuck, Bihua.PIE)[2].ok)
    }

    @Test
    fun progressFollowsTheMedian() {
        val m = listOf(Pt(100f, 500f), Pt(900f, 500f))
        assertEquals(0f, Yunbi.progress(m, 80f, 520f), 0.01f)
        assertEquals(0.5f, Yunbi.progress(m, 500f, 450f), 0.01f)
        assertEquals(1f, Yunbi.progress(m, 950f, 500f), 0.01f)
        assertEquals(Stage.QI, Yunbi.stageAt(0.05f))
        assertEquals(Stage.SHOU, Yunbi.stageAt(0.95f))
    }
}
