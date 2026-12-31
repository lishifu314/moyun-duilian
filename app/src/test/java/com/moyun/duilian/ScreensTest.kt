package com.moyun.duilian

import android.graphics.PointF
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import androidx.lifecycle.ViewModelProvider
import com.moyun.duilian.brush.PracticeView
import com.moyun.duilian.brush.WriteTarget
import com.moyun.duilian.core.PresetCouplets
import com.moyun.duilian.ui.AppViewModel
import com.moyun.duilian.ui.Tab
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 用真实的 MainActivity 渲染各页面，确认内容真的画出来了（而不是空白），
 * 并把截图打印到日志里。
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port-xhdpi")
class ScreensTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun vm() = ViewModelProvider(rule.activity)[AppViewModel::class.java]

    /** 页面的主滚动列表（第一个可滚动节点；里面横向滚动的分类条排在它后面）。 */
    private fun grid() = rule.onAllNodes(hasScrollAction()).onFirst()

    /** 直接把整个窗口画到位图上（Robolectric 里 captureToImage 等不到系统绘制信号会超时）。 */
    private fun shot(name: String) {
        rule.waitForIdle()
        val bmp = rule.runOnUiThread {
            val v = rule.activity.window.decorView
            val b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            b
        }
        Shots.save(name, bmp)
    }

    @Test
    fun inspirePhone() {
        shot("inspire-phone-top")
        println("灵感页语义树：\n" + rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 12).lines().take(80).joinToString("\n"))
        rule.onNodeWithText("今日一联").assertExists()
        rule.onNodeWithText("不会写毛笔字？跟我学写").assertExists()
        grid().performScrollToNode(hasText("智能撰联"))
        rule.onNodeWithText("智能撰联").assertExists()
        shot("inspire-phone-gen")
        rule.onNodeWithText("离线撰联").performClick()
        rule.waitUntil(8000) { vm().results.isNotEmpty() }
        grid().performScrollToNode(hasText("撰得", substring = true))
        shot("inspire-phone-results")
        grid().performScrollToNode(hasText("名联雅集"))
        rule.onNodeWithText("名联雅集").assertExists()
        shot("inspire-phone-presets")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun inspireTablet() {
        shot("inspire-tablet")
        rule.onNodeWithText("今日一联").assertExists()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun writeTabletStrokeOrder() {
        val vm = vm()
        rule.runOnUiThread { vm.useCouplet(PresetCouplets.all.first(), Tab.WRITE) }
        val t0 = System.currentTimeMillis()
        var ok = false
        while (System.currentTimeMillis() - t0 < 40000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            rule.mainClock.advanceTimeBy(100)
            if (vm.write.strokeData.isNotEmpty() && !vm.write.strokeLoading) { ok = true; break }
            Thread.sleep(50)
        }
        println("挥毫页笔顺加载用时 ${System.currentTimeMillis() - t0}ms：loading=${vm.write.strokeLoading} error=${vm.write.strokeError} data=${vm.write.strokeData.size}")
        assertTrue("笔顺没有加载", ok)
        // 平板默认整条模式，也要看得到笔顺、描红和教我写
        rule.onNodeWithText("运笔示范").assertExists()
        rule.onNodeWithText("描红").assertExists()
        rule.onNodeWithText("教我写").assertExists()
        rule.onNodeWithText("描红").performClick()
        shot("write-tablet-trace")
        rule.onNodeWithText("运笔示范").performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1500, java.util.concurrent.TimeUnit.MILLISECONDS)
        shot("write-tablet-demo")
    }

    private fun waitStrokes(vm: AppViewModel) {
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < 40000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            rule.mainClock.advanceTimeBy(100)
            if (vm.write.strokeData.isNotEmpty() && !vm.write.strokeLoading) return
            Thread.sleep(50)
        }
        error("笔顺没有加载")
    }

    private fun canvasView(v: View): com.moyun.duilian.brush.BrushCanvasView? {
        if (v is com.moyun.duilian.brush.BrushCanvasView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) canvasView(v.getChildAt(i))?.let { return it }
        return null
    }

    /** 挥毫页的运笔示范：整条/逐字、墨宝展开/收起、五言/七言、横批，各截一张图看示范和格子对得上。 */
    private fun demoMatrix(prefix: String) {
        val vm = vm()
        rule.runOnUiThread {
            vm.useCouplet(com.moyun.duilian.core.Couplet("春风送暖入", "瑞雪迎新来", "万象更新"), Tab.WRITE)
        }
        fun ready(text: String) {
            val t0 = System.currentTimeMillis()
            while (System.currentTimeMillis() - t0 < 40000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                rule.mainClock.advanceTimeBy(100)
                if (!vm.write.strokeLoading && text.all { it in vm.write.strokeData }) return
                Thread.sleep(50)
            }
            error("「$text」的笔顺没有读完")
        }
        ready("春风送暖入瑞雪迎新来万象更新")
        var fake = 0L
        val cv = rule.runOnUiThread { canvasView(rule.activity.window.decorView)!! }
        rule.runOnUiThread { cv.clock = { fake } }
        fun demoShot(name: String, at: Long) {
            fake = 0L
            rule.onNodeWithText("运笔示范").performClick()
            rule.waitForIdle()
            fake = at
            rule.runOnUiThread { cv.invalidate() }
            shot("$prefix-$name")
            rule.runOnUiThread { cv.stopDemo() }
            rule.waitForIdle()
        }
        for (five in listOf(true, false)) {
            if (!five) rule.runOnUiThread {
                vm.useCouplet(com.moyun.duilian.core.Couplet("天增岁月人增寿", "春满乾坤福满门", "四季平安"), Tab.WRITE)
            }
            rule.waitForIdle()
            if (!five) ready("天增岁月人增寿春满乾坤福满门四季平安")
            val n = if (five) "5" else "7"
            for (whole in listOf(true, false)) for (open in listOf(false, true)) {
                rule.runOnUiThread {
                    vm.write.select(WriteTarget.UPPER)
                    vm.write.wholeView = whole
                    vm.write.panelOpen = open
                }
                rule.waitForIdle()
                demoShot("$n-${if (whole) "whole" else "single"}-${if (open) "open" else "closed"}", 2600)
            }
        }
        rule.runOnUiThread { vm.write.select(WriteTarget.HORIZONTAL); vm.write.panelOpen = false }
        rule.waitForIdle()
        for (whole in listOf(true, false)) {
            rule.runOnUiThread { vm.write.wholeView = whole }
            rule.waitForIdle()
            demoShot("heng-${if (whole) "whole" else "single"}", 2600)
        }
    }

    /** 主要界面走一遍：灵感、创作、挥毫（常态、展开门景、专心写）、作品、跟我学写，各截一张。 */
    private fun uiTour(prefix: String) {
        val vm = vm()
        rule.runOnUiThread { vm.useCouplet(PresetCouplets.all.first(), Tab.WRITE) }
        waitStrokes(vm)
        rule.waitForIdle()
        shot("$prefix-write")
        // 手机上的门景按钮（平板左边一直有门景）
        rule.onAllNodesWithContentDescription("在门上看").fetchSemanticsNodes().takeIf { it.isNotEmpty() }?.let {
            rule.onNodeWithContentDescription("在门上看").performClick()
            rule.waitForIdle()
            shot("$prefix-write-door")
            rule.onNodeWithContentDescription("收起门景").performClick()
        }
        rule.onNodeWithContentDescription("专心写（收起导航和选纸）").performClick()
        rule.waitForIdle()
        shot("$prefix-write-focus")
        rule.runOnUiThread { vm.write.panelOpen = true }
        rule.waitForIdle()
        shot("$prefix-write-focus-panel")
        rule.runOnUiThread { vm.write.panelOpen = false; vm.focusWrite = false }
        for (t in listOf(Tab.INSPIRE, Tab.CREATE, Tab.WORKS, Tab.SETTINGS)) {
            rule.runOnUiThread { vm.tab = t }
            rule.waitForIdle()
            shot("$prefix-${t.name.lowercase()}")
        }
    }

    /** 应用图标：自适应图标按大、小两种尺寸画出来，看小尺寸还认不认得出。 */
    @Test
    fun launcherIcon() {
        val ctx = rule.activity
        val out = android.graphics.Bitmap.createBitmap(560, 200, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        c.drawColor(android.graphics.Color.rgb(0xE8, 0xE8, 0xE8))
        var x = 4
        for (size in listOf(192, 96, 48)) {
            val d = androidx.core.content.ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher)!!
            d.setBounds(x, 4, x + size, 4 + size)
            d.draw(c)
            x += size + 12
        }
        val mono = androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_monochrome)!!
        val p = android.graphics.Paint().apply { color = android.graphics.Color.DKGRAY }
        c.drawCircle(x + 36f, 40f, 36f, p)
        mono.setBounds(x - 18, -14, x + 90, 94)
        mono.draw(c)
        Shots.save("icon", out)
    }

    @Test
    fun uiPhone() = uiTour("ui-phone")

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun uiPhoneLandscape() = uiTour("ui-phoneland")

    @Test
    @Config(qualifiers = "w800dp-h1280dp-port-mdpi")
    fun uiTabletPortrait() = uiTour("ui-tabletport")

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun writeDemoAlignedTablet() = demoMatrix("align-tablet")

    @Test
    fun writeDemoAlignedPhone() = demoMatrix("align-phone")

    @Test
    fun learnGuidesStrokeByStroke() {
        val vm = vm()
        rule.runOnUiThread { vm.openLearn() }
        rule.onNodeWithText("跟我学写").assertExists()
        rule.onNodeWithText("1·运笔三步").assertExists()
        // 第二课第一个字「十」
        rule.onNodeWithText("2·横与竖").performClick()
        rule.waitForIdle()
        val pv = rule.runOnUiThread { find(rule.activity.window.decorView) }
        rule.waitUntil(8000) { pv.data?.char == '十' }
        shot("learn-start")
        val d = pv.data!!
        fun stroke(m: List<PointF>, reverse: Boolean = false) = rule.runOnUiThread {
            val pts = if (reverse) m.reversed() else m
            var t = android.os.SystemClock.uptimeMillis()
            pv.beginStroke()
            for (k in pts.indices) {
                val a = pts[k]
                val b = pts.getOrNull(k + 1)
                val n = if (b == null) 1 else 6
                for (i in 0 until n) {
                    val f = i / n.toFloat()
                    val x = if (b == null) a.x else a.x + (b.x - a.x) * f
                    val y = if (b == null) a.y else a.y + (b.y - a.y) * f
                    t += 12
                    pv.add(pv.toViewX(x), pv.toViewY(y), t, -1f)
                }
            }
            pv.endStroke()
        }
        // 第一笔照着写
        stroke(d.medians[0])
        rule.waitForIdle()
        assertTrue("第一笔照写应通过", pv.step == 1)
        rule.onAllNodesWithText("横写得平稳", substring = true).fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }
        // 第二笔反着写：要提示方向反了，并停在这一笔
        stroke(d.medians[1], reverse = true)
        rule.waitForIdle()
        assertTrue(pv.step == 1)
        rule.onAllNodesWithText("方向反了", substring = true).fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }
        shot("learn-feedback")
        stroke(d.medians[1])
        rule.waitForIdle()
        assertTrue(pv.step == 2)
        shot("learn-done")
    }

    /** 永、福、春：从第一笔照着中线写到最后一笔，每一笔都要能往下走，最后整字写完。 */
    @Test
    fun learnWritesWholeCharacters() {
        val vm = vm()
        rule.runOnUiThread { vm.openLearn('永') }
        rule.waitForIdle()
        val pv = rule.runOnUiThread { find(rule.activity.window.decorView) }
        runCatching { rule.waitUntil(8000) { pv.data != null } }
        rule.waitForIdle()
        val ctx = rule.activity
        val all = com.moyun.duilian.brush.StrokeOrder.load(ctx, "永福春".toSet())
        var fake = 0L
        for (ch in "永福春") {
            val d = all.getValue(ch)
            var done = false
            val notes = ArrayList<String>()
            rule.runOnUiThread {
                pv.clock = null
                pv.setChar(ch, d)
                pv.listener = object : PracticeView.Listener {
                    override fun onStep(index: Int, total: Int, kind: com.moyun.duilian.core.Bihua) {}
                    override fun onFeedback(text: String, good: Boolean) { notes += (if (good) "  位置✓ " else "  位置↺ ") + text }
                    override fun onTechnique(kind: com.moyun.duilian.core.Bihua, notes2: List<com.moyun.duilian.core.Note>) {
                        notes += "  ${kind.label}：" + notes2.joinToString("；") { (if (it.ok) "✓" else "↺") + it.stage.label }
                    }
                    override fun onCharDone(goodStrokes: Int, total: Int) { done = true }
                }
            }
            for (i in 0 until d.count) {
                val m = d.medians[i]
                rule.runOnUiThread {
                    var t = 10_000L * (i + 1)
                    pv.beginStroke()
                    // 起笔停一下（顿笔），再沿中线走，收笔再停一下
                    repeat(8) { pv.add(pv.toViewX(m[0].x), pv.toViewY(m[0].y), t, -1f); t += 16 }
                    for (k in 1 until m.size) {
                        val a = m[k - 1]; val b = m[k]
                        for (j in 1..6) {
                            val f = j / 6f
                            t += 10
                            pv.add(pv.toViewX(a.x + (b.x - a.x) * f), pv.toViewY(a.y + (b.y - a.y) * f), t, -1f)
                        }
                    }
                    val e = m.last()
                    repeat(8) { pv.add(pv.toViewX(e.x), pv.toViewY(e.y), t, -1f); t += 16 }
                    pv.endStroke()
                }
                assertTrue("「$ch」第${i + 1}笔照着中线写，应该能往下走（现在停在第${pv.step + 1}笔）", pv.step == i + 1)
            }
            println("「$ch」逐笔写完：\n" + notes.joinToString("\n"))
            assertTrue("「$ch」写完应提示整字完成", done)
        }
        // 运笔示范：「永」第二笔（横折钩）写到一半时的样子
        rule.runOnUiThread {
            pv.setChar('永', all.getValue('永'))
            pv.clock = { fake }
            fake = 0L
            pv.playAll()
            fake = 1500L
            pv.invalidate()
        }
        shot("learn-demo-mid")
        rule.runOnUiThread { fake = 4200L; pv.invalidate() }
        shot("learn-demo-late")
    }

    private fun find(v: View): PracticeView {
        if (v is PracticeView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) runCatching { return find(v.getChildAt(i)) }
        error("没找到练习格")
    }
}
