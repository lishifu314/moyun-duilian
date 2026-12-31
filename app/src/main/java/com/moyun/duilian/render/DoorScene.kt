package com.moyun.duilian.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** 各部件的字数，决定纸的长短。0 表示不显示。 */
data class PartCounts(val upper: Int, val lower: Int, val horizontal: Int, val fu: Boolean) {
    fun of(p: CoupletPart) = when (p) {
        CoupletPart.UPPER -> upper
        CoupletPart.LOWER -> lower
        CoupletPart.HORIZONTAL -> horizontal
        CoupletPart.FU -> if (fu) 1 else 0
        CoupletPart.ALL -> 0
    }
}

/**
 * 门景：把对联贴在一扇「真实」的门上看效果。
 *
 * 场景用米作单位（x 向右，以门中线为 0；y 向上，以地面为 0），换算到画布时
 * 让「关键区域」（门、两侧对联、横批）完整可见，多出来的地方继续画墙、檐、地面。
 * 背景与前景（灯笼、光影）分开画，方便缓存成位图，拖动对联时只合成，不重画。
 */
object DoorScene {

    class Frame(val w: Float, val h: Float, val k: Float, val cx: Float, val baseY: Float) {
        fun x(m: Float) = cx + m * k
        fun y(m: Float) = baseY - m * k
        fun len(m: Float) = m * k
        fun rect(l: Float, b: Float, r: Float, t: Float) = RectF(x(l), y(t), x(r), y(b))
    }

    /** 每个模板的关键区域、每格的米数、福字大小与各部件的位置。 */
    private class Spec(val l: Float, val r: Float, val b: Float, val t: Float, val cellM: Float, val fuM: Float)

    private fun spec(t: SceneTemplate, c: PartCounts): Spec = when (t) {
        SceneTemplate.DOUBLE_DOOR -> {
            val n = max(1, max(c.upper, c.lower))
            Spec(-1.75f, 1.75f, -0.38f, 3.38f, min(0.26f, (2.62f - 0.42f) / (n + 0.9f)), 0.6f)
        }
        SceneTemplate.SINGLE_DOOR -> {
            val n = max(1, max(c.upper, c.lower))
            Spec(-1.2f, 1.2f, -0.12f, 2.72f, min(0.175f, (2.14f - 0.25f) / (n + 0.9f)), 0.42f)
        }
        SceneTemplate.WINDOW -> {
            val n = max(1, max(c.upper, c.lower))
            Spec(-1.15f, 1.15f, 0.62f, 2.78f, min(0.115f, (2.24f - 0.95f) / (n + 0.9f)), 0.34f)
        }
        SceneTemplate.PLAIN -> {
            // 素底：单位就是格
            val n = max(1, max(c.upper, c.lower))
            val hw = if (c.horizontal > 0) c.horizontal + 0.9f else 0f
            val halfW = max(1.25f + 0.6f + (if (c.fu) 1.6f else 0.8f), hw / 2f + 0.6f)
            val top = 0.6f + (if (c.horizontal > 0) 1.25f + 0.5f else 0f) + n + 0.9f + 0.6f
            Spec(-halfW, halfW, 0f, top, 1f, 2.0f)
        }
    }

    fun frame(t: SceneTemplate, w: Float, h: Float, c: PartCounts): Frame {
        val s = spec(t, c)
        val k = min(w / (s.r - s.l), h / (s.t - s.b))
        val midY = (s.b + s.t) / 2f
        return Frame(w, h, k, w / 2f, h / 2f + midY * k)
    }

    /** 每格的像素数（用于渲染部件位图）与福字外框的像素边长。 */
    fun cellPx(t: SceneTemplate, w: Float, h: Float, c: PartCounts): Float = frame(t, w, h, c).len(spec(t, c).cellM)

    /**
     * 各部件在画布上的位置（已加上用户拖动的偏移）。福字在双开门上每扇各一张。
     * offsets 以画布宽度为单位。
     */
    fun layout(t: SceneTemplate, w: Float, h: Float, c: PartCounts, offsets: Map<CoupletPart, PartOffset>): Map<CoupletPart, List<RectF>> {
        val f = frame(t, w, h, c)
        val s = spec(t, c)
        val u = s.cellM
        val out = LinkedHashMap<CoupletPart, List<RectF>>()
        fun strip(cxM: Float, topM: Float, n: Int): RectF {
            val ww = 1.25f * u
            val hh = (n + 0.9f) * u
            return f.rect(cxM - ww / 2, topM - hh, cxM + ww / 2, topM)
        }
        fun hor(cxM: Float, cyM: Float, n: Int): RectF {
            val ww = (n + 0.9f) * u
            val hh = 1.25f * u
            return f.rect(cxM - ww / 2, cyM - hh / 2, cxM + ww / 2, cyM + hh / 2)
        }
        fun fu(cxM: Float, cyM: Float): RectF {
            val half = s.fuM / 2
            return f.rect(cxM - half, cyM - half, cxM + half, cyM + half)
        }
        when (t) {
            SceneTemplate.DOUBLE_DOOR -> {
                if (c.upper > 0) out[CoupletPart.UPPER] = listOf(strip(1.135f, 2.66f, c.upper))
                if (c.lower > 0) out[CoupletPart.LOWER] = listOf(strip(-1.135f, 2.66f, c.lower))
                if (c.horizontal > 0) out[CoupletPart.HORIZONTAL] = listOf(hor(0f, 2.555f, c.horizontal))
                if (c.fu) out[CoupletPart.FU] = listOf(fu(-0.41f, 1.62f), fu(0.41f, 1.62f))
            }
            SceneTemplate.SINGLE_DOOR -> {
                if (c.upper > 0) out[CoupletPart.UPPER] = listOf(strip(0.74f, 2.14f, c.upper))
                if (c.lower > 0) out[CoupletPart.LOWER] = listOf(strip(-0.74f, 2.14f, c.lower))
                if (c.horizontal > 0) out[CoupletPart.HORIZONTAL] = listOf(hor(0f, 2.34f, c.horizontal))
                if (c.fu) out[CoupletPart.FU] = listOf(fu(0f, 1.42f))
            }
            SceneTemplate.WINDOW -> {
                if (c.upper > 0) out[CoupletPart.UPPER] = listOf(strip(0.84f, 2.24f, c.upper))
                if (c.lower > 0) out[CoupletPart.LOWER] = listOf(strip(-0.84f, 2.24f, c.lower))
                if (c.horizontal > 0) out[CoupletPart.HORIZONTAL] = listOf(hor(0f, 2.43f, c.horizontal))
                if (c.fu) out[CoupletPart.FU] = listOf(fu(0f, 1.6f))
            }
            SceneTemplate.PLAIN -> {
                var top = s.t - 0.6f
                if (c.horizontal > 0) {
                    out[CoupletPart.HORIZONTAL] = listOf(hor(0f, top - 0.625f, c.horizontal))
                    top -= 1.25f + 0.5f
                }
                val x = s.r - 0.6f - 0.625f
                if (c.upper > 0) out[CoupletPart.UPPER] = listOf(strip(x, top, c.upper))
                if (c.lower > 0) out[CoupletPart.LOWER] = listOf(strip(-x, top, c.lower))
                if (c.fu) out[CoupletPart.FU] = listOf(fu(0f, top - min((max(c.upper, c.lower) + 0.9f) * 0.32f, 2.2f)))
            }
        }
        // 用户拖动的偏移；双开门的两张福字左右对称移动
        for ((p, list) in out) {
            val o = offsets[p] ?: continue
            out[p] = list.mapIndexed { i, r ->
                val dx = if (p == CoupletPart.FU && list.size == 2 && i == 0) -o.dx * w else o.dx * w
                RectF(r.left + dx, r.top + o.dy * w, r.right + dx, r.bottom + o.dy * w)
            }
        }
        return out
    }

    // =================================================================== 背景

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    @Synchronized
    fun drawBackground(c: Canvas, t: SceneTemplate, w: Float, h: Float, counts: PartCounts) {
        val f = frame(t, w, h, counts)
        p.reset(); p.isAntiAlias = true
        when (t) {
            SceneTemplate.DOUBLE_DOOR -> doubleDoor(c, f)
            SceneTemplate.SINGLE_DOOR -> singleDoor(c, f)
            SceneTemplate.WINDOW -> window(c, f)
            SceneTemplate.PLAIN -> plain(c, f)
        }
    }

    @Synchronized
    fun drawForeground(c: Canvas, t: SceneTemplate, w: Float, h: Float, counts: PartCounts) {
        val f = frame(t, w, h, counts)
        p.reset(); p.isAntiAlias = true
        when (t) {
            SceneTemplate.DOUBLE_DOOR -> {
                lantern(c, f, -1.6f, 2.95f, 0.46f)
                lantern(c, f, 1.6f, 2.95f, 0.46f)
                warmLight(c, f, 0f, 2.6f, 2.8f)
            }
            SceneTemplate.SINGLE_DOOR -> warmLight(c, f, 0f, 2.9f, 2.4f)
            SceneTemplate.WINDOW -> warmLight(c, f, 0f, 1.6f, 1.6f)
            SceneTemplate.PLAIN -> Unit
        }
        vignette(c, w, h)
    }

    /** 贴在墙上的纸会投下浅浅的影子。 */
    @Synchronized
    fun drawPaperShadow(c: Canvas, r: RectF, diamond: Boolean, k: Float) {
        p.reset(); p.isAntiAlias = true
        p.color = Color.argb(70, 20, 5, 0)
        p.maskFilter = android.graphics.BlurMaskFilter(max(1f, k * 0.012f), android.graphics.BlurMaskFilter.Blur.NORMAL)
        val o = max(1f, k * 0.008f)
        if (diamond) {
            path.reset()
            path.moveTo(r.centerX() + o, r.top + o * 1.4f)
            path.lineTo(r.right + o, r.centerY() + o * 1.4f)
            path.lineTo(r.centerX() + o, r.bottom + o * 1.4f)
            path.lineTo(r.left + o, r.centerY() + o * 1.4f)
            path.close()
            c.drawPath(path, p)
        } else {
            c.drawRect(r.left + o * 0.5f, r.top + o, r.right + o, r.bottom + o * 1.6f, p)
        }
        p.maskFilter = null
    }

    // ------------------------------------------------------------ 双开大门（院门）

    private fun doubleDoor(c: Canvas, f: Frame) {
        // 青砖墙
        bricks(c, f, 0f, 3.0f, Color.rgb(0x7D, 0x7F, 0x7E), Color.rgb(0x5E, 0x61, 0x61))
        // 台基
        fillRect(c, f.rect(-9f, 0f, 9f, 0.34f), grad(f.y(0.34f), f.y(0f), Color.rgb(0x9A, 0x96, 0x8C), Color.rgb(0x74, 0x70, 0x68)))
        hline(c, f, -9f, 9f, 0.34f, Color.argb(90, 255, 255, 255), 0.01f)
        // 台阶
        fillRect(c, f.rect(-1.55f, -0.38f, 1.55f, -0.19f), grad(f.y(-0.19f), f.y(-0.38f), Color.rgb(0x8E, 0x8A, 0x80), Color.rgb(0x66, 0x62, 0x5A)))
        fillRect(c, f.rect(-1.3f, -0.19f, 1.3f, 0f), grad(f.y(0f), f.y(-0.19f), Color.rgb(0xA3, 0x9F, 0x95), Color.rgb(0x79, 0x75, 0x6D)))
        hline(c, f, -1.3f, 1.3f, 0f, Color.argb(110, 255, 255, 255), 0.008f)
        hline(c, f, -1.55f, 1.55f, -0.19f, Color.argb(90, 255, 255, 255), 0.008f)
        // 地面
        fillRect(c, RectF(0f, f.y(-0.38f), f.w, f.h), grad(f.y(-0.38f), f.h, Color.rgb(0x6A, 0x66, 0x5E), Color.rgb(0x48, 0x45, 0x40)))
        paving(c, f, -0.38f)
        // 台基与台阶的石纹
        PaperArt.grain(c, f.rect(-9f, -0.38f, 9f, 0.34f), 2, Color.argb(40, 30, 28, 24), max(0.5f, f.len(0.0015f)), 5)
        // 门柱（贴对联处），朱漆
        for (sgn in listOf(-1f, 1f)) {
            val l = if (sgn < 0) -1.33f else 0.94f
            val r = l + 0.39f
            val pillar = f.rect(l, 0.34f, r, 2.78f)
            lacquer(c, pillar, vertical = true)
            woodGrain(c, pillar, (sgn * 3).toInt() + 9, f.len(0.004f))
            aged(c, pillar, (sgn * 5).toInt() + 60, f.len(0.01f))
            // 柱础
            fillRect(c, f.rect(l - 0.03f, 0.34f, r + 0.03f, 0.44f), grad(f.y(0.44f), f.y(0.34f), Color.rgb(0x9C, 0x97, 0x8C), Color.rgb(0x6E, 0x6A, 0x62)))
        }
        // 门框
        frameWood(c, f.rect(-0.94f, 0.3f, -0.82f, 2.36f))
        frameWood(c, f.rect(0.82f, 0.3f, 0.94f, 2.36f))
        // 门楣（贴横批）
        lacquer(c, f.rect(-0.94f, 2.36f, 0.94f, 2.78f), vertical = false)
        bevel(c, f.rect(-0.9f, 2.4f, 0.9f, 2.74f), f.len(0.01f))
        hline(c, f, -0.94f, 0.94f, 2.36f, Color.argb(120, 0, 0, 0), 0.012f)
        // 门簪：楣两端
        for (x in listOf(-0.86f, 0.86f)) {
            p.color = Color.BLACK; p.shader = RadialGradient(f.x(x), f.y(2.57f), f.len(0.06f), Color.rgb(0xF1, 0xCF, 0x7A), Color.rgb(0x8E, 0x62, 0x1E), Shader.TileMode.CLAMP)
            c.drawCircle(f.x(x), f.y(2.57f), f.len(0.055f), p)
            p.shader = null
        }
        // 门扇
        for (sgn in listOf(-1f, 1f)) {
            val l = if (sgn < 0) -0.82f else 0f
            val r = l + 0.82f
            val leaf = f.rect(l, 0.42f, r, 2.36f)
            lacquer(c, leaf, vertical = true, deep = true)
            woodGrain(c, leaf, (sgn * 7).toInt() + 20, f.len(0.004f))
            // 木板拼缝
            p.color = Color.argb(60, 0, 0, 0)
            p.strokeWidth = max(1f, f.len(0.006f))
            for (k in 1..4) {
                val x = leaf.left + leaf.width() * k / 5f
                c.drawLine(x, leaf.top, x, leaf.bottom, p)
                p.color = Color.argb(26, 255, 200, 170)
                c.drawLine(x + p.strokeWidth, leaf.top, x + p.strokeWidth, leaf.bottom, p)
                p.color = Color.argb(60, 0, 0, 0)
            }
            // 门扇四周的边梃，略微凸起
            bevel(c, RectF(leaf).apply { inset(f.len(0.025f), f.len(0.025f)) }, f.len(0.012f))
            // 下部裙板
            val skirt = f.rect(l + 0.08f, 0.5f, r - 0.08f, 0.86f)
            bevel(c, skirt, f.len(0.01f))
            aged(c, leaf, (sgn * 13).toInt() + 40, f.len(0.01f))
            // 门钉：五行五列
            for (row in 0 until 5) for (col in 0 until 5) {
                val x = l + 0.13f + col * (0.56f / 4f)
                val y = 1.06f + row * 0.24f
                stud(c, f, x, y, 0.03f)
            }
            // 铺首衔环
            knocker(c, f, if (sgn < 0) -0.17f else 0.17f, 1.02f)
        }
        // 中缝
        p.color = Color.argb(150, 20, 0, 0)
        p.strokeWidth = max(1f, f.len(0.012f))
        c.drawLine(f.x(0f), f.y(2.36f), f.x(0f), f.y(0.42f), p)
        // 门槛
        frameWood(c, f.rect(-0.9f, 0.3f, 0.9f, 0.46f))
        // 额枋（彩画）
        val beam = f.rect(-9f, 2.78f, 9f, 3.0f)
        fillRect(c, beam, grad(beam.top, beam.bottom, Color.rgb(0x2F, 0x5D, 0x62), Color.rgb(0x1E, 0x3E, 0x44)))
        p.color = Color.rgb(0xC9, 0x9A, 0x3C)
        p.strokeWidth = max(1f, f.len(0.01f))
        c.drawLine(0f, beam.top + f.len(0.03f), f.w, beam.top + f.len(0.03f), p)
        c.drawLine(0f, beam.bottom - f.len(0.03f), f.w, beam.bottom - f.len(0.03f), p)
        // 旋子纹：一排圆
        var x = f.x(-9f)
        while (x < f.w + f.len(0.4f)) {
            p.style = Paint.Style.STROKE
            p.color = Color.argb(200, 0xE3, 0xC0, 0x6A)
            c.drawCircle(x, beam.centerY(), f.len(0.065f), p)
            p.color = Color.argb(160, 0x9F, 0xC6, 0xC2)
            c.drawCircle(x, beam.centerY(), f.len(0.035f), p)
            p.style = Paint.Style.FILL
            x += f.len(0.36f)
        }
        // 屋檐
        roof(c, f, 3.0f, 3.5f)
    }

    // ------------------------------------------------------------ 单扇户门（楼道入户门）

    private fun singleDoor(c: Canvas, f: Frame) {
        // 墙面：米色乳胶漆
        fillRect(c, RectF(0f, 0f, f.w, f.y(0f)), grad(0f, f.y(0f), Color.rgb(0xE9, 0xE1, 0xD2), Color.rgb(0xD6, 0xCC, 0xBA)))
        noise(c, RectF(0f, 0f, f.w, f.y(0f)), 3, Color.argb(10, 0, 0, 0), Color.argb(14, 255, 255, 255), f.len(0.004f))
        PaperArt.grain(c, RectF(0f, 0f, f.w, f.y(0f)), 0, Color.argb(16, 90, 70, 40), max(0.6f, f.len(0.004f)), 3)
        // 踢脚线
        fillRect(c, f.rect(-9f, 0f, 9f, 0.1f), grad(f.y(0.1f), f.y(0f), Color.rgb(0x8A, 0x7A, 0x68), Color.rgb(0x6A, 0x5C, 0x4E)))
        // 地砖
        fillRect(c, RectF(0f, f.y(0f), f.w, f.h), grad(f.y(0f), f.h, Color.rgb(0xC8, 0xC2, 0xB8), Color.rgb(0xA2, 0x9C, 0x92)))
        p.color = Color.argb(60, 90, 80, 70)
        p.strokeWidth = max(1f, f.len(0.004f))
        var gx = -8f
        while (gx < 8f) { c.drawLine(f.x(gx), f.y(0f), f.x(gx * 1.6f), f.h, p); gx += 0.6f }
        // 门套
        val casing = f.rect(-0.56f, 0f, 0.56f, 2.14f)
        fillRect(c, casing, grad(casing.left, casing.right, Color.rgb(0x5B, 0x3C, 0x2A), Color.rgb(0x46, 0x2D, 0x20), horizontal = true))
        // 门扇：深红防盗门，凹凸门板
        val leaf = f.rect(-0.48f, 0.02f, 0.48f, 2.06f)
        lacquer(c, leaf, vertical = true, deep = true)
        PaperArt.grain(c, leaf, 1, Color.argb(22, 0, 0, 0), max(0.4f, f.len(0.0012f)), 31, 90f)
        bevel(c, RectF(leaf).apply { inset(f.len(0.02f), f.len(0.02f)) }, f.len(0.008f))
        for ((b, t2) in listOf(0.18f to 0.92f, 1.08f to 1.9f)) {
            val panel = f.rect(-0.36f, b, 0.36f, t2)
            // 冲压门板：外圈一道斜面，里面一块凸起
            bevel(c, panel, f.len(0.03f))
            bevel(c, RectF(panel).apply { inset(f.len(0.06f), f.len(0.06f)) }, f.len(0.012f), invert = true)
        }
        // 门缝与门套的阴影
        p.color = Color.argb(140, 10, 5, 0)
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1f, f.len(0.01f))
        c.drawRect(leaf, p)
        p.style = Paint.Style.FILL
        // 门头吸顶灯
        p.color = Color.argb(70, 0, 0, 0)
        c.drawRoundRect(f.rect(-0.13f, 2.3f, 0.15f, 2.37f), f.len(0.03f), f.len(0.03f), p)
        p.color = Color.BLACK; p.shader = LinearGradient(0f, f.y(2.38f), 0f, f.y(2.3f), Color.rgb(0xFF, 0xFA, 0xEC), Color.rgb(0xE6, 0xDC, 0xC6), Shader.TileMode.CLAMP)
        c.drawRoundRect(f.rect(-0.14f, 2.31f, 0.14f, 2.38f), f.len(0.03f), f.len(0.03f), p)
        p.shader = null
        // 门把手与锁
        p.color = Color.BLACK; p.shader = LinearGradient(f.x(0.3f), 0f, f.x(0.42f), 0f, Color.rgb(0xE6, 0xE6, 0xE6), Color.rgb(0x8A, 0x8A, 0x8A), Shader.TileMode.CLAMP)
        c.drawRoundRect(f.rect(0.36f, 0.9f, 0.41f, 1.2f), f.len(0.015f), f.len(0.015f), p)
        c.drawRoundRect(f.rect(0.22f, 1.02f, 0.4f, 1.06f), f.len(0.02f), f.len(0.02f), p)
        p.shader = null
        // 猫眼
        p.color = Color.rgb(0xB8, 0xB0, 0xA0)
        c.drawCircle(f.x(0f), f.y(1.58f), f.len(0.018f), p)
        p.color = Color.rgb(0x22, 0x22, 0x26)
        c.drawCircle(f.x(0f), f.y(1.58f), f.len(0.009f), p)
        // 门牌
        p.color = Color.rgb(0xC9, 0xA0, 0x48)
        c.drawRoundRect(f.rect(-0.07f, 1.92f, 0.07f, 1.99f), f.len(0.01f), f.len(0.01f), p)
        // 地垫
        p.color = Color.rgb(0x7A, 0x2A, 0x22)
        c.drawRoundRect(RectF(f.x(-0.5f), f.y(0f) + f.len(0.05f), f.x(0.5f), f.y(0f) + f.len(0.18f)), f.len(0.03f), f.len(0.03f), p)
        // 楼道吸顶灯的光
        p.color = Color.BLACK; p.shader = RadialGradient(f.x(0f), f.y(2.8f), f.len(1.8f), Color.argb(60, 255, 240, 200), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, f.w, f.h, p)
        p.shader = null
    }

    // ------------------------------------------------------------ 窗户（粉墙花窗）

    private fun window(c: Canvas, f: Frame) {
        // 粉墙
        fillRect(c, RectF(0f, 0f, f.w, f.h), grad(0f, f.h, Color.rgb(0xF2, 0xEE, 0xE6), Color.rgb(0xDE, 0xD8, 0xCC)))
        noise(c, RectF(0f, 0f, f.w, f.h), 5, Color.argb(12, 60, 50, 40), Color.argb(16, 255, 255, 255), f.len(0.003f))
        PaperArt.grain(c, RectF(0f, 0f, f.w, f.h), 0, Color.argb(20, 110, 90, 60), max(0.6f, f.len(0.004f)), 5)
        // 墙裙：青砖
        bricks(c, f, -3f, 0.82f, Color.rgb(0x80, 0x82, 0x80), Color.rgb(0x60, 0x63, 0x62))
        // 窗台
        fillRect(c, f.rect(-0.82f, 0.82f, 0.82f, 0.9f), grad(f.y(0.9f), f.y(0.82f), Color.rgb(0x9A, 0x95, 0x8A), Color.rgb(0x6E, 0x6A, 0x62)))
        // 窗框
        val outer = f.rect(-0.7f, 0.92f, 0.7f, 2.26f)
        fillRect(c, outer, grad(outer.left, outer.right, Color.rgb(0x5A, 0x38, 0x24), Color.rgb(0x42, 0x28, 0x18), horizontal = true))
        val inner = f.rect(-0.62f, 1.0f, 0.62f, 2.18f)
        // 窗纸透出屋里的暖光
        p.color = Color.BLACK; p.shader = RadialGradient(inner.centerX(), inner.centerY(), inner.width() * 0.75f, Color.rgb(0xFF, 0xE6, 0xB0), Color.rgb(0xE2, 0xB8, 0x78), Shader.TileMode.CLAMP)
        c.drawRect(inner, p)
        p.shader = null
        PaperArt.grain(c, inner, 1, Color.argb(40, 150, 100, 40), max(0.4f, f.len(0.001f)), 8)
        bevel(c, outer, f.len(0.012f))
        // 窗棂在窗纸上的影子
        p.color = Color.argb(46, 80, 40, 10)
        p.strokeWidth = max(1.5f, f.len(0.02f))
        run {
            val cw0 = inner.width() / 6
            val ch0 = inner.height() / 6
            val o = f.len(0.012f)
            for (i in 0..6) c.drawLine(inner.left + i * cw0 + o, inner.top, inner.left + i * cw0 + o, inner.bottom, p)
            for (j in 0..6) c.drawLine(inner.left, inner.top + j * ch0 + o, inner.right, inner.top + j * ch0 + o, p)
        }
        // 步步锦窗棂
        p.color = Color.rgb(0x4E, 0x30, 0x1E)
        p.strokeWidth = max(1.5f, f.len(0.018f))
        p.strokeCap = Paint.Cap.SQUARE
        val cols = 6
        val rows = 6
        val cw = inner.width() / cols
        val ch = inner.height() / rows
        for (i in 0..cols) c.drawLine(inner.left + i * cw, inner.top, inner.left + i * cw, inner.bottom, p)
        for (j in 0..rows) c.drawLine(inner.left, inner.top + j * ch, inner.right, inner.top + j * ch, p)
        p.strokeWidth = max(1f, f.len(0.01f))
        for (i in 0 until cols) for (j in 0 until rows) {
            val l = inner.left + i * cw
            val t = inner.top + j * ch
            if ((i + j) % 2 == 0) {
                c.drawLine(l + cw * 0.3f, t, l + cw * 0.3f, t + ch * 0.6f, p)
                c.drawLine(l, t + ch * 0.6f, l + cw * 0.7f, t + ch * 0.6f, p)
            } else {
                c.drawLine(l + cw * 0.7f, t + ch * 0.4f, l + cw * 0.7f, t + ch, p)
                c.drawLine(l + cw * 0.3f, t + ch * 0.4f, l + cw, t + ch * 0.4f, p)
            }
        }
        p.strokeCap = Paint.Cap.BUTT
        // 小檐
        roof(c, f, 2.62f, 2.86f)
    }

    private fun plain(c: Canvas, f: Frame) {
        // 素底：一面刷过石灰的白墙，墙面有抹灰的起伏和细小的砂粒，光从左上方来
        val all = RectF(0f, 0f, f.w, f.h)
        fillRect(c, all, LinearGradient(0f, 0f, f.w, f.h, intArrayOf(Color.rgb(0xF6, 0xF0, 0xE4), Color.rgb(0xEC, 0xE3, 0xD2), Color.rgb(0xDC, 0xD0, 0xBA)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP))
        val ts = max(0.8f, f.w / 700f)
        PaperArt.grain(c, all, 0, Color.argb(34, 120, 95, 60), ts * 2.2f, 9)
        PaperArt.grain(c, all, 0, Color.argb(30, 255, 255, 250), ts * 1.3f, 19)
        PaperArt.grain(c, all, 2, Color.argb(36, 110, 90, 60), ts, 29)
        noise(c, all, 9, Color.argb(12, 120, 90, 40), Color.argb(16, 255, 255, 255), max(1f, f.w * 0.0012f))
        // 抹子留下的几道弧形痕
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1f, f.w * 0.004f)
        val rnd = Random(4)
        for (i in 0 until 7) {
            val cx = rnd.nextFloat() * f.w
            val cy = rnd.nextFloat() * f.h
            val rr = f.w * (0.15f + rnd.nextFloat() * 0.25f)
            p.color = if (i % 2 == 0) Color.argb(14, 255, 255, 255) else Color.argb(10, 90, 70, 40)
            c.drawArc(RectF(cx - rr, cy - rr * 0.4f, cx + rr, cy + rr * 0.4f), 200f + rnd.nextFloat() * 40f, 80f, false, p)
        }
        p.style = Paint.Style.FILL
        // 地脚线一样的墙根阴影
        fillRect(c, RectF(0f, f.h * 0.86f, f.w, f.h), grad(f.h * 0.86f, f.h, Color.TRANSPARENT, Color.argb(50, 60, 40, 20)))
    }

    // =================================================================== 挥毫页的小门

    /**
     * 挥毫页选纸用的小门：青砖墙、两根朱漆门柱（贴上下联）、门楣（贴横批）、两扇带门钉门环的门（贴福字）。
     * strips 为上下联纸的位置，lintel 为横批纸的位置，door 为门扇区域，unit 为每格像素。纸由调用方画。
     */
    @Synchronized
    fun drawMiniDoor(c: Canvas, w: Float, h: Float, door: RectF, strips: List<RectF>, lintel: RectF, unit: Float) {
        p.reset(); p.isAntiAlias = true
        val k = unit / 0.22f
        val f = Frame(w, h, k, w / 2f, door.bottom)
        fun mx(px: Float) = (px - f.cx) / k
        fun my(py: Float) = (f.baseY - py) / k
        bricks(c, f, my(h) - 0.1f, my(0f) + 0.1f, Color.rgb(0x7D, 0x7F, 0x7E), Color.rgb(0x5E, 0x61, 0x61))
        // 门楣与屋檐
        val beam = RectF(min(lintel.left, strips.minOf { it.left }) - unit * 0.3f, lintel.top - unit * 0.18f, max(lintel.right, strips.maxOf { it.right }) + unit * 0.3f, lintel.bottom + unit * 0.18f)
        if (beam.top > unit * 0.4f) roof(c, f, my(beam.top), my(0f))
        lacquer(c, beam, vertical = false)
        bevel(c, RectF(beam).apply { inset(unit * 0.08f, unit * 0.08f) }, unit * 0.04f)
        // 门柱
        for (s0 in strips) {
            val pillar = RectF(s0.left - unit * 0.18f, beam.bottom, s0.right + unit * 0.18f, h)
            lacquer(c, pillar, vertical = true)
            woodGrain(c, pillar, (s0.left).toInt() + 3, unit * 0.015f)
            aged(c, pillar, (s0.left).toInt() + 7, unit * 0.04f)
        }
        // 门扇
        val half = door.width() / 2f
        for (i in 0..1) {
            val leaf = RectF(door.left + half * i, beam.bottom, door.left + half * (i + 1), door.bottom)
            lacquer(c, leaf, vertical = true, deep = true)
            woodGrain(c, leaf, 30 + i, unit * 0.015f)
            p.color = Color.argb(60, 0, 0, 0)
            p.strokeWidth = max(1f, unit * 0.02f)
            for (j in 1..3) {
                val x = leaf.left + leaf.width() * j / 4f
                c.drawLine(x, leaf.top, x, leaf.bottom, p)
            }
            bevel(c, RectF(leaf).apply { inset(unit * 0.08f, unit * 0.08f) }, unit * 0.04f)
            aged(c, leaf, 50 + i, unit * 0.04f)
            // 门钉：避开中间贴福字的位置，排在上、下两段
            val rows = 5
            val cols = 3
            for (row in 0 until rows) for (col in 0 until cols) {
                val fy = 0.12f + row * 0.19f
                if (fy in 0.3f..0.62f) continue
                val x = leaf.left + leaf.width() * (0.22f + col * 0.28f)
                val y = leaf.top + leaf.height() * fy
                stud(c, f, mx(x), my(y), 0.022f)
            }
            knocker(c, f, mx(if (i == 0) leaf.right - leaf.width() * 0.2f else leaf.left + leaf.width() * 0.2f), my(leaf.top + leaf.height() * 0.66f))
        }
        p.color = Color.argb(150, 20, 0, 0)
        p.strokeWidth = max(1f, unit * 0.04f)
        c.drawLine(door.centerX(), beam.bottom, door.centerX(), door.bottom, p)
        warmLight(c, f, 0f, my(beam.top), 2.4f)
        vignette(c, w, h)
    }

    // =================================================================== 零件

    private fun grad(a: Float, b: Float, c0: Int, c1: Int, horizontal: Boolean = false): Shader =
        if (horizontal) LinearGradient(a, 0f, b, 0f, c0, c1, Shader.TileMode.CLAMP) else LinearGradient(0f, a, 0f, b, c0, c1, Shader.TileMode.CLAMP)

    private fun fillRect(c: Canvas, r: RectF, shader: Shader) {
        p.style = Paint.Style.FILL
        p.color = Color.BLACK; p.shader = shader
        c.drawRect(r, p)
        p.shader = null
    }

    private fun hline(c: Canvas, f: Frame, l: Float, r: Float, y: Float, color: Int, thick: Float) {
        p.color = color
        p.strokeWidth = max(1f, f.len(thick))
        c.drawLine(f.x(l), f.y(y), f.x(r), f.y(y), p)
    }

    private fun noise(c: Canvas, r: RectF, seed: Int, dark: Int, light: Int, dot: Float) {
        val rnd = Random(seed)
        val n = (r.width() * r.height() / 500f).toInt().coerceAtMost(14000)
        p.style = Paint.Style.FILL
        for (i in 0 until n) {
            p.color = if (rnd.nextBoolean()) dark else light
            c.drawCircle(r.left + rnd.nextFloat() * r.width(), r.top + rnd.nextFloat() * r.height(), max(0.6f, dot * (0.5f + rnd.nextFloat())), p)
        }
    }

    /** 青砖：一顺一丁的错缝砌法，每块颜色略有深浅。 */
    private fun bricks(c: Canvas, f: Frame, bottom: Float, top: Float, light: Int, dark: Int) {
        val bw = 0.24f
        val bh = 0.065f
        val mortar = Color.rgb(0xB9, 0xB6, 0xAE)
        val area = RectF(0f, max(0f, f.y(top)), f.w, min(f.h, f.y(bottom)))
        if (area.height() <= 0) return
        p.style = Paint.Style.FILL
        p.color = mortar
        c.drawRect(area, p)
        val rnd = Random(11)
        val gap = max(1f, f.len(0.008f))
        var row = 0
        var y = bottom
        val xStart = (0f - f.cx) / f.k - bw
        val xEnd = (f.w - f.cx) / f.k + bw
        while (y < top) {
            val off = if (row % 2 == 0) 0f else bw / 2
            var x = xStart - off
            while (x < xEnd) {
                val shade = rnd.nextFloat()
                p.color = blend(light, dark, shade * 0.8f)
                val r = f.rect(x, y, x + bw, min(top, y + bh))
                r.inset(gap / 2, gap / 2)
                c.drawRect(r, p)
                // 砖面上沿受光、下沿暗，像砌进墙里的一块块砖
                p.color = Color.argb(40, 255, 255, 255)
                c.drawRect(r.left, r.top, r.right, r.top + max(1f, r.height() * 0.1f), p)
                p.color = Color.argb(46, 0, 0, 0)
                c.drawRect(r.left, r.bottom - max(1f, r.height() * 0.12f), r.right, r.bottom, p)
                // 砖面风化的斑点
                if (rnd.nextFloat() < 0.25f) {
                    p.color = Color.argb(28, 0, 0, 0)
                    c.drawCircle(r.left + rnd.nextFloat() * r.width(), r.top + rnd.nextFloat() * r.height(), r.height() * 0.18f, p)
                }
                x += bw
            }
            y += bh
            row++
        }
        PaperArt.grain(c, area, 2, Color.argb(46, 20, 20, 20), max(0.5f, f.len(0.0016f)), 13)
        PaperArt.grain(c, area, 0, Color.argb(30, 30, 35, 30), max(0.5f, f.len(0.004f)), 17)
        // 墙面整体明暗
        p.color = Color.BLACK; p.shader = LinearGradient(0f, area.top, 0f, area.bottom, Color.argb(40, 0, 0, 0), Color.argb(10, 255, 255, 255), Shader.TileMode.CLAMP)
        c.drawRect(area, p)
        p.shader = null
    }

    /** 朱漆：红色渐变 + 细微的竖向木纹 + 边缘高光。 */
    private fun lacquer(c: Canvas, r: RectF, vertical: Boolean, deep: Boolean = false) {
        val c0 = if (deep) Color.rgb(0xA4, 0x22, 0x1A) else Color.rgb(0xB5, 0x2B, 0x20)
        val c1 = if (deep) Color.rgb(0x7A, 0x14, 0x10) else Color.rgb(0x86, 0x1A, 0x14)
        p.style = Paint.Style.FILL
        p.color = Color.BLACK; p.shader = if (vertical) LinearGradient(r.left, 0f, r.right, 0f, intArrayOf(c1, c0, c0, c1), floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP)
        else LinearGradient(0f, r.top, 0f, r.bottom, intArrayOf(c0, c1), null, Shader.TileMode.CLAMP)
        c.drawRect(r, p)
        p.shader = null
        val rnd = Random((r.left * 31 + r.top).toInt())
        p.strokeWidth = max(1f, min(r.width(), r.height()) * 0.006f)
        val lines = if (vertical) (r.width() / max(1f, p.strokeWidth * 4)).toInt().coerceIn(8, 90) else (r.height() / max(1f, p.strokeWidth * 4)).toInt().coerceIn(4, 40)
        for (i in 0 until lines) {
            p.color = if (rnd.nextBoolean()) Color.argb(20, 0, 0, 0) else Color.argb(14, 255, 200, 170)
            if (vertical) {
                val x = r.left + rnd.nextFloat() * r.width()
                c.drawLine(x, r.top, x + (rnd.nextFloat() - 0.5f) * r.width() * 0.04f, r.bottom, p)
            } else {
                val y = r.top + rnd.nextFloat() * r.height()
                c.drawLine(r.left, y, r.right, y + (rnd.nextFloat() - 0.5f) * r.height() * 0.1f, p)
            }
        }
        // 漆面高光
        p.color = Color.BLACK; p.shader = LinearGradient(0f, r.top, 0f, r.bottom, Color.argb(36, 255, 230, 210), Color.argb(0, 255, 230, 210), Shader.TileMode.CLAMP)
        c.drawRect(r, p)
        p.shader = null
    }

    /** 木纹：略带波动的竖线，深浅交替。 */
    private fun woodGrain(c: Canvas, r: RectF, seed: Int, stroke: Float) {
        val rnd = Random(seed)
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(0.8f, stroke)
        val n = (r.width() / max(2f, stroke * 3f)).toInt().coerceIn(10, 160)
        c.save()
        c.clipRect(r)
        for (i in 0 until n) {
            val x0 = r.left + rnd.nextFloat() * r.width()
            val amp = r.width() * (0.004f + rnd.nextFloat() * 0.012f)
            val freq = 2f + rnd.nextFloat() * 5f
            val ph = rnd.nextFloat() * 6.283f
            path.reset()
            val steps = 24
            for (k in 0..steps) {
                val t = k / steps.toFloat()
                val y = r.top + t * r.height()
                val x = x0 + kotlin.math.sin(t * freq + ph) * amp
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            p.color = if (rnd.nextFloat() < 0.6f) Color.argb(22 + rnd.nextInt(20), 40, 0, 0) else Color.argb(14 + rnd.nextInt(12), 255, 190, 160)
            c.drawPath(path, p)
        }
        c.restore()
        p.style = Paint.Style.FILL
    }

    /** 斜面：上、左亮，下、右暗；invert 为凹进去。 */
    private fun bevel(c: Canvas, r: RectF, wpx: Float, invert: Boolean = false) {
        val w = max(1f, wpx)
        val light = Color.argb(46, 255, 225, 205)
        val dark = Color.argb(80, 20, 0, 0)
        val a = if (invert) dark else light
        val b = if (invert) light else dark
        p.style = Paint.Style.FILL
        p.color = a
        path.reset()
        path.moveTo(r.left, r.bottom); path.lineTo(r.left, r.top); path.lineTo(r.right, r.top)
        path.lineTo(r.right - w, r.top + w); path.lineTo(r.left + w, r.top + w); path.lineTo(r.left + w, r.bottom - w); path.close()
        c.drawPath(path, p)
        p.color = b
        path.reset()
        path.moveTo(r.right, r.top); path.lineTo(r.right, r.bottom); path.lineTo(r.left, r.bottom)
        path.lineTo(r.left + w, r.bottom - w); path.lineTo(r.right - w, r.bottom - w); path.lineTo(r.right - w, r.top + w); path.close()
        c.drawPath(path, p)
    }

    /** 岁月痕迹：下部积灰、漆面细裂、边角磕掉一点漆露出底色。 */
    private fun aged(c: Canvas, r: RectF, seed: Int, unit: Float) {
        val rnd = Random(seed)
        p.color = Color.BLACK; p.shader = LinearGradient(0f, r.bottom - r.height() * 0.3f, 0f, r.bottom, Color.TRANSPARENT, Color.argb(70, 40, 20, 10), Shader.TileMode.CLAMP)
        c.drawRect(r.left, r.bottom - r.height() * 0.3f, r.right, r.bottom, p)
        p.shader = null
        // 细裂纹
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(0.7f, unit * 0.25f)
        val cracks = (r.width() * r.height() / (unit * unit * 60f)).toInt().coerceIn(4, 60)
        for (i in 0 until cracks) {
            var x = r.left + rnd.nextFloat() * r.width()
            var y = r.top + rnd.nextFloat() * r.height()
            path.reset()
            path.moveTo(x, y)
            for (k in 0 until 3 + rnd.nextInt(4)) {
                x += (rnd.nextFloat() - 0.5f) * unit * 3f
                y += (rnd.nextFloat() - 0.2f) * unit * 4f
                path.lineTo(x, y)
            }
            p.color = Color.argb(34 + rnd.nextInt(26), 30, 0, 0)
            c.save(); c.clipRect(r); c.drawPath(path, p); c.restore()
        }
        p.style = Paint.Style.FILL
        // 掉漆：靠近底部和边缘
        val chips = (r.width() / unit).toInt().coerceIn(3, 30)
        for (i in 0 until chips) {
            val nearEdge = rnd.nextBoolean()
            val x = if (nearEdge) (if (rnd.nextBoolean()) r.left + rnd.nextFloat() * unit * 2 else r.right - rnd.nextFloat() * unit * 2) else r.left + rnd.nextFloat() * r.width()
            val y = r.bottom - rnd.nextFloat() * rnd.nextFloat() * r.height() * 0.6f
            val s = unit * (0.4f + rnd.nextFloat() * 1.4f)
            p.color = Color.argb(110, 0x5A, 0x34, 0x20)
            c.save(); c.clipRect(r)
            c.drawOval(x - s, y - s * 0.6f, x + s, y + s * 0.6f, p)
            p.color = Color.argb(60, 255, 210, 180)
            c.drawOval(x - s, y - s * 0.6f, x + s * 0.2f, y - s * 0.3f, p)
            c.restore()
        }
    }

    /** 门前石板地：一块块青石板，透视地向下展开。 */
    private fun paving(c: Canvas, f: Frame, groundM: Float) {
        val top = f.y(groundM)
        if (top >= f.h) return
        val area = RectF(0f, top, f.w, f.h)
        PaperArt.grain(c, area, 0, Color.argb(36, 0, 0, 0), max(0.5f, f.len(0.003f)), 21)
        PaperArt.grain(c, area, 2, Color.argb(40, 255, 255, 255), max(0.5f, f.len(0.0015f)), 23)
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1f, f.len(0.008f))
        p.color = Color.argb(80, 20, 18, 15)
        var y = top
        var step = f.len(0.12f)
        var row = 0
        while (y < f.h) {
            c.drawLine(0f, y, f.w, y, p)
            val y2 = min(f.h, y + step)
            var x = f.cx + (if (row % 2 == 0) 0f else f.len(0.3f))
            val sw = f.len(0.6f) * (1f + row * 0.25f)
            while (x > -sw) x -= sw
            while (x < f.w + sw) {
                c.drawLine(x, y, x + (x - f.cx) * 0.15f, y2, p)
                x += sw
            }
            y = y2
            step *= 1.35f
            row++
        }
        p.style = Paint.Style.FILL
    }

    private fun frameWood(c: Canvas, r: RectF) {
        p.style = Paint.Style.FILL
        p.color = Color.BLACK; p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, Color.rgb(0x5E, 0x22, 0x18), Color.rgb(0x3C, 0x14, 0x0E), Shader.TileMode.CLAMP)
        c.drawRect(r, p)
        p.shader = null
        p.color = Color.argb(50, 255, 200, 170)
        p.strokeWidth = max(1f, min(r.width(), r.height()) * 0.06f)
        c.drawLine(r.left, r.top, r.right, r.top, p)
    }

    private fun stud(c: Canvas, f: Frame, x: Float, y: Float, rM: Float) {
        val cx = f.x(x)
        val cy = f.y(y)
        val r = f.len(rM)
        p.style = Paint.Style.FILL
        p.color = Color.argb(90, 30, 0, 0)
        c.drawCircle(cx + r * 0.25f, cy + r * 0.35f, r, p)
        p.color = Color.BLACK; p.shader = RadialGradient(cx - r * 0.35f, cy - r * 0.35f, r * 1.3f, intArrayOf(Color.rgb(0xFF, 0xF0, 0xB8), Color.rgb(0xD6, 0xA4, 0x46), Color.rgb(0x7E, 0x55, 0x18)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
        p.shader = null
    }

    /** 铺首衔环：兽面铜饰 + 门环。 */
    private fun knocker(c: Canvas, f: Frame, x: Float, y: Float) {
        val cx = f.x(x)
        val cy = f.y(y)
        val r = f.len(0.085f)
        p.style = Paint.Style.FILL
        p.color = Color.argb(90, 30, 0, 0)
        c.drawCircle(cx + r * 0.12f, cy + r * 0.16f, r, p)
        p.color = Color.BLACK; p.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.4f, intArrayOf(Color.rgb(0xF7, 0xDE, 0x92), Color.rgb(0xC0, 0x8C, 0x34), Color.rgb(0x6A, 0x45, 0x12)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
        p.shader = null
        // 兽面：眉、眼、鼻
        p.color = Color.argb(150, 0x5A, 0x38, 0x0C)
        p.strokeWidth = max(1f, r * 0.08f)
        p.style = Paint.Style.STROKE
        c.drawArc(RectF(cx - r * 0.62f, cy - r * 0.62f, cx - r * 0.08f, cy - r * 0.08f), 200f, 120f, false, p)
        c.drawArc(RectF(cx + r * 0.08f, cy - r * 0.62f, cx + r * 0.62f, cy - r * 0.08f), 220f, 120f, false, p)
        c.drawCircle(cx - r * 0.3f, cy - r * 0.18f, r * 0.1f, p)
        c.drawCircle(cx + r * 0.3f, cy - r * 0.18f, r * 0.1f, p)
        c.drawCircle(cx, cy + r * 0.18f, r * 0.12f, p)
        // 门环
        p.strokeWidth = max(1.5f, r * 0.16f)
        p.color = Color.BLACK; p.shader = LinearGradient(cx - r, cy, cx + r, cy + r * 2, Color.rgb(0xF2, 0xD2, 0x84), Color.rgb(0x8A, 0x5E, 0x1C), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy + r * 1.05f, r * 0.72f, p)
        p.shader = null
        p.style = Paint.Style.FILL
    }

    /** 屋檐：檐口一排瓦当、滴水，上面是一垄垄筒瓦。 */
    private fun roof(c: Canvas, f: Frame, bottom: Float, top: Float) {
        val area = RectF(0f, 0f, f.w, f.y(bottom))
        fillRect(c, area, grad(0f, f.y(bottom), Color.rgb(0x3A, 0x3C, 0x3E), Color.rgb(0x52, 0x55, 0x57)))
        val tileW = 0.17f
        val xStart = (0f - f.cx) / f.k - tileW
        val xEnd = (f.w - f.cx) / f.k + tileW
        // 筒瓦垄
        var x = xStart
        p.style = Paint.Style.FILL
        while (x < xEnd) {
            p.color = Color.BLACK; p.shader = LinearGradient(f.x(x), 0f, f.x(x + tileW * 0.55f), 0f, intArrayOf(Color.rgb(0x2E, 0x30, 0x32), Color.rgb(0x6A, 0x6E, 0x70), Color.rgb(0x2E, 0x30, 0x32)), null, Shader.TileMode.CLAMP)
            c.drawRect(f.x(x), 0f, f.x(x + tileW * 0.55f), f.y(bottom + 0.04f), p)
            x += tileW
        }
        p.shader = null
        // 瓦当（圆）与滴水（三角）
        x = xStart
        val r = f.len(0.05f)
        while (x < xEnd) {
            val cx = f.x(x + tileW * 0.275f)
            val cy = f.y(bottom + 0.02f)
            p.color = Color.BLACK; p.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.3f, Color.rgb(0x8C, 0x90, 0x92), Color.rgb(0x3A, 0x3C, 0x3E), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, p)
            p.shader = null
            p.color = Color.argb(120, 0x2A, 0x2C, 0x2E)
            p.style = Paint.Style.STROKE
            p.strokeWidth = max(1f, r * 0.12f)
            c.drawCircle(cx, cy, r * 0.62f, p)
            p.style = Paint.Style.FILL
            val dx = f.x(x + tileW * 0.775f)
            path.reset()
            path.moveTo(dx - r * 0.9f, cy - r * 0.4f)
            path.lineTo(dx + r * 0.9f, cy - r * 0.4f)
            path.lineTo(dx, cy + r * 0.9f)
            path.close()
            p.color = Color.rgb(0x48, 0x4B, 0x4D)
            c.drawPath(path, p)
            x += tileW
        }
        // 檐下阴影
        p.color = Color.BLACK; p.shader = LinearGradient(0f, f.y(bottom), 0f, f.y(bottom - 0.45f), Color.argb(110, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, f.y(bottom), f.w, f.y(bottom - 0.45f), p)
        p.shader = null
    }

    /** 红灯笼：椭圆灯身、金色上下盖、竖向骨架和流苏，带一圈光晕。 */
    private fun lantern(c: Canvas, f: Frame, x: Float, hangY: Float, sizeM: Float) {
        val cx = f.x(x)
        val w = f.len(sizeM * 0.82f)
        val h = f.len(sizeM)
        val top = f.y(hangY) + f.len(0.22f)
        val cy = top + h / 2
        // 光晕
        p.color = Color.BLACK; p.shader = RadialGradient(cx, cy, w * 1.6f, Color.argb(90, 255, 120, 60), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, w * 1.6f, p)
        p.shader = null
        // 吊绳
        p.color = Color.rgb(0x3A, 0x22, 0x12)
        p.strokeWidth = max(1f, f.len(0.008f))
        c.drawLine(cx, f.y(hangY), cx, top, p)
        // 灯身
        val body = RectF(cx - w / 2, top + h * 0.08f, cx + w / 2, top + h * 0.92f)
        p.color = Color.BLACK; p.shader = RadialGradient(cx - w * 0.12f, cy - h * 0.1f, w * 0.75f, intArrayOf(Color.rgb(0xFF, 0x7A, 0x4A), Color.rgb(0xE0, 0x2A, 0x1C), Color.rgb(0x8E, 0x10, 0x0C)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawOval(body, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.color = Color.argb(90, 120, 20, 10)
        p.strokeWidth = max(1f, w * 0.015f)
        for (k in 1..4) {
            val ww = w * (k / 5f)
            c.drawOval(RectF(cx - ww / 2, body.top, cx + ww / 2, body.bottom), p)
        }
        p.style = Paint.Style.FILL
        // 金盖
        p.color = Color.rgb(0xD9, 0xA8, 0x46)
        c.drawRoundRect(RectF(cx - w * 0.26f, top, cx + w * 0.26f, top + h * 0.1f), w * 0.03f, w * 0.03f, p)
        c.drawRoundRect(RectF(cx - w * 0.26f, top + h * 0.9f, cx + w * 0.26f, top + h), w * 0.03f, w * 0.03f, p)
        // 流苏
        p.color = Color.rgb(0xC8, 0x1E, 0x16)
        p.strokeWidth = max(1f, w * 0.02f)
        for (k in -3..3) {
            val xx = cx + k * w * 0.025f
            c.drawLine(xx, top + h, xx, top + h * 1.38f, p)
        }
        p.color = Color.rgb(0xD9, 0xA8, 0x46)
        c.drawRect(cx - w * 0.06f, top + h * 1.0f, cx + w * 0.06f, top + h * 1.06f, p)
    }

    private fun warmLight(c: Canvas, f: Frame, x: Float, y: Float, rM: Float) {
        p.color = Color.BLACK; p.shader = RadialGradient(f.x(x), f.y(y), f.len(rM), Color.argb(34, 255, 220, 160), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, f.w, f.h, p)
        p.shader = null
    }

    private fun vignette(c: Canvas, w: Float, h: Float) {
        p.color = Color.BLACK; p.shader = RadialGradient(w / 2, h / 2, max(w, h) * 0.72f, intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(80, 10, 5, 0)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun blend(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )
}
