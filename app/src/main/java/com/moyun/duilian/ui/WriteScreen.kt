package com.moyun.duilian.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.moyun.duilian.brush.BrushCanvasView
import com.moyun.duilian.brush.BrushType
import com.moyun.duilian.brush.GridStyle
import com.moyun.duilian.brush.InkTone
import com.moyun.duilian.brush.WritePaper
import com.moyun.duilian.ui.theme.Hue
import com.moyun.duilian.util.ImageExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 挥毫：左（或上）为纸，右（或下）为笔架、砚台和工具。 */
@Composable
fun WriteScreen(wide: Boolean) {
    var view by remember { mutableStateOf<BrushCanvasView?>(null) }
    var ink by remember { mutableFloatStateOf(1f) }
    var strokes by remember { mutableIntStateOf(0) }
    var dipTick by remember { mutableIntStateOf(0) }
    var brush by rememberSaveable { mutableStateOf(BrushType.ZHONG_KAI) }
    var inkTone by rememberSaveable { mutableStateOf(InkTone.THICK) }
    var paper by rememberSaveable { mutableStateOf(WritePaper.XUAN) }
    var grid by rememberSaveable { mutableStateOf(GridStyle.MI) }
    var cell by rememberSaveable { mutableFloatStateOf(150f) }
    var trace by rememberSaveable { mutableStateOf("") }
    var sealText by rememberSaveable { mutableStateOf("墨韵") }
    var sealArmed by remember { mutableStateOf(false) }
    var showSealDialog by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }

    val haptic = LocalHapticFeedback.current

    val canvas: @Composable (Modifier) -> Unit = { m ->
        Box(m.clip(RoundedCornerShape(12.dp)).border(1.dp, Hue.Gold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))) {
            AndroidView(
                factory = { ctx ->
                    BrushCanvasView(ctx).also { v ->
                        v.listener = object : BrushCanvasView.Listener {
                            override fun onInkChanged(ink2: Float) { ink = ink2 }
                            override fun onStrokeCountChanged(count: Int) { strokes = count }
                            override fun onInkEmpty() { hint = "笔上没墨了，去砚台里蘸一蘸" }
                            override fun onSealPlaced() { sealArmed = false }
                        }
                        view = v
                    }
                },
                update = { v ->
                    v.brush = brush
                    v.inkTone = inkTone
                    if (v.paper != paper) v.paper = paper
                    if (v.grid != grid) v.grid = grid
                    if (v.cellDp != cell) v.cellDp = cell
                    if (v.traceText != trace) v.traceText = trace
                    v.sealText = sealText
                    v.sealMode = sealArmed
                },
                modifier = Modifier.fillMaxSize(),
            )
            hint?.let {
                Text(
                    it,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopCenter).padding(10.dp)
                        .background(Color(0xCC1C1B19), RoundedCornerShape(20.dp))
                        .clickable { hint = null }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            if (sealArmed) {
                Text(
                    "点按纸上任意位置钤印",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
                        .background(Hue.Cinnabar, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }

    val tools: @Composable () -> Unit = {
        Tools(
            ink = ink, dipTick = dipTick, strokes = strokes,
            brush = brush, onBrush = { brush = it },
            inkTone = inkTone, onInk = { inkTone = it; view?.dip(); dipTick++ },
            paper = paper, onPaper = { paper = it },
            grid = grid, onGrid = { grid = it },
            cell = cell, onCell = { cell = it },
            trace = trace, onTrace = { trace = it },
            onDip = {
                view?.dip(); dipTick++; hint = null
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onUndo = { view?.undo() },
            onClear = { view?.clear() },
            onSeal = { showSealDialog = true },
            view = view,
        )
    }

    if (wide) {
        Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            canvas(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState())) { tools() }
        }
    } else {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            canvas(Modifier.fillMaxWidth().weight(1f))
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().height(250.dp).verticalScroll(rememberScrollState())) { tools() }
        }
    }

    if (showSealDialog) {
        var t by remember { mutableStateOf(sealText) }
        AlertDialog(
            onDismissRequest = { showSealDialog = false },
            title = { Text("落款钤印") },
            text = {
                Column {
                    Text("印文一到四字，如名字或闲章「吉祥」「如意」。", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(t, { t = it.take(4) }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    if (t.isNotBlank()) Seal(t, 56.dp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    sealText = t.ifBlank { "墨韵" }
                    sealArmed = true
                    showSealDialog = false
                }) { Text("去盖章") }
            },
            dismissButton = { TextButton(onClick = { showSealDialog = false }) { Text("取消") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tools(
    ink: Float, dipTick: Int, strokes: Int,
    brush: BrushType, onBrush: (BrushType) -> Unit,
    inkTone: InkTone, onInk: (InkTone) -> Unit,
    paper: WritePaper, onPaper: (WritePaper) -> Unit,
    grid: GridStyle, onGrid: (GridStyle) -> Unit,
    cell: Float, onCell: (Float) -> Unit,
    trace: String, onTrace: (String) -> Unit,
    onDip: () -> Unit, onUndo: () -> Unit, onClear: () -> Unit, onSeal: () -> Unit,
    view: BrushCanvasView?,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var askClear by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf(false) }

    fun doSave() {
        val v = view ?: return
        val bmp = v.export(includeGuides = false)
        scope.launch {
            val ok = withContext(Dispatchers.IO) { ImageExporter.saveToGallery(ctx, bmp, "moyun") }
            android.widget.Toast.makeText(ctx, if (ok) "墨宝已存入相册「墨韵对联」" else "保存失败", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && pendingSave) doSave()
        pendingSave = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 砚台与笔
        PaperCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Inkstone(ink, dipTick, inkTone, onDip, Modifier.size(width = 128.dp, height = 96.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("墨量", style = MaterialTheme.typography.labelMedium)
                    InkMeter(ink, Modifier.fillMaxWidth().height(10.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when {
                            ink > 0.6f -> "笔酣墨饱"
                            ink > 0.3f -> "墨渐枯，可写飞白"
                            ink > 0.01f -> "墨将尽，点砚台蘸墨"
                            else -> "笔已干"
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = onUndo, enabled = strokes > 0) { Icon(Icons.AutoMirrored.Outlined.Undo, "撤销") }
            FilledTonalIconButton(onClick = { askClear = true }, enabled = strokes > 0) { Icon(Icons.Outlined.DeleteSweep, "清空") }
            FilledTonalIconButton(onClick = onSeal) { Text("印", fontFamily = calligraphy(), fontSize = 18.sp, color = Hue.Cinnabar) }
            Spacer(Modifier.weight(1f))
            FilledTonalIconButton(onClick = {
                if (ImageExporter.needsLegacyPermission) { pendingSave = true; permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) } else doSave()
            }) { Icon(Icons.Outlined.Download, "保存") }
            FilledTonalIconButton(onClick = { view?.let { ImageExporter.share(ctx, it.export(false), "moyun") } }) { Icon(Icons.Outlined.Share, "分享") }
        }

        PaperCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("笔", fontFamily = calligraphy(), fontSize = 18.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrushType.entries.forEach { b -> BrushChip(b, brush == b) { onBrush(b) } }
                }
                Text("墨", fontFamily = calligraphy(), fontSize = 18.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InkTone.entries.forEach { t ->
                        Swatch(t.label, Brush.radialGradient(listOf(Color(t.color).copy(alpha = t.alpha), Color(t.color))), inkTone == t) { onInk(t) }
                    }
                }
                Text("纸", fontFamily = calligraphy(), fontSize = 18.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WritePaper.entries.forEach { p -> CnChip(p.label, paper == p) { onPaper(p) } }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GridStyle.entries.forEach { g -> CnChip(g.label, grid == g) { onGrid(g) } }
                }
                Text("字格大小 ${cell.toInt()}dp", style = MaterialTheme.typography.labelMedium)
                Slider(
                    cell, onCell, valueRange = 90f..280f,
                    colors = SliderDefaults.colors(thumbColor = Hue.Cinnabar, activeTrackColor = Hue.Cinnabar),
                )
                OutlinedTextField(
                    trace, { onTrace(it.take(32)) },
                    label = { Text("临摹范字（可选）") },
                    placeholder = { Text("如：福 或 天增岁月人增寿") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            title = { Text("清空这张纸？") },
            text = { Text("纸上所有笔画和印章都会擦掉，之后不能撤销。") },
            confirmButton = { TextButton(onClick = { onClear(); askClear = false }) { Text("清空", color = Hue.Cinnabar) } },
            dismissButton = { TextButton(onClick = { askClear = false }) { Text("留着") } },
        )
    }
}

@Composable
private fun BrushChip(b: BrushType, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .clip(shape)
            .background(if (selected) Hue.Cinnabar else MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrushGlyph(b, if (selected) Color.White else MaterialTheme.colorScheme.onSurface, Modifier.size(width = 22.dp, height = 46.dp))
        Spacer(Modifier.height(4.dp))
        Text(b.label, fontSize = 11.sp, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 画一支毛笔：竹杆 + 笔头，笔头粗细按笔种区分。 */
@Composable
private fun BrushGlyph(b: BrushType, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val headW = w * (0.28f + b.sizeDp / 56f * 0.5f)
        val shaftW = w * 0.18f
        drawRoundRect(Color(0xFFC79A5B), Offset((w - shaftW) / 2, 0f), Size(shaftW, h * 0.62f), CornerRadius(shaftW / 2))
        drawRect(color.copy(alpha = 0.5f), Offset((w - shaftW * 1.4f) / 2, h * 0.58f), Size(shaftW * 1.4f, h * 0.06f))
        val p = Path().apply {
            moveTo((w - headW) / 2, h * 0.64f)
            lineTo((w + headW) / 2, h * 0.64f)
            quadraticBezierTo((w + headW) / 2, h * 0.86f, w / 2, h)
            quadraticBezierTo((w - headW) / 2, h * 0.86f, (w - headW) / 2, h * 0.64f)
            close()
        }
        drawPath(p, Color(0xFF1A1714))
    }
}

/**
 * 砚台：石色椭圆砚面，墨池随墨量深浅变化。点按即「蘸墨」——
 * 一支笔落入墨池再提起，同时墨量充满并轻振一下。
 */
@Composable
fun Inkstone(ink: Float, dipTick: Int, tone: InkTone, onDip: () -> Unit, modifier: Modifier) {
    val dip = remember { Animatable(0f) }
    val shown by animateFloatAsState(ink, tween(500, easing = FastOutSlowInEasing), label = "ink")
    androidx.compose.runtime.LaunchedEffect(dipTick) {
        if (dipTick > 0) {
            dip.snapTo(0f)
            dip.animateTo(1f, tween(220))
            dip.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDip),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // 砚身
            drawOval(Brush.verticalGradient(listOf(Color(0xFF4B4741), Color(0xFF26231F))), Offset(0f, h * 0.18f), Size(w, h * 0.78f))
            drawOval(Color(0x33FFFFFF), Offset(w * 0.06f, h * 0.22f), Size(w * 0.88f, h * 0.66f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
            // 墨池
            val poolColor = Color(tone.color)
            val depth = 0.35f + 0.65f * shown
            drawOval(
                Brush.radialGradient(
                    listOf(poolColor.copy(alpha = depth), poolColor.copy(alpha = depth * 0.85f), Color(0xFF1A1714)),
                    center = Offset(w * 0.5f, h * 0.6f), radius = w * 0.4f,
                ),
                Offset(w * 0.16f, h * 0.34f), Size(w * 0.68f, h * 0.46f),
            )
            // 墨面高光
            drawOval(Color.White.copy(alpha = 0.16f * shown), Offset(w * 0.3f, h * 0.4f), Size(w * 0.22f, h * 0.07f))
        }
        // 蘸墨的笔
        Box(
            Modifier
                .size(width = 18.dp, height = 56.dp)
                .graphicsLayer {
                    translationY = (-30f + 26f * dip.value) * density
                    translationX = 22f * density
                    rotationZ = 18f
                },
        ) {
            BrushGlyph(BrushType.ZHONG_KAI, Color.White, Modifier.fillMaxSize())
        }
        Text(
            "蘸墨",
            fontFamily = calligraphy(),
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            color = Hue.Gold,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 4.dp).rotate(-4f),
        )
    }
}

@Composable
fun InkMeter(ink: Float, modifier: Modifier) {
    val shown by animateFloatAsState(ink, tween(400), label = "meter")
    Box(modifier.clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(shown.coerceIn(0f, 1f))
                .background(Brush.horizontalGradient(listOf(Color(0xFF55504A), Color(0xFF141210)))),
        )
    }
}
