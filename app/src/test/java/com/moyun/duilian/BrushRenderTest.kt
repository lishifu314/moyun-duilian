package com.moyun.duilian

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PointF
import androidx.test.core.app.ApplicationProvider
import com.moyun.duilian.brush.BrushType
import com.moyun.duilian.brush.CELL_REF
import com.moyun.duilian.brush.InkPoint
import com.moyun.duilian.brush.InkTone
import com.moyun.duilian.brush.StrokeBuilder
import com.moyun.duilian.brush.StrokeJudge
import com.moyun.duilian.brush.StrokeKind
import com.moyun.duilian.brush.StrokeOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot

/** 离屏画毛笔字：看起笔、行笔、收笔是否自然，边缘有没有零散黑点。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class BrushRenderTest {

    private val paper = Color.rgb(0xF4, 0xEB, 0xD6)

    /** 沿折线匀速运笔：每 8ms 一个点，开头停 [hold] 毫秒让笔压开。 */
    private fun write(b: StrokeBuilder, pts: List<PointF>, speedPxPerMs: Float, hold: Long = 80, pressure: (Float) -> Float = { -1f }) {
        var t = 1000L
        val first = pts.first()
        b.add(InkPoint(first.x, first.y, t, pressure(0f)))
        var h = 0L
        while (h < hold) { t += 16; h += 16; b.add(InkPoint(first.x, first.y, t, pressure(0f))) }
        var total = 0f
        for (k in 1 until pts.size) total += hypot(pts[k].x - pts[k - 1].x, pts[k].y - pts[k - 1].y)
        var done = 0f
        for (k in 1 until pts.size) {
            val a = pts[k - 1]; val c = pts[k]
            val seg = hypot(c.x - a.x, c.y - a.y)
            val n = maxOf(1, (seg / (speedPxPerMs * 8f)).toInt())
            for (i in 1..n) {
                val f = i / n.toFloat()
                t += 8
                val x = a.x + (c.x - a.x) * f; val y = a.y + (c.y - a.y) * f
                b.add(InkPoint(x, y, t, pressure((done + seg * f) / total)))
            }
            done += seg
        }
        b.finish()
    }

    private fun line(x0: Float, y0: Float, x1: Float, y1: Float) = listOf(PointF(x0, y0), PointF(x1, y1))

    @Test
    fun strokesSheet() {
        val w = 1200; val h = 900
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(paper)
        val cell = 260f
        var seed = 1
        fun sb(brush: BrushType, ink: InkTone = InkTone.THICK, startInk: Float = 1f, size: Float = 1f, strength: Float = 1f) =
            StrokeBuilder(c, brush, ink, cell / CELL_REF, startInk, seed++, true, size, strength)

        // 第一行：大楷慢写 / 快写 / 手写笔由轻到重
        write(sb(BrushType.DA_KAI), line(60f, 80f, 360f, 70f), 0.35f, 160)
        write(sb(BrushType.DA_KAI), line(420f, 80f, 720f, 70f), 1.6f, 40)
        write(sb(BrushType.DA_KAI), line(780f, 80f, 1140f, 70f), 0.6f, 60) { f -> 0.15f + 0.8f * f }
        // 第二行：粗细 0.5 / 1 / 2 倍
        write(sb(BrushType.ZHONG_KAI, size = 0.5f), line(60f, 230f, 360f, 230f), 0.5f)
        write(sb(BrushType.ZHONG_KAI, size = 1f), line(420f, 230f, 720f, 230f), 0.5f)
        write(sb(BrushType.ZHONG_KAI, size = 2f), line(780f, 230f, 1140f, 230f), 0.5f)
        // 第三行：淡墨、墨快干（飞白）、浓淡 0.4
        write(sb(BrushType.DA_KAI, InkTone.LIGHT), line(60f, 390f, 360f, 380f), 0.5f)
        write(sb(BrushType.DA_KAI, startInk = 0.12f), line(420f, 390f, 720f, 380f), 1.0f)
        write(sb(BrushType.DA_KAI, strength = 0.4f), line(780f, 390f, 1140f, 380f), 0.5f)
        // 第四行：撇、捺、竖弯钩
        write(sb(BrushType.DA_KAI), listOf(PointF(300f, 470f), PointF(230f, 580f), PointF(110f, 680f)), 0.7f, 100)
        write(sb(BrushType.DA_KAI), listOf(PointF(430f, 480f), PointF(560f, 600f), PointF(720f, 690f)), 0.45f, 60)
        write(sb(BrushType.DA_KAI), listOf(PointF(860f, 470f), PointF(860f, 760f), PointF(1060f, 770f), PointF(1080f, 700f)), 0.6f, 100)
        Shots.save("brush-strokes", bmp, 1200)
    }

    /** 一条直横画完后，离中线较远处不应出现深色的零星点（v0.5 的边缘小黑点）。 */
    @Test
    fun noSpeckleOutsideStroke() {
        for (brush in listOf(BrushType.ZHONG_KAI, BrushType.DA_KAI, BrushType.DOU_BI)) {
            for (startInk in listOf(1f, 0.35f)) {
                val bmp = Bitmap.createBitmap(1000, 400, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.drawColor(Color.WHITE)
                val cell = 260f
                val maxW = brush.sizeDp * cell / CELL_REF
                write(StrokeBuilder(c, brush, InkTone.THICK, cell / CELL_REF, startInk, 7, true), line(150f, 200f, 850f, 200f), 0.5f, 100)
                var speckles = 0
                for (y in 0 until 400) for (x in 0 until 1000) {
                    val dy = abs(y - 200f)
                    val dx = if (x < 150) 150f - x else if (x > 850) x - 850f else 0f
                    // 距中线超过笔肚半径的 0.72 倍、仍明显发黑的像素
                    if (hypot(dx, dy) < maxW * 0.72f) continue
                    val p = bmp.getPixel(x, y)
                    if (Color.red(p) < 150) speckles++
                }
                println("边缘检查 $brush 墨量 $startInk：笔肚宽 ${maxW.toInt()}px，外侧深色像素 $speckles")
                assertTrue("$brush 墨量 $startInk 笔画外有 $speckles 个深色像素", speckles < 30)
            }
        }
    }

    /** 用笔顺库的中线把整个字写出来，看整体效果。 */
    @Test
    fun writeWholeCharacters() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val chars = "永福春"
        val data = StrokeOrder.load(ctx, chars.toSet())
        assertNull(StrokeOrder.lastError)
        val cell = 300f
        // 三行对比：大楷×1、中楷×1、大楷×0.65；用手写笔压力起伏（起笔轻、行笔重、收笔提）
        val rows = listOf(BrushType.DA_KAI to 1f, BrushType.ZHONG_KAI to 1f, BrushType.DA_KAI to 0.65f)
        val bmp = Bitmap.createBitmap((cell * chars.length + 40).toInt(), (cell * rows.size + 40).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(0xC8, 0x2A, 0x22))
        var seed = 3
        for ((r, row) in rows.withIndex()) for ((i, ch) in chars.withIndex()) {
            val d = data[ch]
            assertNotNull("笔顺库没有「$ch」", d)
            val ox = 20f + i * cell; val oy = 20f + r * cell
            for (m in d!!.medians) {
                val pts = m.map { PointF(ox + it.x / 1024f * cell, oy + it.y / 1024f * cell) }
                val len = StrokeJudge.length(m)
                write(StrokeBuilder(c, row.first, InkTone.THICK, cell / CELL_REF, 1f, seed++, false, row.second), pts, 0.55f, if (len < 200) 90 else 50) { f ->
                    (0.35f + 0.9f * f).coerceAtMost(0.85f) * (if (f > 0.85f) 1f - (f - 0.85f) * 3f else 1f)
                }
            }
        }
        Shots.save("brush-chars", bmp, 1300)
    }

    /** 墨快干时的飞白应是一丝丝连续的长线，而不是边上一串断断续续的小黑点。 */
    @Test
    fun dryBrushMakesLongStreaks() {
        for (brush in listOf(BrushType.ZHONG_KAI, BrushType.DA_KAI)) {
            val bmp = Bitmap.createBitmap(1000, 400, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.WHITE)
            val cell = 260f
            write(StrokeBuilder(c, brush, InkTone.THICK, cell / CELL_REF, 0.12f, 7, true), line(150f, 200f, 850f, 200f), 1.0f, 40)
            var runs = 0; var short = 0; var total = 0
            for (y in 100 until 300) {
                var len = 0
                for (x in 220 until 800) {
                    val dark = Color.red(bmp.getPixel(x, y)) < 110
                    if (dark) len++
                    if ((!dark || x == 799) && len > 0) {
                        runs++; total += len; if (len < 6) short++; len = 0
                    }
                }
            }
            val avg = if (runs == 0) 0f else total / runs.toFloat()
            println("飞白检查 $brush：深色段 $runs 段，平均长 ${"%.1f".format(avg)}px，短于 6px 的 $short 段")
            // 按像素算：落在碎段里的深色像素占比
            assertTrue("飞白断成了碎点：短段 $short / $runs", total == 0 || short * 5 <= total * 0.2f)
        }
    }

    @Test
    fun strokeOrderLoadsAndReportsMissing() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        println("打包后的笔顺目录：" + ctx.assets.list("strokes")?.joinToString())
        val m = StrokeOrder.load(ctx, "福春喜龍財".toSet())
        assertNull(StrokeOrder.lastError)
        assertTrue(m.keys.containsAll("福春喜".toSet()))
        assertTrue("繁体龍应提示不在库里", StrokeOrder.isMissing('龍'))
        assertFalse(StrokeOrder.isMissing('福'))
        assertEquals(13, m.getValue('福').count)
    }

    @Test
    fun judgeGivesSensibleAdvice() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val d = StrokeOrder.load(ctx, setOf('十')).getValue('十')
        val heng = d.medians[0]
        assertEquals(StrokeKind.HENG, StrokeKind.of(heng))
        assertEquals(StrokeKind.SHU, StrokeKind.of(d.medians[1]))
        // 照着写：好
        val ok = StrokeJudge.judge(heng.map { PointF(it.x + 10f, it.y + 8f) }, heng)
        println("照写：$ok")
        assertTrue(ok.good)
        // 反着写：提示方向反了并重写
        val rev = StrokeJudge.judge(heng.reversed(), heng)
        println("反写：$rev")
        assertTrue(rev.retry && rev.text.contains("方向反了"))
        // 整体偏下
        val low = StrokeJudge.judge(heng.map { PointF(it.x, it.y + 150f) }, heng)
        println("偏下：$low")
        assertFalse(low.good)
        assertTrue(low.text.contains("下"))
        // 写短一半
        val short = StrokeJudge.judge(com.moyun.duilian.brush.PracticeView.partial(heng, 0.45f), heng)
        println("写短：$short")
        assertTrue(short.text.contains("短"))
    }
}
