package com.moyun.duilian.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.moyun.duilian.brush.SealPainter
import com.moyun.duilian.core.PingzeChecker
import com.moyun.duilian.core.Zodiac
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** 红包封面按微信红包封面的尺寸（957×1278）出图，贺卡有横竖两版。 */
enum class GreetingKind(val label: String, val w: Int, val h: Int) {
    ENVELOPE("红包封面", 957, 1278),
    CARD("横版贺卡", 1600, 1000),
    CARD_TALL("竖版贺卡", 1080, 1500),
}

data class Greeting(
    val kind: GreetingKind = GreetingKind.ENVELOPE,
    val to: String = "",
    val wish: String = "新春快乐，万事如意！",
    val from: String = "",
    val zodiac: Zodiac = Zodiac.GOAT,
)

/**
 * 红包封面与贺卡。对联部分沿用 CoupletRenderer，所以和门上看到的字一致；
 * 文字用 StaticLayout 自动换行。
 */
object GreetingRenderer {

    private val GOLD = Color.rgb(0xE8, 0xC2, 0x6A)
    private val GOLD_DEEP = Color.rgb(0xB0, 0x82, 0x2E)

    fun render(renderer: CoupletRenderer, tf: Typeface, sealTf: Typeface, d: CoupletDesign, g: Greeting): Bitmap {
        val out = Bitmap.createBitmap(g.kind.w, g.kind.h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        when (g.kind) {
            GreetingKind.ENVELOPE -> envelope(c, renderer, tf, sealTf, d, g)
            GreetingKind.CARD -> card(c, renderer, tf, sealTf, d, g)
            GreetingKind.CARD_TALL -> cardTall(c, renderer, tf, sealTf, d, g)
        }
        return out
    }

    // ------------------------------------------------------------ 红包封面

    private fun envelope(c: Canvas, r: CoupletRenderer, tf: Typeface, sealTf: Typeface, d: CoupletDesign, g: Greeting) {
        val w = c.width.toFloat()
        val h = c.height.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.BLACK; p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.rgb(0xD6, 0x2D, 0x22), Color.rgb(0xB5, 0x1B, 0x16), Color.rgb(0x8E, 0x10, 0x0E)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        clouds(c, w, h, Color.argb(34, 255, 210, 150))
        // 封口：上方一道弧
        val flap = Path().apply {
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.3f)
            quadTo(w / 2, h * 0.42f, 0f, h * 0.3f); close()
        }
        p.color = Color.BLACK; p.shader = LinearGradient(0f, 0f, 0f, h * 0.42f, Color.rgb(0xE0, 0x3A, 0x2C), Color.rgb(0xC0, 0x22, 0x1A), Shader.TileMode.CLAMP)
        c.drawPath(flap, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = w * 0.006f
        p.color = GOLD
        val rim = Path().apply { moveTo(0f, h * 0.3f); quadTo(w / 2, h * 0.42f, w, h * 0.3f) }
        c.drawPath(rim, p)
        // 金色双边框
        p.strokeWidth = w * 0.008f
        c.drawRoundRect(RectF(w * 0.04f, w * 0.04f, w * 0.96f, h - w * 0.04f), w * 0.03f, w * 0.03f, p)
        p.strokeWidth = w * 0.003f
        c.drawRoundRect(RectF(w * 0.06f, w * 0.06f, w * 0.94f, h - w * 0.06f), w * 0.025f, w * 0.025f, p)
        p.style = Paint.Style.FILL
        // 横批写在封口上
        val title = PingzeChecker.clean(d.horizontal).ifBlank { "新春大吉" }
        goldText(c, title, w / 2, h * 0.17f, min(w * 0.13f, w * 0.72f / title.length), tf)
        // 生肖圆章（开口处）
        val cy = h * 0.4f
        val rad = w * 0.15f
        p.color = Color.BLACK; p.shader = RadialGradient(w / 2 - rad * 0.3f, cy - rad * 0.3f, rad * 1.4f, intArrayOf(Color.rgb(0xFF, 0xEB, 0xAE), GOLD, GOLD_DEEP), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(w / 2, cy, rad, p)
        p.shader = null
        p.color = Color.rgb(0xA8, 0x18, 0x12)
        p.textAlign = Paint.Align.CENTER
        p.typeface = tf
        p.textSize = rad * 1.25f
        val fm = p.fontMetrics
        c.drawText(g.zodiac.animal.toString(), w / 2, cy - (fm.ascent + fm.descent) / 2, p)
        // 祝福语与称呼
        var y = h * 0.56f
        if (g.to.isNotBlank()) {
            y = paragraph(c, g.to.trim() + "：", tf, w * 0.07f, GOLD, w * 0.14f, y, w * 0.72f, Layout.Alignment.ALIGN_CENTER)
        }
        y = paragraph(c, g.wish.ifBlank { "新春快乐" }, tf, w * 0.075f, Color.rgb(0xFF, 0xF1, 0xD0), w * 0.14f, y + w * 0.02f, w * 0.72f, Layout.Alignment.ALIGN_CENTER)
        // 上下联写在两侧，竖排小字
        val up = PingzeChecker.clean(d.upper)
        val low = PingzeChecker.clean(d.lower)
        verticalGold(c, up, w * 0.89f, h * 0.48f, h * 0.36f, tf)
        verticalGold(c, low, w * 0.11f, h * 0.48f, h * 0.36f, tf)
        // 落款与印
        if (g.from.isNotBlank()) {
            paragraph(c, g.from.trim() + " 敬贺", tf, w * 0.05f, GOLD, w * 0.14f, h * 0.86f, w * 0.6f, Layout.Alignment.ALIGN_OPPOSITE)
            SealPainter.draw(c, w * 0.8f, h * 0.885f + w * 0.035f, w * 0.08f, g.from.trim().take(2), 7, sealTf)
        }
    }

    // ------------------------------------------------------------ 横版贺卡

    private fun card(c: Canvas, r: CoupletRenderer, tf: Typeface, sealTf: Typeface, d: CoupletDesign, g: Greeting) {
        val w = c.width.toFloat()
        val h = c.height.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // 底：宣纸
        PaperArt.draw(c, RectF(0f, 0f, w, h), PaperStyle.XUAN, 21)
        // 左侧朱红色块，放一副小对联
        val left = RectF(0f, 0f, w * 0.42f, h)
        p.color = Color.BLACK; p.shader = LinearGradient(0f, 0f, left.right, h, Color.rgb(0xB8, 0x24, 0x1C), Color.rgb(0x86, 0x12, 0x10), Shader.TileMode.CLAMP)
        c.drawRect(left, p)
        p.shader = null
        clouds(c, left.right, h, Color.argb(30, 255, 210, 150))
        miniCouplet(c, r, d, RectF(left.left + w * 0.03f, h * 0.08f, left.right - w * 0.03f, h * 0.92f))
        // 金线分隔
        p.color = GOLD
        c.drawRect(left.right, 0f, left.right + w * 0.006f, h, p)
        // 右侧文字
        val x0 = left.right + w * 0.06f
        val tw = w - x0 - w * 0.06f
        var y = h * 0.12f
        val zodiacTitle = "${g.zodiac.animal}年新春"
        p.color = Color.rgb(0xA8, 0x18, 0x12)
        p.typeface = tf
        p.textSize = h * 0.09f
        c.drawText(zodiacTitle, x0, y + h * 0.07f, p)
        y += h * 0.15f
        p.color = Color.argb(120, 0xA8, 0x18, 0x12)
        c.drawRect(x0, y, x0 + tw * 0.4f, y + h * 0.004f, p)
        y += h * 0.05f
        if (g.to.isNotBlank()) y = paragraph(c, g.to.trim() + "：", tf, h * 0.06f, Color.rgb(0x2A, 0x22, 0x1C), x0, y, tw, Layout.Alignment.ALIGN_NORMAL) + h * 0.02f
        y = paragraph(c, "　　" + g.wish.ifBlank { "新春快乐，万事如意！" }, tf, h * 0.058f, Color.rgb(0x2A, 0x22, 0x1C), x0, y, tw, Layout.Alignment.ALIGN_NORMAL, 1.35f)
        if (g.from.isNotBlank()) {
            val fy = h * 0.8f
            paragraph(c, g.from.trim() + " 敬贺", tf, h * 0.05f, Color.rgb(0x2A, 0x22, 0x1C), x0, fy, tw - h * 0.12f, Layout.Alignment.ALIGN_OPPOSITE)
            SealPainter.draw(c, x0 + tw - h * 0.05f, fy + h * 0.035f, h * 0.09f, g.from.trim().take(2), 9, sealTf)
        }
        PaperArt.light(c, RectF(0f, 0f, w, h))
    }

    // ------------------------------------------------------------ 竖版贺卡

    private fun cardTall(c: Canvas, r: CoupletRenderer, tf: Typeface, sealTf: Typeface, d: CoupletDesign, g: Greeting) {
        val w = c.width.toFloat()
        val h = c.height.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.BLACK; p.shader = LinearGradient(0f, 0f, 0f, h, Color.rgb(0xC4, 0x26, 0x1E), Color.rgb(0x8C, 0x12, 0x0F), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        clouds(c, w, h, Color.argb(30, 255, 210, 150))
        // 中间一张宣纸写祝福
        val inner = RectF(w * 0.22f, h * 0.2f, w * 0.78f, h * 0.9f)
        PaperArt.draw(c, inner, PaperStyle.XUAN, 33)
        p.style = Paint.Style.STROKE
        p.color = GOLD
        p.strokeWidth = w * 0.004f
        c.drawRect(RectF(inner).apply { inset(w * 0.015f, w * 0.015f) }, p)
        p.style = Paint.Style.FILL
        // 横批 + 两侧对联
        val counts = PartCounts(PingzeChecker.clean(d.upper).length, PingzeChecker.clean(d.lower).length, PingzeChecker.clean(d.horizontal).length, false)
        val n = maxOf(1, counts.upper, counts.lower)
        val u = min((inner.height()) / (n + 0.9f), w * 0.15f / 1.25f)
        val stripW = 1.25f * u
        val stripH = (n + 0.9f) * u
        val sx = (inner.left - stripW) / 2
        drawPart(c, r, d, CoupletPart.UPPER, counts.upper, RectF(w - sx - stripW, inner.top, w - sx, inner.top + stripH))
        drawPart(c, r, d, CoupletPart.LOWER, counts.lower, RectF(sx, inner.top, sx + stripW, inner.top + stripH))
        if (counts.horizontal > 0) {
            val hw = (counts.horizontal + 0.9f) * u
            val hh = 1.25f * u
            val top = (inner.top - hh) / 2
            drawPart(c, r, d, CoupletPart.HORIZONTAL, counts.horizontal, RectF(w / 2 - hw / 2, top, w / 2 + hw / 2, top + hh))
        }
        val x0 = inner.left + w * 0.06f
        val tw = inner.width() - w * 0.12f
        var y = inner.top + w * 0.08f
        p.color = Color.rgb(0xA8, 0x18, 0x12)
        p.typeface = tf
        p.textAlign = Paint.Align.CENTER
        p.textSize = w * 0.075f
        c.drawText("${g.zodiac.animal}年新春", inner.centerX(), y + w * 0.06f, p)
        y += w * 0.14f
        if (g.to.isNotBlank()) y = paragraph(c, g.to.trim() + "：", tf, w * 0.05f, Color.rgb(0x2A, 0x22, 0x1C), x0, y, tw, Layout.Alignment.ALIGN_NORMAL) + w * 0.015f
        paragraph(c, "　　" + g.wish.ifBlank { "新春快乐，万事如意！" }, tf, w * 0.048f, Color.rgb(0x2A, 0x22, 0x1C), x0, y, tw, Layout.Alignment.ALIGN_NORMAL, 1.4f)
        if (g.from.isNotBlank()) {
            val fy = inner.bottom - w * 0.16f
            paragraph(c, g.from.trim() + " 敬贺", tf, w * 0.042f, Color.rgb(0x2A, 0x22, 0x1C), x0, fy, tw - w * 0.1f, Layout.Alignment.ALIGN_OPPOSITE)
            SealPainter.draw(c, x0 + tw - w * 0.04f, fy + w * 0.03f, w * 0.075f, g.from.trim().take(2), 5, sealTf)
        }
    }

    // ------------------------------------------------------------ 零件


    private fun drawPart(c: Canvas, r: CoupletRenderer, d: CoupletDesign, part: CoupletPart, n: Int, rect: RectF) {
        if (n <= 0) return
        DoorScene.drawPaperShadow(c, rect, false, rect.width() * 4f)
        r.drawPart(c, rect, d, part, null)
    }

    /** 在 box 里排一副小对联：横批在上，上联右、下联左。 */
    private fun miniCouplet(c: Canvas, r: CoupletRenderer, d: CoupletDesign, box: RectF) {
        val up = PingzeChecker.clean(d.upper).length
        val low = PingzeChecker.clean(d.lower).length
        val hor = PingzeChecker.clean(d.horizontal).length
        val n = maxOf(1, up, low)
        val totalH = (n + 0.9f) + (if (hor > 0) 1.25f + 0.5f else 0f)
        val u = min(box.height() / totalH, box.width() / (1.25f * 2 + maxOf(hor + 0.9f, 2.5f) * 0.6f))
        var top = box.centerY() - totalH * u / 2
        if (hor > 0) {
            val hw = (hor + 0.9f) * u
            drawPart(c, r, d, CoupletPart.HORIZONTAL, hor, RectF(box.centerX() - hw / 2, top, box.centerX() + hw / 2, top + 1.25f * u))
            top += (1.25f + 0.5f) * u
        }
        val gap = maxOf((hor + 0.9f) * u / 2 - 1.25f * u * 0.5f, u * 0.9f)
        drawPart(c, r, d, CoupletPart.UPPER, up, RectF(box.centerX() + gap, top, box.centerX() + gap + 1.25f * u, top + (up + 0.9f) * u))
        drawPart(c, r, d, CoupletPart.LOWER, low, RectF(box.centerX() - gap - 1.25f * u, top, box.centerX() - gap, top + (low + 0.9f) * u))
    }

    private fun paragraph(c: Canvas, text: String, tf: Typeface, size: Float, color: Int, x: Float, y: Float, width: Float, align: Layout.Alignment, spacing: Float = 1.2f): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = size; this.color = color }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, width.toInt().coerceAtLeast(1))
            .setAlignment(align)
            .setLineSpacing(0f, spacing)
            .build()
        c.save()
        c.translate(x, y)
        layout.draw(c)
        c.restore()
        return y + layout.height
    }

    private fun goldText(c: Canvas, s: String, cx: Float, cy: Float, size: Float, tf: Typeface) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = size
            textAlign = Paint.Align.CENTER
        }
        val fm = p.fontMetrics
        val base = cy - (fm.ascent + fm.descent) / 2
        p.color = Color.argb(110, 60, 0, 0)
        c.drawText(s, cx + size * 0.03f, base + size * 0.04f, p)
        p.color = Color.BLACK; p.shader = LinearGradient(0f, cy - size / 2, 0f, cy + size / 2, intArrayOf(Color.rgb(0xFF, 0xEE, 0xB8), GOLD, GOLD_DEEP), null, Shader.TileMode.CLAMP)
        c.drawText(s, cx, base, p)
    }

    private fun verticalGold(c: Canvas, s: String, cx: Float, top: Float, height: Float, tf: Typeface) {
        if (s.isEmpty()) return
        val size = min(height / s.length * 0.86f, c.width * 0.07f)
        val step = min(height / s.length, size * 1.15f)
        val start = top + (height - step * s.length) / 2 + step / 2
        s.forEachIndexed { i, ch -> goldText(c, ch.toString(), cx, start + i * step, size, tf) }
    }

    /** 祥云纹：一排排卷云，淡淡地铺在底色上。 */
    private fun clouds(c: Canvas, w: Float, h: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w * 0.004f; this.color = color }
        val r = w * 0.05f
        var row = 0
        var y = r
        while (y < h + r) {
            var x = if (row % 2 == 0) r else r * 3
            while (x < w + r) {
                c.drawArc(RectF(x - r, y - r, x + r, y + r), 180f, 180f, false, p)
                c.drawArc(RectF(x - r * 0.55f, y - r * 0.55f, x + r * 0.55f, y + r * 0.55f), 180f, 270f, false, p)
                x += r * 4
            }
            y += r * 2.2f
            row++
        }
        // 角花
        val corner = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w * 0.005f; this.color = GOLD }
        for ((cx, cy, a) in listOf(Triple(0f, 0f, 0f), Triple(w, 0f, 90f), Triple(w, h, 180f), Triple(0f, h, 270f))) {
            c.save(); c.rotate(a, cx, cy)
            val s = w * 0.09f
            val path = Path()
            for (k in 0..12) {
                val t = k / 12f * Math.PI.toFloat() / 2
                val rr = s * (0.3f + 0.7f * k / 12f)
                val px = cx + cos(t) * rr * 0.4f + s * 0.12f
                val py = cy + sin(t) * rr * 0.4f + s * 0.12f
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            c.drawPath(path, corner)
            c.restore()
        }
    }
}
