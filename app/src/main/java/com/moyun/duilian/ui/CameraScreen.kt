package com.moyun.duilian.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.moyun.duilian.core.PingzeChecker
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.render.CoupletPart
import com.moyun.duilian.render.CoupletRenderer
import com.moyun.duilian.render.DoorScene
import com.moyun.duilian.render.PartCounts
import com.moyun.duilian.render.SceneComposer
import com.moyun.duilian.ui.theme.Hue
import com.moyun.duilian.util.ImageExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * 实景预览：打开相机对着自家的门，或选一张门的照片，把对联叠上去看效果。
 * 双指缩放、拖动对准门框，滑杆调两条对联的间距，拍下来存到相册。
 */
@Composable
fun CameraScreen(vm: AppViewModel, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CameraContent(vm, onClose)
    }
}

/** 叠加层的摆放：以屏幕中心为原点，U 为每格像素。 */
private class OverlayLayout(val counts: PartCounts) {
    fun rects(w: Float, h: Float, pan: Offset, zoom: Float, spread: Float): Map<CoupletPart, RectF> {
        val n = max(1, max(counts.upper, counts.lower))
        val base = h / (n + 0.9f + 4.2f)
        val u = base * zoom
        val cx = w / 2 + pan.x
        val cy = h / 2 + pan.y
        val out = LinkedHashMap<CoupletPart, RectF>()
        val stripH = (n + 0.9f) * u
        val top = cy - stripH / 2 + u * 0.6f
        val hw = (max(1, counts.horizontal) + 0.9f) * u
        val gap = max(hw / 2 + 0.8f * u, spread * u)
        if (counts.upper > 0) out[CoupletPart.UPPER] = RectF(cx + gap, top, cx + gap + 1.25f * u, top + (counts.upper + 0.9f) * u)
        if (counts.lower > 0) out[CoupletPart.LOWER] = RectF(cx - gap - 1.25f * u, top, cx - gap, top + (counts.lower + 0.9f) * u)
        if (counts.horizontal > 0) out[CoupletPart.HORIZONTAL] = RectF(cx - hw / 2, top - 1.6f * u, cx + hw / 2, top - 0.35f * u)
        if (counts.fu) {
            val s = 2.2f * u
            out[CoupletPart.FU] = RectF(cx - s / 2, cy - s / 2 + u, cx + s / 2, cy + s / 2 + u)
        }
        return out
    }
}

private val overlayPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

private fun drawOverlay(c: Canvas, rects: Map<CoupletPart, RectF>, parts: Map<CoupletPart, Bitmap>, u: Float) {
    for (p in listOf(CoupletPart.HORIZONTAL, CoupletPart.UPPER, CoupletPart.LOWER, CoupletPart.FU)) {
        val r = rects[p] ?: continue
        val b = parts[p] ?: continue
        DoorScene.drawPaperShadow(c, r, p == CoupletPart.FU, u * 4f)
        c.drawBitmap(b, null, r, overlayPaint)
    }
}

private fun fitRect(bw: Int, bh: Int, w: Float, h: Float): RectF {
    val s = max(w / bw, h / bh)
    val dw = bw * s
    val dh = bh * s
    return RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2)
}

private fun decodePhoto(ctx: Context, uri: Uri): Bitmap? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    var sample = 1
    while (max(opts.outWidth, opts.outHeight) / sample > 2400) sample *= 2
    val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
    // 按 EXIF 转正
    val rot = ctx.contentResolver.openInputStream(uri)?.use {
        when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f
        }
    } ?: 0f
    if (rot == 0f) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, android.graphics.Matrix().apply { postRotate(rot) }, true)
}.getOrNull()

@Composable
private fun CameraContent(vm: AppViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val d = vm.design

    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        asked = true
        if (!ok) vm.message = "没有相机权限，可以改用一张门的照片"
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val b = withContext(Dispatchers.IO) { decodePhoto(ctx, uri) }
            if (b == null) vm.message = "读不出这张照片" else photo = b
        }
    }
    LaunchedEffect(Unit) { if (!granted && !asked) permission.launch(Manifest.permission.CAMERA) }

    val hwCells = if (d.useHandwriting) vm.write.inkCells(d) else emptyMap()
    val counts = SceneComposer.counts(d, hwCells)
    val layout = remember(counts) { OverlayLayout(counts) }
    var parts by remember { mutableStateOf<Map<CoupletPart, Bitmap>>(emptyMap()) }
    LaunchedEffect(d, counts) {
        parts = withContext(Dispatchers.Default) {
            val cell = 150f
            val renderer = CoupletRenderer(CalligraphyFont.typeface(ctx, d.font))
            val hw = if (d.useHandwriting) vm.write.handwriting(d, cell) else emptyMap()
            SceneComposer.renderParts(renderer, d, counts, cell, hw).also { hw.values.forEach { it.bitmap.recycle() } }
        }
    }

    var size by remember { mutableStateOf(IntSize.Zero) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var spread by remember { mutableFloatStateOf(3.2f) }
    val previewView = remember {
        PreviewView(ctx).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val useCamera = photo == null && granted
    DisposableEffect(useCamera) {
        var provider: ProcessCameraProvider? = null
        if (useCamera) {
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                try {
                    val p = future.get()
                    provider = p
                    val preview = Preview.Builder().build()
                    preview.setSurfaceProvider(previewView.surfaceProvider)
                    p.unbindAll()
                    p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
                    cameraError = null
                } catch (e: Exception) {
                    cameraError = "打不开相机：${e.message ?: e.javaClass.simpleName}"
                }
            }, ContextCompat.getMainExecutor(ctx))
        }
        onDispose { provider?.unbindAll() }
    }

    fun capture() {
        val w = size.width
        val h = size.height
        if (w <= 0 || h <= 0) return
        val back: Bitmap? = photo ?: previewView.bitmap
        if (back == null) {
            vm.message = "画面还没准备好，稍等一下再拍"
            return
        }
        val rects = layout.rects(w.toFloat(), h.toFloat(), pan, zoom, spread)
        val snapshotParts = parts
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                c.drawBitmap(back, null, if (photo != null) fitRect(back.width, back.height, w.toFloat(), h.toFloat()) else RectF(0f, 0f, w.toFloat(), h.toFloat()), overlayPaint)
                drawOverlay(c, rects, snapshotParts, h / 100f)
                ImageExporter.saveToGallery(ctx, out, "duilian_shijing")
            }
            vm.message = if (ok) "实景效果图已存到相册「墨韵对联」" else "保存失败"
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { size = it }) {
        val ph = photo
        when {
            ph != null -> Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { it.nativeCanvas.drawBitmap(ph, null, fitRect(ph.width, ph.height, this.size.width, this.size.height), overlayPaint) }
            }
            granted -> AndroidView({ previewView }, Modifier.fillMaxSize())
            else -> Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("需要相机权限才能看实景", color = Color.White, fontSize = 18.sp)
                Text("也可以选一张自家门的照片", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }

        // 对联叠加层：双指缩放，单指拖动
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, p, z, _ ->
                        pan += p
                        zoom = (zoom * z).coerceIn(0.3f, 4f)
                    }
                },
        ) {
            drawIntoCanvas { c ->
                val rects = layout.rects(this.size.width, this.size.height, pan, zoom, spread)
                drawOverlay(c.nativeCanvas, rects, parts, this.size.height / 100f)
            }
        }

        // 顶部
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "关闭", tint = Color.White) }
            Text(
                cameraError ?: "把门放进画面，双指缩放、拖动对准门框",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        // 底部
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("间距", color = Color.White, fontSize = 13.sp)
                Slider(
                    value = spread,
                    onValueChange = { spread = it },
                    valueRange = 1.5f..9f,
                    colors = SliderDefaults.colors(thumbColor = Hue.Gold, activeTrackColor = Hue.Gold),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (photo == null) {
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Outlined.Photo, null, Modifier.size(18.dp), tint = Color.White); HSpace(6.dp); Text("用照片", color = Color.White)
                    }
                } else {
                    OutlinedButton(onClick = {
                        photo = null
                        if (!granted) permission.launch(Manifest.permission.CAMERA)
                    }) {
                        Icon(Icons.Outlined.Videocam, null, Modifier.size(18.dp), tint = Color.White); HSpace(6.dp); Text("回到相机", color = Color.White)
                    }
                }
                Box(Modifier.weight(1f))
                Button(
                    onClick = ::capture,
                    enabled = photo != null || granted,
                    colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar),
                ) {
                    Icon(Icons.Outlined.CameraAlt, null, Modifier.size(18.dp)); HSpace(6.dp); Text("拍下效果")
                }
            }
        }
    }
}
