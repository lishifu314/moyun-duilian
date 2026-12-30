package com.moyun.duilian.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.moyun.duilian.core.PingzeChecker

/**
 * 把门景、对联部件、前景合成一张图。预览、导出、作品缩略图都走这里。
 *
 * hw：挥毫页写的字（透明底墨迹图）与它的字数。只有 design.useHandwriting 为真时才用。
 */
class Handwriting(val cells: Int, val bitmap: Bitmap)

object SceneComposer {

    val PARTS = listOf(CoupletPart.UPPER, CoupletPart.LOWER, CoupletPart.HORIZONTAL, CoupletPart.FU)

    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    /** hwCells：写过字的部件与它的字数。 */
    fun counts(d: CoupletDesign, hwCells: Map<CoupletPart, Int>): PartCounts {
        fun n(p: CoupletPart): Int {
            val h = if (d.useHandwriting) hwCells[p] else null
            return h ?: PingzeChecker.clean(d.textOf(p)).length
        }
        return PartCounts(n(CoupletPart.UPPER), n(CoupletPart.LOWER), n(CoupletPart.HORIZONTAL), d.showFu)
    }

    /** 渲染各部件位图，每格 cellPx 像素。 */
    fun renderParts(renderer: CoupletRenderer, d: CoupletDesign, c: PartCounts, cellPx: Float, hw: Map<CoupletPart, Handwriting>): Map<CoupletPart, Bitmap> {
        val out = LinkedHashMap<CoupletPart, Bitmap>()
        for (p in PARTS) {
            val n = c.of(p)
            if (n <= 0) continue
            val h = if (d.useHandwriting) hw[p]?.bitmap else null
            // 福字：场景里的福字外框按 fuM 定，位图按 FU_BOX 格出，绘制时再缩放
            out[p] = renderer.renderPart(d, p, n, cellPx, h)
        }
        return out
    }

    fun drawParts(canvas: Canvas, rects: Map<CoupletPart, List<RectF>>, bitmaps: Map<CoupletPart, Bitmap>, k: Float) {
        // 先画横批与对联，福字在最上层
        for (p in listOf(CoupletPart.HORIZONTAL, CoupletPart.UPPER, CoupletPart.LOWER, CoupletPart.FU)) {
            val bmp = bitmaps[p] ?: continue
            for (r in rects[p].orEmpty()) {
                DoorScene.drawPaperShadow(canvas, r, p == CoupletPart.FU, k)
                canvas.drawBitmap(bmp, null, r, bmpPaint)
            }
        }
    }

    /** 整幅合成，用于导出与缩略图。 */
    fun render(renderer: CoupletRenderer, d: CoupletDesign, hw: Map<CoupletPart, Handwriting>, w: Int, h: Int): Bitmap {
        val c = counts(d, hw.mapValues { it.value.cells })
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val fw = w.toFloat()
        val fh = h.toFloat()
        DoorScene.drawBackground(canvas, d.scene, fw, fh, c)
        val cell = DoorScene.cellPx(d.scene, fw, fh, c)
        val parts = renderParts(renderer, d, c, cell, hw)
        val rects = DoorScene.layout(d.scene, fw, fh, c, d.offsets)
        drawParts(canvas, rects, parts, DoorScene.frame(d.scene, fw, fh, c).k)
        DoorScene.drawForeground(canvas, d.scene, fw, fh, c)
        parts.values.forEach { it.recycle() }
        return out
    }

    /** 场景推荐的宽高比（宽/高）。 */
    fun aspect(t: SceneTemplate): Float = when (t) {
        SceneTemplate.DOUBLE_DOOR -> 0.9f
        SceneTemplate.SINGLE_DOOR -> 0.84f
        SceneTemplate.WINDOW -> 1.0f
        SceneTemplate.PLAIN -> 0.8f
    }
}
