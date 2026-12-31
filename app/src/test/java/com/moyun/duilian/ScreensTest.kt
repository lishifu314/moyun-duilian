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
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import androidx.lifecycle.ViewModelProvider
import com.moyun.duilian.brush.PracticeView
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
        rule.onNodeWithText("笔顺").assertExists()
        rule.onNodeWithText("描红").assertExists()
        rule.onNodeWithText("教我写").assertExists()
        rule.onNodeWithText("描红").performClick()
        shot("write-tablet-trace")
        rule.onNodeWithText("笔顺").performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1500, java.util.concurrent.TimeUnit.MILLISECONDS)
        shot("write-tablet-demo")
    }

    @Test
    fun learnGuidesStrokeByStroke() {
        val vm = vm()
        rule.runOnUiThread { vm.openLearn() }
        rule.onNodeWithText("跟我学写").assertExists()
        rule.onNodeWithText("1·握笔与下笔").assertExists()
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

    private fun find(v: View): PracticeView {
        if (v is PracticeView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) runCatching { return find(v.getChildAt(i)) }
        error("没找到练习格")
    }
}
