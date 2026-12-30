package com.moyun.duilian.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.render.CoupletDesign
import com.moyun.duilian.render.CoupletPart
import com.moyun.duilian.render.CoupletRenderer
import com.moyun.duilian.render.DoorScene
import com.moyun.duilian.render.PartOffset
import com.moyun.duilian.render.SceneComposer
import com.moyun.duilian.ui.theme.Hue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * 门景预览：门、墙、灯笼是缓存的位图，对联是单独渲染的位图，按住任意一张可以拖到想贴的位置。
 * 拖动时只重新合成，不重新渲染，所以跟手。松手后位置记进排版，导出时一致。
 */
@Composable
fun ScenePreview(vm: AppViewModel, modifier: Modifier = Modifier, draggable: Boolean = true) {
    val ctx = LocalContext.current
    val d = vm.design
    val inkVersion = vm.write.inkVersion()
    val hwCells = remember(d.useHandwriting, inkVersion, d.upper, d.lower, d.horizontal) { if (d.useHandwriting) vm.write.inkCells(d) else emptyMap() }
    val counts = SceneComposer.counts(d, hwCells)
    var size by remember { mutableStateOf(IntSize.Zero) }

    var bg by remember { mutableStateOf<Bitmap?>(null) }
    var fg by remember { mutableStateOf<Bitmap?>(null) }
    var parts by remember { mutableStateOf<Map<CoupletPart, Bitmap>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(d.scene, size, counts) {
        if (size.width <= 0 || size.height <= 0) return@LaunchedEffect
        val (b, f) = withContext(Dispatchers.Default) { sceneLayers(d, size, counts) }
        bg = b
        fg = f
    }
    val renderKey = d.copy(offsets = emptyMap(), scene = d.scene)
    LaunchedEffect(renderKey, size, inkVersion, counts) {
        if (size.width <= 0 || size.height <= 0) return@LaunchedEffect
        loading = true
        delay(90) // 打字时不必每个字都重渲
        parts = withContext(Dispatchers.Default) { renderPreviewParts(ctx, vm, renderKey, size, counts) }
        loading = false
    }

    // 拖动
    var dragPart by remember { mutableStateOf<CoupletPart?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var dragMirror by remember { mutableStateOf(false) }
    val design by rememberUpdatedState(d)
    val countsNow by rememberUpdatedState(counts)

    fun offsetsNow(): Map<CoupletPart, PartOffset> {
        val p = dragPart ?: return d.offsets
        if (size.width <= 0) return d.offsets
        val o = d.offset(p)
        val dx = dragDelta.x / size.width * (if (dragMirror) -1 else 1)
        val dy = dragDelta.y / size.width
        return d.offsets + (p to PartOffset((o.dx + dx).coerceIn(-0.6f, 0.6f), (o.dy + dy).coerceIn(-0.8f, 0.8f)))
    }

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .clip(shape)
            .border(1.dp, Hue.Gold.copy(alpha = 0.55f), shape)
            .onSizeChanged { size = it }
            .then(
                if (!draggable) Modifier else Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        if (w <= 0f) return@awaitEachGesture
                        val dd = design
                        val rects = DoorScene.layout(dd.scene, w, h, countsNow, dd.offsets)
                        var hit: CoupletPart? = null
                        var mirror = false
                        // 福字在最上层，先测
                        for (p in listOf(CoupletPart.FU, CoupletPart.HORIZONTAL, CoupletPart.UPPER, CoupletPart.LOWER)) {
                            val list = rects[p] ?: continue
                            val i = list.indexOfFirst { r -> RectF(r).apply { inset(-12f, -12f) }.contains(down.position.x, down.position.y) }
                            if (i >= 0) {
                                hit = p
                                mirror = p == CoupletPart.FU && list.size == 2 && i == 0
                                break
                            }
                        }
                        val part = hit ?: return@awaitEachGesture
                        down.consume()
                        dragPart = part
                        dragMirror = mirror
                        dragDelta = Offset.Zero
                        drag(down.id) { change ->
                            dragDelta += change.positionChange()
                            change.consume()
                        }
                        val o = dd.offset(part)
                        val dx = dragDelta.x / w * (if (mirror) -1 else 1)
                        val dy = dragDelta.y / w
                        if (dragDelta != Offset.Zero) {
                            vm.updateDesign { it.copy(offsets = it.offsets + (part to PartOffset((o.dx + dx).coerceIn(-0.6f, 0.6f), (o.dy + dy).coerceIn(-0.8f, 0.8f)))) }
                        }
                        dragPart = null
                        dragDelta = Offset.Zero
                    }
                },
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { c ->
                val nc = c.nativeCanvas
                bg?.let { if (it.width == size.width) nc.drawBitmap(it, 0f, 0f, null) }
                val w = this.size.width
                val h = this.size.height
                val rects = DoorScene.layout(d.scene, w, h, counts, offsetsNow())
                val k = DoorScene.frame(d.scene, w, h, counts).k
                SceneComposer.drawParts(nc, rects, parts, k)
                dragPart?.let { p ->
                    val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 3.dp.toPx()
                        color = android.graphics.Color.argb(220, 0xF2, 0xC9, 0x5C)
                    }
                    rects[p]?.forEach { r -> nc.drawRoundRect(RectF(r).apply { inset(-4f, -4f) }, 6f, 6f, glow) }
                }
                fg?.let { if (it.width == size.width) nc.drawBitmap(it, 0f, 0f, null) }
            }
        }
        if (loading && parts.isEmpty()) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Hue.Gold)
    }
}

private fun sceneLayers(d: CoupletDesign, size: IntSize, counts: com.moyun.duilian.render.PartCounts): Pair<Bitmap, Bitmap> {
    val w = size.width.toFloat()
    val h = size.height.toFloat()
    val bg = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    DoorScene.drawBackground(android.graphics.Canvas(bg), d.scene, w, h, counts)
    val fg = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    DoorScene.drawForeground(android.graphics.Canvas(fg), d.scene, w, h, counts)
    return bg to fg
}

private fun renderPreviewParts(ctx: Context, vm: AppViewModel, d: CoupletDesign, size: IntSize, counts: com.moyun.duilian.render.PartCounts): Map<CoupletPart, Bitmap> {
    val w = size.width.toFloat()
    val h = size.height.toFloat()
    // 预览按 1.5 倍密度渲染，拖动放大都清楚
    val cell = max(24f, DoorScene.cellPx(d.scene, w, h, counts) * 1.5f)
    val renderer = CoupletRenderer(CalligraphyFont.typeface(ctx, d.font))
    val hw = if (d.useHandwriting) vm.write.handwriting(d, cell) else emptyMap()
    val out = SceneComposer.renderParts(renderer, d, counts, cell, hw)
    hw.values.forEach { it.bitmap.recycle() }
    return out
}
