package com.moyun.duilian.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.moyun.duilian.brush.BrushCanvasView
import com.moyun.duilian.brush.BrushType
import com.moyun.duilian.brush.GridStyle
import com.moyun.duilian.brush.InkTone
import com.moyun.duilian.brush.SheetGeometry
import com.moyun.duilian.brush.SheetPainter
import com.moyun.duilian.render.DoorScene
import com.moyun.duilian.brush.TraceMode
import com.moyun.duilian.brush.WriteTarget
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.render.PaperStyle
import com.moyun.duilian.ui.theme.Hue
import com.moyun.duilian.util.ImageExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * 挥毫：上方是一扇小门，横批、上联、下联、福字都在上面，点哪张就写哪张；
 * 中间是书桌上的纸，可整条看也可逐字放大；下方墨宝面板可收起，收起后只剩一条细栏。
 */
@Composable
fun WriteScreen(vm: AppViewModel, wide: Boolean) {
    val w = vm.write
    val d = vm.design
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var view by remember { mutableStateOf<BrushCanvasView?>(null) }
    var ink by remember { mutableFloatStateOf(1f) }
    var dipTick by remember { mutableIntStateOf(0) }
    var sealArmed by remember { mutableStateOf(false) }
    var showSealDialog by remember { mutableStateOf(false) }
    var askClear by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    var panelPx by remember { mutableIntStateOf(0) }
    var topPx by remember { mutableIntStateOf(0) }
    var demoPlaying by remember { mutableStateOf(false) }

    // 横屏手机高度不够：默认逐字写，工具条并成一行，把高度留给纸
    val short = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480
    if (w.wholeView == null) w.wholeView = wide && !short
    val whole = w.wholeView == true
    val geometry = w.geometry(d)
    val text = w.text(d)
    val n = geometry.n
    if (w.focus >= n) w.focus = n - 1
    val focusIdx = if (whole) -1 else w.focus
    val traceFont = d.font
    val traceTf = remember(traceFont) { CalligraphyFont.typeface(ctx, traceFont) }

    LaunchedEffect(d.upper, d.lower, d.horizontal) { vm.loadStrokes(ctx) }
    // 提示几秒后自己消失，不一直挡着纸
    LaunchedEffect(hint) { if (hint != null) { delay(4500); hint = null } }
    // 写字的纸跟随创作页选的纸
    LaunchedEffect(d.paper) { if (w.paper != d.paper) w.paper = d.paper }

    // 常用操作：运笔示范、描红、教我写。放在底部工具条上，单手拇指够得着
    val onDemo: () -> Unit = {
        if (demoPlaying) {
            view?.stopDemo()
            demoPlaying = false
        } else {
            val cells = if (whole) text.indices.toList() else listOfNotNull(w.focus.takeIf { it in text.indices })
            val items = cells.mapNotNull { i -> w.strokeData[text[i]]?.let { i to it } }
            val lacking = cells.map { text[it] }.filter { w.strokeData[it] == null }.distinct()
            when {
                cells.isEmpty() -> hint = "这一格没有对应的字"
                w.strokeLoading && items.isEmpty() -> hint = "笔顺数据还在读取，稍等一下再点"
                w.strokeError != null && items.isEmpty() -> {
                    hint = "笔顺数据读取失败（${w.strokeError}），已重新读取，请再点一次"
                    vm.loadStrokes(ctx)
                }
                items.isEmpty() -> hint = "「${lacking.joinToString("")}」不在笔顺库里（库里收了 3774 个常用简体字，繁体和生僻字暂时没有）"
                else -> {
                    hint = when {
                        lacking.isNotEmpty() -> "「${lacking.joinToString("")}」不在笔顺库里，演示时跳过"
                        w.traceMode == TraceMode.FONT -> "示范按标准楷书字形写，这一格先收起范字；想照着示范描，点「描红」"
                        else -> null
                    }
                    demoPlaying = true
                    view?.playStrokeOrder(items)
                }
            }
        }
    }
    val onTrace: () -> Unit = {
        w.traceMode = if (w.traceMode == TraceMode.STROKES) TraceMode.FONT else TraceMode.STROKES
        if (w.traceMode == TraceMode.STROKES) {
            val lacking = text.filter { w.strokeData[it] == null }.toSet()
            hint = when {
                w.strokeLoading -> "笔顺数据还在读取，读好后描红会自动显示"
                lacking.isNotEmpty() -> "「${lacking.joinToString("")}」不在笔顺库里，这几格用范字代替"
                else -> "浅红是字形，数字是每一笔的起笔处和先后顺序"
            }
        }
    }
    val onLearn: () -> Unit = {
        vm.openLearn(if (w.target == WriteTarget.FU) '福' else text.getOrNull(if (whole) 0 else w.focus))
    }

    val canvasArea: @Composable (Modifier) -> Unit = { m ->
        Box(m.clip(RoundedCornerShape(14.dp)).border(1.dp, Hue.Gold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))) {
            AndroidView(
                factory = { c ->
                    BrushCanvasView(c).also { v ->
                        v.listener = object : BrushCanvasView.Listener {
                            override fun onInkChanged(level: Float) { ink = level }
                            override fun onInkEmpty() { hint = "笔上没墨了，点砚台蘸一蘸" }
                            override fun onSealPlaced() { sealArmed = false }
                            override fun onStrokeEnd() { hint = null }
                            override fun onDemoFinished() { demoPlaying = false }
                        }
                        view = v
                    }
                },
                update = { v ->
                    v.brush = w.brush
                    v.inkTone = w.inkTone
                    v.brushSize = w.brushSize
                    v.inkStrength = w.inkStrength
                    v.hapticsOn = w.haptics
                    v.sealText = w.sealText
                    v.sealMode = sealArmed
                    v.bind(w.sheet(), geometry, w.paper, w.grid, w.traceMode, text, traceTf, w.strokeData, focusIdx)
                    v.setInsets(topPx.toFloat(), panelPx.toFloat(), 0f)
                },
                modifier = Modifier.fillMaxSize(),
            )

            // 顶部只留一行：在写第几字、整条/逐字、专心写
            Row(
                Modifier.fillMaxWidth().padding(10.dp).onSizeChanged { topPx = it.height + with(density) { 10.dp.roundToPx() } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cur = if (w.target == WriteTarget.FU) "" else text.getOrNull(w.focus)?.let { "「$it」" } ?: ""
                Pill(
                    if (w.target == WriteTarget.FU) "福字斗方" else if (whole) "${w.target.label} · ${n}字" else "${w.target.label} · ${w.focus + 1}/${n}$cur",
                )
                Spacer(Modifier.weight(1f))
                if (w.target != WriteTarget.FU) Segmented(listOf("整条", "逐字"), if (whole) 0 else 1) { w.wholeView = it == 0 }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Color(0xB31C1B19)).clickable { vm.focusWrite = !vm.focusWrite },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (vm.focusWrite) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        if (vm.focusWrite) "退出专心写" else "专心写（收起导航和选纸）",
                        tint = Hue.Gold, modifier = Modifier.size(22.dp),
                    )
                }
            }

            if (!whole && n > 1) {
                NavArrow(Icons.Outlined.ChevronLeft, "上一字", enabled = w.focus > 0, Modifier.align(Alignment.CenterStart)) { w.focus-- }
                NavArrow(Icons.Outlined.ChevronRight, "下一字", enabled = w.focus < n - 1, Modifier.align(Alignment.CenterEnd)) { w.focus++ }
            }

            hint?.let {
                Text(
                    it, color = Color.White, fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = with(density) { panelPx.toDp() } + 12.dp, start = 16.dp, end = 16.dp)
                        .background(Color(0xD91C1B19), RoundedCornerShape(20.dp))
                        .clickable { hint = null }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (sealArmed) {
                Text(
                    "点按纸上任意位置钤印", color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                        .background(Hue.Cinnabar, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            InkPanel(
                vm = vm,
                ink = ink,
                dipTick = dipTick,
                n = n,
                textLen = text.length,
                onDip = {
                    view?.dip(); dipTick++; hint = null
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onInkTone = { t -> vm.setWriteInk(t)?.let { hint = it }; view?.dip(); dipTick++ },
                onUndo = { view?.undo() },
                onClear = { askClear = true },
                onSeal = { showSealDialog = true },
                onSave = {
                    scope.launch {
                        val bmp = withContext(Dispatchers.Default) { renderSheetImage(w, d, geometry, w.target) }
                        val ok = withContext(Dispatchers.IO) { ImageExporter.saveToGallery(ctx, bmp, "moyun_" + w.target.name.lowercase()) }
                        vm.message = if (ok) "已存到相册「墨韵对联」" else "保存失败"
                    }
                },
                onToDoor = {
                    vm.updateDesign { it.copy(useHandwriting = true) }
                    vm.tab = Tab.CREATE
                },
                onSaveWork = { vm.saveWork(ctx) },
                demoPlaying = demoPlaying,
                onDemo = onDemo,
                onTrace = onTrace,
                onLearn = onLearn,
                compact = short,
                modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 760.dp).fillMaxWidth()
                    .onSizeChanged { panelPx = it.height },
            )
        }
    }

    if (wide && !short) {
        Row(Modifier.fillMaxSize().padding(if (vm.focusWrite) 8.dp else 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (!vm.focusWrite) Column(Modifier.width(230.dp).fillMaxHeight()) {
                SectionHeader("选纸")
                DoorPicker(vm, Modifier.fillMaxWidth().height(320.dp))
                Spacer(Modifier.height(8.dp))
                PickerCaption()
            }
            canvasArea(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        var doorOpen by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().padding(horizontal = if (vm.focusWrite) 4.dp else 12.dp, vertical = if (vm.focusWrite) 4.dp else 8.dp)) {
            if (!vm.focusWrite) {
                TargetBar(vm, doorOpen) { doorOpen = !doorOpen }
                AnimatedVisibility(doorOpen) {
                    Column {
                        Spacer(Modifier.height(6.dp))
                        DoorPicker(vm, Modifier.fillMaxWidth().height(150.dp))
                        PickerCaption()
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            canvasArea(Modifier.fillMaxWidth().weight(1f))
        }
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            title = { Text("清空这张${w.target.label}？") },
            text = { Text("这张纸上的笔画和印章都会擦掉，之后不能撤销。其他几张不受影响。") },
            confirmButton = { TextButton(onClick = { view?.clear(); askClear = false }) { Text("清空", color = Hue.Cinnabar) } },
            dismissButton = { TextButton(onClick = { askClear = false }) { Text("留着") } },
        )
    }

    if (showSealDialog) {
        var t by remember { mutableStateOf(w.sealText) }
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
                    w.sealText = t.ifBlank { "墨韵" }
                    sealArmed = true
                    showSealDialog = false
                }) { Text("去盖章") }
            },
            dismissButton = { TextButton(onClick = { showSealDialog = false }) { Text("取消") } },
        )
    }
}

/** 手机上的选纸：一行四个，点哪张写哪张；右边的门可以展开门景再选。 */
@Composable
private fun TargetBar(vm: AppViewModel, doorOpen: Boolean, onDoor: () -> Unit) {
    val w = vm.write
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(WriteTarget.UPPER, WriteTarget.LOWER, WriteTarget.HORIZONTAL, WriteTarget.FU).forEach { t ->
            val sel = w.target == t
            Text(
                t.label, fontFamily = calligraphy(), fontSize = 16.sp,
                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (sel) Hue.Cinnabar else MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, Hue.Gold.copy(alpha = if (sel) 0f else 0.45f), RoundedCornerShape(12.dp))
                    .clickable { w.select(t) }.padding(vertical = 9.dp),
            )
        }
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                .background(if (doorOpen) Hue.Cinnabar.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, Hue.Gold.copy(alpha = 0.45f), RoundedCornerShape(12.dp)).clickable(onClick = onDoor),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.DoorFront, if (doorOpen) "收起门景" else "在门上看", tint = Hue.Cinnabar) }
    }
}

@Composable
private fun PickerCaption() {
    Text(
        "点选要写的一张：右上联、左下联、上横批、门心福字",
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

/** 纸 + 墨，不含字格，用于存相册。 */
fun renderSheetImage(w: WriteState, d: com.moyun.duilian.render.CoupletDesign, g: SheetGeometry, t: WriteTarget, cellPx: Float = 420f): Bitmap {
    val out = Bitmap.createBitmap(max(1, (g.width * cellPx).toInt()), max(1, (g.height * cellPx).toInt()), Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(out)
    if (!g.isDiamond) c.drawColor(android.graphics.Color.WHITE)
    SheetPainter.drawPaper(c, g, 0f, 0f, cellPx, w.paper, seed = t.ordinal + 1, shadow = false)
    val ink = w.sheet(t).renderInk(g, cellPx)
    c.drawBitmap(ink, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
    ink.recycle()
    return out
}

// ======================================================================= 小门选纸

private class PickerLayout(val rects: Map<WriteTarget, RectF>, val door: RectF, val unit: Float)

private fun pickerLayout(vm: AppViewModel, width: Float, height: Float): PickerLayout {
    val w = vm.write
    val d = vm.design
    val gU = w.geometry(d, WriteTarget.UPPER)
    val gL = w.geometry(d, WriteTarget.LOWER)
    val gH = w.geometry(d, WriteTarget.HORIZONTAL)
    val gF = w.geometry(d, WriteTarget.FU)
    val vH = max(gU.height, gL.height)
    val doorW = max(gH.width - 0.6f, 3.2f)
    val fuBox = gF.width * 0.62f
    val totalW = max(1.25f * 2 + 0.5f + doorW, gH.width + 0.4f)
    val totalH = gH.height + 0.35f + vH + 0.15f
    val u = min(width / totalW, height / totalH)
    val left = (width - totalW * u) / 2f
    val top = (height - totalH * u) / 2f
    val cx = width / 2f
    val rH = RectF(cx - gH.width * u / 2, top, cx + gH.width * u / 2, top + gH.height * u)
    val stripTop = rH.bottom + 0.35f * u
    val rRight = RectF(left + totalW * u - 1.25f * u, stripTop, left + totalW * u, stripTop + gU.height * u)
    val rLeft = RectF(left, stripTop, left + 1.25f * u, stripTop + gL.height * u)
    val door = RectF(rLeft.right + 0.25f * u, stripTop - 0.12f * u, rRight.left - 0.25f * u, top + totalH * u)
    val fuCy = stripTop + min(door.height() * 0.32f, 2.2f * u)
    val rF = RectF(cx - fuBox * u / 2, fuCy - fuBox * u / 2, cx + fuBox * u / 2, fuCy + fuBox * u / 2)
    return PickerLayout(
        mapOf(WriteTarget.HORIZONTAL to rH, WriteTarget.UPPER to rRight, WriteTarget.LOWER to rLeft, WriteTarget.FU to rF),
        door, u,
    )
}

@Composable
fun DoorPicker(vm: AppViewModel, modifier: Modifier) {
    val w = vm.write
    val d = vm.design
    val ctx = LocalContext.current
    val tf = remember(d.font) { CalligraphyFont.typeface(ctx, d.font) }
    @Suppress("UNUSED_VARIABLE") val version = w.inkVersion() // 墨迹变化时重绘
    val selected = w.target
    val glow by animateFloatAsState(1f, tween(300), label = "glow")
    val textPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    // 门、墙、纸是缓存的位图（纸张、字数、尺寸变了才重画），字和墨迹每帧叠上去
    var pickerSize by remember { mutableStateOf(IntSize.Zero) }
    var backdrop by remember { mutableStateOf<Bitmap?>(null) }
    val cU = w.cells(d, WriteTarget.UPPER)
    val cL = w.cells(d, WriteTarget.LOWER)
    val cH = w.cells(d, WriteTarget.HORIZONTAL)
    LaunchedEffect(pickerSize, w.paper, cU, cL, cH, d.horizontalRtl) {
        if (pickerSize.width <= 0 || pickerSize.height <= 0) return@LaunchedEffect
        val pw = pickerSize.width.toFloat()
        val ph = pickerSize.height.toFloat()
        val lay = pickerLayout(vm, pw, ph)
        val geos = WriteTarget.entries.associateWith { w.geometry(d, it) }
        val paper = w.paper
        backdrop = withContext(Dispatchers.Default) {
            Bitmap.createBitmap(pickerSize.width, pickerSize.height, Bitmap.Config.ARGB_8888).also { bmp ->
                val c = AndroidCanvas(bmp)
                DoorScene.drawMiniDoor(
                    c, pw, ph, lay.door,
                    listOf(lay.rects.getValue(WriteTarget.UPPER), lay.rects.getValue(WriteTarget.LOWER)),
                    lay.rects.getValue(WriteTarget.HORIZONTAL), lay.unit,
                )
                for ((t, r) in lay.rects) {
                    val g = geos.getValue(t)
                    SheetPainter.drawPaper(c, g, r.left, r.top, r.width() / g.width, paper, seed = t.ordinal + 1, shadow = true)
                }
            }
        }
    }
    Canvas(
        modifier.onSizeChanged { pickerSize = it }.pointerInput(d, w.cells(d, WriteTarget.UPPER), w.cells(d, WriteTarget.LOWER), w.cells(d, WriteTarget.HORIZONTAL)) {
            detectTapGestures { p ->
                val lay = pickerLayout(vm, size.width.toFloat(), size.height.toFloat())
                // 福字在门上，先判断
                val hit = listOf(WriteTarget.FU, WriteTarget.HORIZONTAL, WriteTarget.UPPER, WriteTarget.LOWER).firstOrNull { t ->
                    val r = lay.rects.getValue(t)
                    val pad = lay.unit * 0.3f
                    p.x in (r.left - pad)..(r.right + pad) && p.y in (r.top - pad)..(r.bottom + pad)
                }
                if (hit != null) w.select(hit)
            }
        },
    ) {
        val lay = pickerLayout(vm, size.width, size.height)
        val u = lay.unit
        val nc = drawContext.canvas.nativeCanvas
        backdrop?.let { if (it.width == size.width.toInt()) nc.drawBitmap(it, 0f, 0f, null) }
        for ((t, r) in lay.rects) {
            val g = w.geometry(d, t)
            val s = r.width() / g.width
            val isSel = t == selected
            if (isSel) {
                val grow = u * 0.16f * glow
                drawRoundRect(
                    Hue.Gold.copy(alpha = 0.45f), Offset(r.left - grow, r.top - grow), Size(r.width() + 2 * grow, r.height() + 2 * grow),
                    CornerRadius(grow), style = Stroke(u * 0.1f),
                )
            }
            if (backdrop == null) SheetPainterCompose.paper(this, r, g, w.paper)
            // 浅浅的联文作参照
            val txt = w.text(d, t)
            textPaint.typeface = tf
            textPaint.color = if (w.paper.red || g.isDiamond) android.graphics.Color.argb(if (w.sheet(t).hasInk) 40 else 120, 20, 16, 12) else android.graphics.Color.argb(if (w.sheet(t).hasInk) 40 else 110, 30, 25, 20)
            for (i in 0 until min(g.n, txt.length)) {
                val cr = g.cell(i)
                textPaint.textSize = cr.width() * s * 0.82f
                val fm = textPaint.fontMetrics
                nc.drawText(txt[i].toString(), r.left + cr.centerX() * s, r.top + cr.centerY() * s - (fm.ascent + fm.descent) / 2, textPaint)
            }
            nc.save()
            if (g.isDiamond) {
                val p = android.graphics.Path().apply {
                    moveTo(r.centerX(), r.top); lineTo(r.right, r.centerY()); lineTo(r.centerX(), r.bottom); lineTo(r.left, r.centerY()); close()
                }
                nc.clipPath(p)
            } else {
                nc.clipRect(r)
            }
            w.sheet(t).drawInk(nc, r.left, r.top, s)
            nc.restore()
            if (isSel && !w.wholeView!! && t != WriteTarget.FU && w.focus < g.n) {
                val cr = g.cell(w.focus)
                drawRect(
                    Hue.Gold, Offset(r.left + cr.left * s, r.top + cr.top * s), Size(cr.width() * s, cr.height() * s),
                    style = Stroke(max(1.5f, u * 0.05f)),
                )
            }
        }
    }
}

/** 小门上的纸只需要颜色与一点光泽，不画纹理，保证绘制轻快。 */
private object SheetPainterCompose {
    fun paper(scope: DrawScope, r: RectF, g: SheetGeometry, style: PaperStyle) = with(scope) {
        val red = style.red || g.isDiamond
        val brush = if (red) Brush.linearGradient(listOf(Color(0xFFD0302A), Color(0xFFA51B17)), Offset(r.left, r.top), Offset(r.right, r.bottom))
        else Brush.linearGradient(listOf(Color(0xFFF7F0DE), Color(0xFFE6D8B9)), Offset(r.left, r.top), Offset(r.right, r.bottom))
        if (g.isDiamond) {
            val half = r.width() / 2f / 1.4142f
            rotate(45f, Offset(r.centerX(), r.centerY())) {
                drawRect(brush, Offset(r.centerX() - half, r.centerY() - half), Size(half * 2, half * 2))
            }
        } else {
            drawRect(Color(0x33000000), Offset(r.left + 2f, r.top + 3f), Size(r.width(), r.height()))
            drawRect(brush, Offset(r.left, r.top), Size(r.width(), r.height()))
            if (style == PaperStyle.SAJIN || style == PaperStyle.MIAOJIN) {
                drawRect(Hue.Gold.copy(alpha = 0.55f), Offset(r.left, r.top), Size(r.width(), r.height()), style = Stroke(max(1f, r.width() * 0.04f)))
            }
        }
    }
}

// ======================================================================= 墨宝面板

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InkPanel(
    vm: AppViewModel,
    ink: Float,
    dipTick: Int,
    n: Int,
    textLen: Int,
    onDip: () -> Unit,
    onInkTone: (InkTone) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onSeal: () -> Unit,
    onSave: () -> Unit,
    onToDoor: () -> Unit,
    onSaveWork: () -> Unit,
    demoPlaying: Boolean,
    onDemo: () -> Unit,
    onTrace: () -> Unit,
    onLearn: () -> Unit,
    compact: Boolean,
    modifier: Modifier,
) {
    val w = vm.write
    val open = w.panelOpen
    Surface(
        modifier = modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.97f),
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Hue.Gold.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            val quick: @Composable () -> Unit = {
                QuickTool(if (demoPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow, if (demoPlaying) "停止示范" else "运笔示范", demoPlaying, onDemo)
                QuickTool(Icons.Outlined.Gesture, "描红", w.traceMode == TraceMode.STROKES, onTrace)
                QuickTool(Icons.Outlined.School, "教我写", false, onLearn)
                QuickTool(null, "钤印", false, onSeal)
                QuickTool(Icons.Outlined.CollectionsBookmark, "存作品", false, onSaveWork)
            }
            // 收起时只留这一行
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(width = 30.dp, height = 52.dp).clip(RoundedCornerShape(8.dp))
                        .clickable { w.panelOpen = !open },
                    contentAlignment = Alignment.Center,
                ) { BrushGlyph(w.brush, MaterialTheme.colorScheme.onSurface, Modifier.size(width = 18.dp, height = 44.dp)) }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { w.panelOpen = !open }) {
                    Text("${w.brush.label} · ${w.inkTone.label}", fontSize = 13.sp, maxLines = 1)
                    Spacer(Modifier.height(5.dp))
                    InkMeter(ink, Modifier.fillMaxWidth().height(7.dp))
                }
                Spacer(Modifier.width(8.dp))
                if (compact) {
                    Spacer(Modifier.width(8.dp))
                    quick()
                }
                Inkstone(ink, dipTick, w.inkTone, onDip, Modifier.size(width = 66.dp, height = 52.dp))
                IconButton(onClick = onUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, "撤销") }
                IconButton(onClick = { w.panelOpen = !open }) {
                    Icon(if (open) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess, if (open) "收起墨宝" else "展开墨宝")
                }
            }
            // 常用的几件事，一直在拇指够得着的地方（横屏手机上并进上面那一行）
            if (!compact) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                quick()
            }
            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(
                    Modifier.heightIn(max = 330.dp).verticalScroll(rememberScrollState()).padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(color = Hue.Gold.copy(alpha = 0.3f))
                    PanelLabel("笔")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrushType.entries.forEach { b -> BrushChip(b, w.brush == b) { w.brush = b } }
                    }
                    TuneSlider("笔锋粗细", w.brushSize, 0.4f..2.2f, { "×" + "%.1f".format(it) }) { w.brushSize = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("落笔、顿笔轻轻震动", fontSize = 13.sp)
                            Text("手写笔读压力、倾斜和方位（设置里能看到这支笔支持哪些、调压感轻重）；手指按快慢、停留，支持的手机还读接触面积", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        androidx.compose.material3.Switch(
                            checked = w.haptics, onCheckedChange = { w.haptics = it },
                            colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Hue.Cinnabar),
                        )
                    }
                    PanelLabel("墨")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        InkTone.entries.forEach { t ->
                            Swatch(t.label, Brush.radialGradient(listOf(Color(t.color).copy(alpha = t.alpha), Color(t.color))), w.inkTone == t) { onInkTone(t) }
                        }
                    }
                    TuneSlider("墨色浓淡", w.inkStrength, 0.35f..1.1f, { if (it < 0.7f) "偏淡" else if (it > 1.02f) "最浓" else "适中" }) { w.inkStrength = it }
                    if (w.target != WriteTarget.FU) {
                        PanelLabel("字数")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val sheet = w.sheet()
                            Stepper(n, 1, 15) { v -> sheet.cellsOverride = v; if (w.focus >= v) w.focus = v - 1 }
                            Spacer(Modifier.width(12.dp))
                            CnChip(if (textLen > 0) "按联文 $textLen 字" else "按联文", sheet.cellsOverride == null) {
                                sheet.cellsOverride = null
                            }
                        }
                        Text("字格按字数自动排布，纸的长短随之变化。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PanelLabel("纸")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PaperStyle.entries.forEach { p -> CnChip(p.label, w.paper == p) { vm.updateDesign { it.copy(paper = p) } } }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GridStyle.entries.forEach { g -> CnChip(g.label, w.grid == g) { w.grid = g } }
                    }
                    PanelLabel("临摹")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TraceMode.entries.forEach { m -> CnChip(m.label, w.traceMode == m) { w.traceMode = m } }
                    }
                    HorizontalDivider(color = Hue.Gold.copy(alpha = 0.3f))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ActionChip("贴到门上", Icons.Outlined.DoorFront, onToDoor)
                        ActionChip("存这张到相册", Icons.Outlined.Download, onSave)
                        ActionChip("清空这张", Icons.Outlined.DeleteSweep, onClear)
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

/** 底部工具条上的一个按钮：图标在上、字在下，整块 56dp 高，好按。 */
@Composable
private fun QuickTool(icon: androidx.compose.ui.graphics.vector.ImageVector?, label: String, on: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.widthIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
            .background(if (on) Hue.Cinnabar.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = if (on) Hue.Cinnabar else MaterialTheme.colorScheme.onSurface)
        else Seal("印", 22.dp)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 12.sp, color = if (on) Hue.Cinnabar else MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun PanelLabel(t: String) {
    Text(t, fontFamily = calligraphy(), fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ActionChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, Hue.Gold.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = Hue.Cinnabar)
            Spacer(Modifier.width(5.dp))
        } else {
            Seal("印", 18.dp)
            Spacer(Modifier.width(5.dp))
        }
        Text(label, fontSize = 13.sp)
    }
}

@Composable
fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { if (value > min) onChange(value - 1) }, enabled = value > min) { Text("－", fontSize = 18.sp) }
        Text("$value", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(30.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        TextButton(onClick = { if (value < max) onChange(value + 1) }, enabled = value < max) { Text("＋", fontSize = 18.sp) }
    }
}

@Composable
private fun Pill(text: String) {
    Text(
        text, color = Color(0xFFF5E6C8), fontSize = 13.sp, fontFamily = calligraphy(),
        modifier = Modifier.background(Color(0xB31C1B19), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xB31C1B19)).padding(3.dp)) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            Text(
                o, fontSize = 13.sp,
                color = if (sel) Color.White else Color(0xFFD9CBB0),
                modifier = Modifier.clip(RoundedCornerShape(13.dp)).background(if (sel) Hue.Cinnabar else Color.Transparent)
                    .clickable { onSelect(i) }.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

/** 墨宝面板里的连续调节：左边名字，中间滑杆，右边当前值；双击名字恢复标准。 */
@Composable
private fun TuneSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, show: (Float) -> String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(64.dp).clickable { onChange(1f) },
        )
        Slider(
            value = value, onValueChange = onChange, valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Hue.Cinnabar, activeTrackColor = Hue.Cinnabar),
        )
        Text(show(value), fontSize = 13.sp, modifier = Modifier.width(44.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
private fun RoundTool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xB31C1B19)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = Hue.Gold)
        Spacer(Modifier.width(3.dp))
        Text(label, fontSize = 13.sp, color = Color(0xFFF5E6C8))
    }
}

@Composable
private fun NavArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.padding(6.dp).size(44.dp).clip(CircleShape)
            .background(Color(if (enabled) 0x991C1B19 else 0x401C1B19))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (enabled) Color.White else Color(0x80FFFFFF)) }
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

/**
 * 画一支毛笔：带竹节的湘妃竹杆、牛角笔斗、顶端挂绳；笔头根部是干净的毫色，
 * 往下渐渐吃墨变黑，笔尖收成锋。狼毫偏棕、兼毫棕白相间、羊毫与斗笔偏白。
 */
@Composable
fun BrushGlyph(b: BrushType, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val headW = w * (0.32f + b.sizeDp / 48f * 0.55f)
        val shaftW = w * 0.2f
        val sx = (w - shaftW) / 2
        // 挂绳
        drawLine(Color(0xFFB0332A), Offset(w / 2, 0f), Offset(w / 2, h * 0.06f), strokeWidth = max(1f, shaftW * 0.25f))
        drawCircle(Color(0xFFB0332A), shaftW * 0.32f, Offset(w / 2, h * 0.02f), style = Stroke(max(1f, shaftW * 0.18f)))
        // 竹杆
        val shaftTop = h * 0.05f
        val shaftBottom = h * 0.56f
        drawRoundRect(
            Brush.horizontalGradient(listOf(Color(0xFF8A6430), Color(0xFFE2C08A), Color(0xFFC79D5C), Color(0xFF7E5A2A)), startX = sx, endX = sx + shaftW),
            Offset(sx, shaftTop), Size(shaftW, shaftBottom - shaftTop), CornerRadius(shaftW / 2),
        )
        // 湘妃竹的斑点
        val spots = listOf(0.12f to 0.3f, 0.27f to 0.7f, 0.41f to 0.4f, 0.48f to 0.62f)
        for ((fy, fx) in spots) drawCircle(Color(0x885A3416), shaftW * 0.16f, Offset(sx + shaftW * fx, h * fy))
        // 竹节
        for (fy in listOf(0.2f, 0.38f)) {
            drawLine(Color(0xAA5A3C18), Offset(sx, h * fy), Offset(sx + shaftW, h * fy), strokeWidth = max(1f, h * 0.012f))
            drawLine(Color(0x66FFF1D0), Offset(sx, h * fy + h * 0.012f), Offset(sx + shaftW, h * fy + h * 0.012f), strokeWidth = max(1f, h * 0.008f))
        }
        // 牛角笔斗
        val ferW = shaftW * 1.35f
        drawRoundRect(
            Brush.horizontalGradient(listOf(Color(0xFF1E1A16), Color(0xFF5A4C40), Color(0xFF1E1A16)), startX = (w - ferW) / 2, endX = (w + ferW) / 2),
            Offset((w - ferW) / 2, shaftBottom - h * 0.01f), Size(ferW, h * 0.09f), CornerRadius(ferW * 0.2f),
        )
        drawLine(color.copy(alpha = 0.35f), Offset((w - ferW) / 2, shaftBottom + h * 0.02f), Offset((w + ferW) / 2, shaftBottom + h * 0.02f), strokeWidth = max(1f, h * 0.008f))
        // 笔头
        val top = shaftBottom + h * 0.075f
        val p = Path().apply {
            moveTo((w - headW) / 2, top)
            lineTo((w + headW) / 2, top)
            cubicTo((w + headW) / 2 + headW * 0.08f, top + (h - top) * 0.45f, w / 2 + headW * 0.12f, h * 0.93f, w / 2, h)
            cubicTo(w / 2 - headW * 0.12f, h * 0.93f, (w - headW) / 2 - headW * 0.08f, top + (h - top) * 0.45f, (w - headW) / 2, top)
            close()
        }
        val hair = when (b) {
            BrushType.XIAO_KAI -> Color(0xFF9A6A3A)
            BrushType.ZHONG_KAI -> Color(0xFFCDB58E)
            else -> Color(0xFFEDE4D2)
        }
        drawPath(p, Brush.verticalGradient(listOf(hair, hair, Color(0xFF3A3530), Color(0xFF0E0C0A)), startY = top, endY = h))
        // 毫丝
        clipPath(p) {
            for (k in 1..5) {
                val fx = (w - headW) / 2 + headW * k / 6f
                drawLine(Color(0x33000000), Offset(fx, top), Offset(w / 2 + (fx - w / 2) * 0.25f, h), strokeWidth = max(0.6f, headW * 0.03f))
            }
            drawLine(Color(0x55FFFFFF), Offset(w / 2 - headW * 0.22f, top), Offset(w / 2 - headW * 0.05f, h * 0.9f), strokeWidth = max(0.6f, headW * 0.05f))
        }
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
    LaunchedEffect(dipTick) {
        if (dipTick > 0) {
            dip.snapTo(0f)
            dip.animateTo(1f, tween(200))
            dip.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDip),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // 端砚：紫褐色石料，带石眼与细小的金星
            val body = Size(w, h * 0.8f)
            val o = Offset(0f, h * 0.16f)
            drawRoundRect(Color(0x55000000), o + Offset(w * 0.02f, h * 0.05f), body, CornerRadius(w * 0.16f))
            drawRoundRect(
                Brush.linearGradient(listOf(Color(0xFF5E4A4A), Color(0xFF3E3132), Color(0xFF2A2122)), start = o, end = o + Offset(w, body.height)),
                o, body, CornerRadius(w * 0.16f),
            )
            for ((fx, fy, fr) in STONE_SPECKS) drawCircle(Color(0x40E8D6B0), w * fr, Offset(w * fx, h * fy))
            drawCircle(Color(0x99B9A46A), w * 0.035f, Offset(w * 0.86f, h * 0.84f))
            drawCircle(Color(0xCC3E3020), w * 0.016f, Offset(w * 0.86f, h * 0.84f))
            // 砚边的高光
            drawRoundRect(Color(0x30FFFFFF), o + Offset(w * 0.04f, h * 0.03f), Size(w * 0.92f, body.height - h * 0.06f), CornerRadius(w * 0.13f), style = Stroke(1.5f))
            // 砚堂：磨墨的平面，被墨打湿后泛光
            val depth = 0.3f + 0.7f * shown
            val poolColor = Color(tone.color)
            val tang = Offset(w * 0.12f, h * 0.42f)
            val tangSize = Size(w * 0.76f, h * 0.44f)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF231B1C), Color(0xFF332829)), startY = tang.y, endY = tang.y + tangSize.height), tang, tangSize, CornerRadius(w * 0.1f))
            drawRoundRect(poolColor.copy(alpha = 0.55f * depth), tang, tangSize, CornerRadius(w * 0.1f))
            // 砚池：上方的弯月形深池，蓄着墨
            drawOval(
                Brush.radialGradient(
                    listOf(poolColor.copy(alpha = depth), poolColor.copy(alpha = depth * 0.9f), Color(0xFF120E0E)),
                    center = Offset(w * 0.5f, h * 0.3f), radius = w * 0.34f,
                ),
                Offset(w * 0.2f, h * 0.21f), Size(w * 0.6f, h * 0.17f),
            )
            drawOval(Color.White.copy(alpha = 0.22f * shown), Offset(w * 0.32f, h * 0.24f), Size(w * 0.16f, h * 0.035f))
            drawOval(Color.White.copy(alpha = 0.1f * shown), Offset(w * 0.24f, h * 0.5f), Size(w * 0.3f, h * 0.05f))
            // 墨锭：斜靠在砚堂上，描金字
            rotate(-24f, Offset(w * 0.18f, h * 0.74f)) {
                drawRoundRect(
                    Brush.horizontalGradient(listOf(Color(0xFF0C0B0A), Color(0xFF34302C), Color(0xFF0C0B0A)), startX = w * 0.06f, endX = w * 0.3f),
                    Offset(w * 0.06f, h * 0.62f), Size(w * 0.42f, h * 0.15f), CornerRadius(w * 0.02f),
                )
                drawLine(Color(0xCCD9AF55), Offset(w * 0.12f, h * 0.695f), Offset(w * 0.38f, h * 0.695f), strokeWidth = max(1f, h * 0.02f))
            }
        }
        Box(
            Modifier
                .size(width = 14.dp, height = 40.dp)
                .graphicsLayer {
                    translationY = (-18f + 18f * dip.value) * density
                    translationX = 18f * density
                    rotationZ = 18f
                },
        ) { BrushGlyph(BrushType.ZHONG_KAI, Color.White, Modifier.fillMaxSize()) }
        Text(
            "蘸墨", fontFamily = calligraphy(), fontSize = 12.sp, color = Hue.Gold,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 2.dp).rotate(-4f),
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

private val STONE_SPECKS = listOf(
    Triple(0.1f, 0.3f, 0.01f), Triple(0.9f, 0.32f, 0.012f), Triple(0.07f, 0.8f, 0.008f), Triple(0.5f, 0.92f, 0.01f),
    Triple(0.72f, 0.9f, 0.007f), Triple(0.94f, 0.6f, 0.009f), Triple(0.3f, 0.2f, 0.006f), Triple(0.66f, 0.2f, 0.008f),
)
