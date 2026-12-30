package com.moyun.duilian.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** 纸张绘制：创作页、挥毫页、导出共用，保证写的纸和贴的纸是同一种。 */
object PaperArt {
    val GOLD = Color.rgb(0xE2, 0xB8, 0x5C)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    /** 在矩形内画一张纸（含洒金、描金边）。 */
    @Synchronized
    fun draw(canvas: Canvas, r: RectF, style: PaperStyle, seed: Int) {
        fill(canvas, r, style, seed)
        when (style) {
            PaperStyle.MIAOJIN -> border(canvas, r)
            PaperStyle.SAJIN -> sprinkleGold(canvas, r, seed)
            else -> Unit
        }
    }

    private fun fill(canvas: Canvas, r: RectF, style: PaperStyle, seed: Int) {
        paint.style = Paint.Style.FILL
        paint.shader = if (style.red) {
            LinearGradient(r.left, r.top, r.right, r.bottom, Color.rgb(0xCC, 0x2C, 0x23), Color.rgb(0xA6, 0x19, 0x17), Shader.TileMode.CLAMP)
        } else {
            LinearGradient(r.left, r.top, r.right, r.bottom, Color.rgb(0xF7, 0xF0, 0xDE), Color.rgb(0xEA, 0xDD, 0xC0), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(r, paint)
        paint.shader = null
        val rnd = Random(seed * 7919 + style.ordinal)
        val u = min(r.width(), r.height())
        // 纸纹：明暗斑点
        val count = (r.width() * r.height() / 260f).toInt().coerceAtMost(9000)
        val dot = max(1f, u * 0.006f)
        for (i in 0 until count) {
            val x = r.left + rnd.nextFloat() * r.width()
            val y = r.top + rnd.nextFloat() * r.height()
            paint.color = if (rnd.nextBoolean()) Color.argb(18, 255, 255, 255) else Color.argb(16, 60, 0, 0)
            canvas.drawCircle(x, y, dot * (0.5f + rnd.nextFloat()), paint)
        }
        // 纤维：细长的短线
        paint.strokeWidth = max(1f, u * 0.0025f)
        val fibers = (r.width() * r.height() / 1400f).toInt().coerceAtMost(2600)
        for (i in 0 until fibers) {
            val x = r.left + rnd.nextFloat() * r.width()
            val y = r.top + rnd.nextFloat() * r.height()
            val a = rnd.nextFloat() * 6.283f
            val l = u * (0.01f + rnd.nextFloat() * 0.035f)
            paint.color = if (style.red) Color.argb(18, 255, 210, 190) else Color.argb(20, 130, 95, 45)
            canvas.drawLine(x, y, x + cos(a) * l, y + sin(a) * l, paint)
        }
    }

    private fun border(canvas: Canvas, r: RectF) {
        val u = min(r.width(), r.height())
        paint.style = Paint.Style.STROKE
        paint.color = GOLD
        paint.strokeWidth = u * 0.035f
        val i1 = u * 0.08f
        canvas.drawRect(r.left + i1, r.top + i1, r.right - i1, r.bottom - i1, paint)
        paint.strokeWidth = u * 0.012f
        val i2 = u * 0.13f
        canvas.drawRect(r.left + i2, r.top + i2, r.right - i2, r.bottom - i2, paint)
        // 四角回纹
        paint.strokeWidth = u * 0.014f
        val k = u * 0.09f
        for ((cx, cy, sx, sy) in listOf(
            arrayOf(r.left + i2, r.top + i2, 1f, 1f), arrayOf(r.right - i2, r.top + i2, -1f, 1f),
            arrayOf(r.left + i2, r.bottom - i2, 1f, -1f), arrayOf(r.right - i2, r.bottom - i2, -1f, -1f),
        )) {
            path.reset()
            path.moveTo(cx + sx * k, cy)
            path.lineTo(cx + sx * k, cy + sy * k)
            path.lineTo(cx, cy + sy * k)
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun sprinkleGold(canvas: Canvas, r: RectF, seed: Int) {
        val rnd = Random(seed * 104729)
        val unit = min(r.width(), r.height())
        val count = (r.width() * r.height() / (unit * unit) * 26).toInt().coerceIn(12, 900)
        paint.style = Paint.Style.FILL
        for (i in 0 until count) {
            val cx = r.left + rnd.nextFloat() * r.width()
            val cy = r.top + rnd.nextFloat() * r.height()
            val s = unit * (0.012f + rnd.nextFloat() * rnd.nextFloat() * 0.05f)
            path.reset()
            val sides = 4 + rnd.nextInt(3)
            for (k in 0 until sides) {
                val a = (k * 2 * Math.PI / sides + rnd.nextFloat() * 0.8).toFloat()
                val rr = s * (0.6f + rnd.nextFloat() * 0.6f)
                val px = cx + rr * cos(a)
                val py = cy + rr * sin(a)
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            paint.color = Color.argb(150 + rnd.nextInt(100), 0xE8, 0xC2 + rnd.nextInt(20), 0x5A + rnd.nextInt(30))
            canvas.drawPath(path, paint)
        }
    }

    /** 纸面受光：上亮下暗、边缘略压暗，让贴在门上的纸更像真的纸。 */
    @Synchronized
    fun light(canvas: Canvas, r: RectF) {
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, Color.argb(34, 255, 245, 225), Color.argb(30, 40, 10, 0), Shader.TileMode.CLAMP)
        canvas.drawRect(r, paint)
        paint.shader = RadialGradient(
            r.centerX(), r.centerY(), max(r.width(), r.height()) * 0.75f,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(36, 30, 5, 0)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(r, paint)
        paint.shader = null
    }
}
