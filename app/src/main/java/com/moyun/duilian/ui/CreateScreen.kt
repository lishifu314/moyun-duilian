package com.moyun.duilian.ui

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moyun.duilian.core.Category
import com.moyun.duilian.core.CheckItem
import com.moyun.duilian.core.Couplet
import com.moyun.duilian.core.PingzeChecker
import com.moyun.duilian.core.PresetCouplets
import com.moyun.duilian.core.Tone
import com.moyun.duilian.core.Zodiac
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.render.CoupletDesign
import com.moyun.duilian.render.CoupletPart
import com.moyun.duilian.render.CoupletRenderer
import com.moyun.duilian.render.DoorScene
import com.moyun.duilian.render.InkStyle
import com.moyun.duilian.render.PaperStyle
import com.moyun.duilian.render.SceneComposer
import com.moyun.duilian.render.SceneTemplate
import com.moyun.duilian.ui.theme.Hue
import com.moyun.duilian.util.ImageExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun CreateScreen(vm: AppViewModel, wide: Boolean) {
    if (wide) {
        Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1.1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                SceneBar(vm)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ScenePreview(vm, Modifier.aspectRatio(SceneComposer.aspect(vm.design.scene), matchHeightConstraintsFirst = true))
                }
                SceneFooter(vm)
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                PageTitle("创作", "选场景、挑对联、配字体，按住门上的对联可以挪位置")
                Editor(vm)
                Spacer(Modifier.height(24.dp))
            }
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            PageTitle("创作", "选场景、挑对联、配字体")
            Box(Modifier.padding(horizontal = 12.dp)) { SceneBar(vm) }
            Spacer(Modifier.height(8.dp))
            ScenePreview(vm, Modifier.padding(horizontal = 12.dp).fillMaxWidth().aspectRatio(SceneComposer.aspect(vm.design.scene)))
            Box(Modifier.padding(horizontal = 12.dp)) { SceneFooter(vm) }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.padding(horizontal = 16.dp)) { Editor(vm) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** 门型选择：双开大门、户门、窗户、素底。 */
@Composable
private fun SceneBar(vm: AppViewModel) {
    val d = vm.design
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SceneTemplate.entries.forEach { t ->
            CnChip(t.label, d.scene == t) { vm.updateDesign { it.copy(scene = t, offsets = emptyMap()) } }
        }
    }
}

/** 预览下方：建议尺寸、复位、相机实景、用我写的字。 */
@Composable
private fun SceneFooter(vm: AppViewModel) {
    val d = vm.design
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (d.scene != SceneTemplate.PLAIN) {
            Text(
                "${d.scene.note}：对联 ${d.scene.stripSize} 厘米，横批 ${d.scene.horizontalSize}，福字 ${d.scene.fuSize}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("按住对联可拖动", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            if (d.offsets.isNotEmpty()) {
                TextButton(onClick = { vm.updateDesign { it.copy(offsets = emptyMap()) } }) {
                    Icon(Icons.Outlined.RestartAlt, null, Modifier.size(18.dp)); HSpace(4.dp); Text("复位")
                }
            }
            TextButton(onClick = { vm.cameraOpen = true }) {
                Icon(Icons.Outlined.CameraAlt, null, Modifier.size(18.dp)); HSpace(4.dp); Text("贴到实景")
            }
        }
        if (vm.write.anyInk) {
            ToggleRow("门上用我在挥毫页写的字", d.useHandwriting) { v -> vm.updateDesign { it.copy(useHandwriting = v) } }
        }
    }
}

/** 场景预设：新春、生肖、乔迁、新婚……点一下就换上。 */
private val PresetScenes = listOf(
    Category.SPRING to "新春",
    Category.ZODIAC to "生肖",
    Category.HOME to "乔迁新居",
    Category.WEDDING to "新婚",
    Category.LONGEVITY to "寿诞",
    Category.BUSINESS to "开业",
    Category.STUDY to "书房",
    Category.GRADUATION to "升学",
    Category.BIRTH to "添丁",
    Category.INSPIRE to "励志",
    Category.FAMOUS to "名联",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetPicker(vm: AppViewModel) {
    var cat by rememberSaveable { mutableStateOf(Category.SPRING) }
    val upcoming = remember {
        val c = Calendar.getInstance()
        Zodiac.forUpcomingSpring(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }
    var animal by rememberSaveable { mutableStateOf(upcoming) }
    var page by remember { mutableIntStateOf(0) }
    val list: List<Couplet> = remember(cat, animal) {
        if (cat == Category.ZODIAC) animal.couplets else PresetCouplets.byCategory(cat)
    }
    val perPage = 4
    val pages = maxOf(1, (list.size + perPage - 1) / perPage)
    val shown = list.drop((page % pages) * perPage).take(perPage)
    val d = vm.design

    PaperCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("场景预设") {
                IconButton(onClick = { list.randomOrNull()?.let { apply(vm, it) } }) { Icon(Icons.Outlined.Casino, "随机一副") }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PresetScenes.forEach { (c, label) -> CnChip(label, cat == c) { cat = c; page = 0 } }
            }
            if (cat == Category.ZODIAC) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Zodiac.entries.forEach { z ->
                        ZodiacChip(z, animal == z, z == upcoming) { animal = z; page = 0 }
                    }
                }
            }
            shown.forEach { c ->
                PresetRow(c, selected = d.upper == c.upper && d.lower == c.lower) { apply(vm, c) }
            }
            if (pages > 1) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${page % pages + 1} / $pages", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { page++ }) { Text("换一批") }
                }
            }
        }
    }
}

private fun apply(vm: AppViewModel, c: Couplet) {
    vm.updateDesign { it.copy(upper = c.upper, lower = c.lower, horizontal = c.horizontal) }
}

@Composable
private fun ZodiacChip(z: Zodiac, selected: Boolean, thisYear: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        Modifier
            .size(40.dp)
            .clip(shape)
            .background(if (selected) Hue.Cinnabar else MaterialTheme.colorScheme.surfaceContainer)
            .border(if (thisYear) 2.dp else 0.dp, if (thisYear) Hue.Gold else Color.Transparent, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(z.animal.toString(), fontFamily = calligraphy(), fontSize = 20.sp, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PresetRow(c: Couplet, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Hue.Cinnabar.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, if (selected) Hue.Cinnabar.copy(alpha = 0.6f) else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(c.upper, fontFamily = calligraphy(), fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(c.lower, fontFamily = calligraphy(), fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (c.horizontal.isNotBlank()) {
            Text(
                c.horizontal,
                fontFamily = calligraphy(),
                fontSize = 14.sp,
                color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Hue.Cinnabar).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Editor(vm: AppViewModel) {
    val d = vm.design
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingSave by remember { mutableStateOf<CoupletPart?>(null) }
    var exportMenu by remember { mutableStateOf(false) }

    fun doSave(part: CoupletPart) {
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                val bmp = exportImage(ctx, vm, part)
                ImageExporter.saveToGallery(ctx, bmp, "duilian_" + part.name.lowercase())
            }
            vm.message = if (ok) "已保存${part.label}到相册「墨韵对联」" else "保存失败"
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val p = pendingSave
        pendingSave = null
        if (granted && p != null) doSave(p) else if (!granted) vm.message = "没有存储权限，无法保存"
    }

    fun save(part: CoupletPart) {
        if (ImageExporter.needsLegacyPermission) {
            pendingSave = part
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else doSave(part)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PresetPicker(vm)

        PaperCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader("联文") {
                    IconButton(onClick = vm::swapLines) { Icon(Icons.Outlined.SwapHoriz, "上下联互换") }
                    IconButton(onClick = { vm.generateAi(upperGiven = d.upper); vm.tab = Tab.INSPIRE }) {
                        Icon(Icons.Outlined.AutoAwesome, "为上联对下联")
                    }
                }
                OutlinedTextField(d.upper, { v -> vm.updateDesign { it.copy(upper = v.take(24)) } }, label = { Text("上联（贴右边）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(d.lower, { v -> vm.updateDesign { it.copy(lower = v.take(24)) } }, label = { Text("下联（贴左边）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(d.horizontal, { v -> vm.updateDesign { it.copy(horizontal = v.take(8)) } }, label = { Text("横批") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ToneRuler(vm)
            }
        }

        PaperCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("字体")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CalligraphyFont.entries.forEach { f ->
                        FontTile(f, d.font == f) { vm.updateDesign { it.copy(font = f) } }
                    }
                }
                SectionHeader("纸张")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperStyle.entries.forEach { p ->
                        Swatch(p.label, paperBrush(p), d.paper == p) {
                            vm.updateDesign {
                                // 宣纸不配泥金，红纸默认配墨
                                it.copy(paper = p, ink = if (!p.red && it.ink == InkStyle.GOLD) InkStyle.BLACK else it.ink)
                            }
                        }
                    }
                }
                SectionHeader("墨色")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InkStyle.entries.forEach { k ->
                        Swatch(k.label, inkBrush(k), d.ink == k) { vm.updateDesign { it.copy(ink = k) } }
                    }
                }
                ToggleRow("福字斗方", d.showFu) { v -> vm.updateDesign { it.copy(showFu = v) } }
                if (d.showFu) ToggleRow("倒贴福字（福到）", d.fuUpsideDown) { v -> vm.updateDesign { it.copy(fuUpsideDown = v) } }
                ToggleRow("横批从右往左（传统）", d.horizontalRtl) { v -> vm.updateDesign { it.copy(horizontalRtl = v) } }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { save(CoupletPart.ALL) }, colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar), modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Download, null, Modifier.size(18.dp)); HSpace(6.dp); Text("存到相册")
            }
            OutlinedButton(onClick = {
                scope.launch {
                    val bmp = withContext(Dispatchers.Default) { exportImage(ctx, vm, CoupletPart.ALL) }
                    ImageExporter.share(ctx, bmp)
                }
            }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)); HSpace(6.dp); Text("分享")
            }
            Box {
                OutlinedButton(onClick = { exportMenu = true }) {
                    Icon(Icons.Outlined.Print, null, Modifier.size(18.dp)); HSpace(6.dp); Text("分条")
                }
                DropdownMenu(exportMenu, { exportMenu = false }) {
                    listOf(CoupletPart.UPPER, CoupletPart.LOWER, CoupletPart.HORIZONTAL, CoupletPart.FU).forEach { part ->
                        DropdownMenuItem(text = { Text("导出${part.label}（打印用）") }, onClick = { exportMenu = false; save(part) })
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { vm.greetingOpen = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.CardGiftcard, null, Modifier.size(18.dp)); HSpace(6.dp); Text("红包·贺卡")
            }
            OutlinedButton(onClick = { vm.saveWork(ctx) }, enabled = !vm.busy, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.CollectionsBookmark, null, Modifier.size(18.dp)); HSpace(6.dp); Text(if (vm.currentWorkId == null) "存入作品集" else "更新作品")
            }
        }
    }
}

/**
 * 导出图片。整幅按门景合成（1800 像素宽）；单条按每格 420 像素出图，约 300dpi 下一格 3.5 厘米，打印够用。
 * 需在后台线程调用。
 */
fun exportImage(ctx: Context, vm: AppViewModel, part: CoupletPart): Bitmap {
    val d = vm.design
    val renderer = CoupletRenderer(CalligraphyFont.typeface(ctx, d.font))
    if (part == CoupletPart.ALL) {
        val w = 1800
        val h = (w / SceneComposer.aspect(d.scene)).toInt()
        val counts = SceneComposer.counts(d, if (d.useHandwriting) vm.write.inkCells(d) else emptyMap())
        val cell = DoorScene.cellPx(d.scene, w.toFloat(), h.toFloat(), counts)
        val hw = if (d.useHandwriting) vm.write.handwriting(d, cell) else emptyMap()
        return SceneComposer.render(renderer, d, hw, w, h).also { hw.values.forEach { it.bitmap.recycle() } }
    }
    val cell = 420f
    val hw = if (d.useHandwriting) vm.write.handwriting(d, cell)[part] else null
    val n = hw?.cells ?: PingzeChecker.clean(d.textOf(part)).length
    return renderer.renderPart(d, part, n, cell, hw?.bitmap).also { hw?.bitmap?.recycle() }
}

/** 平仄标注：每个字下标 ○（平）● （仄）◐（可平可仄），并列出检查结果。 */
@Composable
private fun ToneRuler(vm: AppViewModel) {
    val r = vm.report ?: return
    val d = vm.design
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ToneLine("上", com.moyun.duilian.core.PingzeChecker.clean(d.upper), r.upperTones)
        ToneLine("下", com.moyun.duilian.core.PingzeChecker.clean(d.lower), r.lowerTones)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("格律 ${r.score}", fontWeight = FontWeight.Bold, color = when {
                r.score >= 85 -> Hue.Celadon
                r.score >= 60 -> Color(0xFFB7861F)
                else -> Hue.Cinnabar
            })
            HSpace(8.dp)
            Text("（${vm.toneStandard.label}）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (r.suggestSwap) OutlinedButton(onClick = vm::swapLines) { Text("互换上下联") }
        }
        r.items.filter { it.level != CheckItem.Level.OK }.forEach {
            Text(
                (if (it.level == CheckItem.Level.ERROR) "✕ " else "△ ") + it.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (it.level == CheckItem.Level.ERROR) Hue.Cinnabar else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (r.items.all { it.level == CheckItem.Level.OK }) {
            Text("✓ 字数、上仄下平、节奏点平仄都合规", style = MaterialTheme.typography.bodySmall, color = Hue.Celadon)
        }
    }
}

@Composable
private fun ToneLine(tag: String, text: String, tones: List<Tone>) {
    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        Text(tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HSpace(6.dp)
        text.forEachIndexed { i, c ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(26.dp)) {
                Text(c.toString(), fontFamily = calligraphy(), fontSize = 18.sp)
                val t = tones.getOrNull(i) ?: Tone.UNKNOWN
                Text(
                    when (t) { Tone.PING -> "○"; Tone.ZE -> "●"; Tone.EITHER -> "◐"; Tone.UNKNOWN -> "·" },
                    fontSize = 11.sp,
                    color = if (t == Tone.ZE) Hue.Cinnabar else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FontTile(f: CalligraphyFont, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .width(84.dp)
            .clip(shape)
            .background(if (selected) Hue.Cinnabar else MaterialTheme.colorScheme.surfaceContainer)
            .border(BorderStroke(1.dp, if (selected) Hue.Gold else Color.Transparent), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("春福", fontFamily = calligraphy(f), fontSize = 30.sp, color = if (selected) Color(0xFF1A1510) else MaterialTheme.colorScheme.onSurface)
        Text(f.style, fontSize = 12.sp, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(f.label, fontSize = 10.sp, color = if (selected) Color(0xFFF6D9CF) else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun paperBrush(p: PaperStyle): Brush = when (p) {
    PaperStyle.XUAN -> Brush.linearGradient(listOf(Color(0xFFF6EEDA), Color(0xFFE8DBBD)))
    PaperStyle.SAJIN -> Brush.radialGradient(listOf(Color(0xFFE8C25A), Color(0xFFC62828), Color(0xFFA51D1D)))
    PaperStyle.MIAOJIN -> Brush.linearGradient(listOf(Color(0xFFC62828), Color(0xFFE2B85C), Color(0xFFC62828)))
    PaperStyle.WANNIAN_HONG -> Brush.linearGradient(listOf(Color(0xFFC82A22), Color(0xFFA31816)))
}

private fun inkBrush(k: InkStyle): Brush = when (k) {
    InkStyle.BLACK -> Brush.linearGradient(listOf(Color(0xFF3A3632), Color(0xFF0E0C0A)))
    InkStyle.GOLD -> Brush.linearGradient(listOf(Color(0xFFF8E6A6), Color(0xFFC9973B), Color(0xFFF2D88A)))
    InkStyle.CINNABAR -> Brush.linearGradient(listOf(Color(0xFFD9381E), Color(0xFF9E1B14)))
}

@Composable
fun Swatch(label: String, brush: Brush, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(2.dp)) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(brush)
                .border(if (selected) 3.dp else 1.dp, if (selected) Hue.Gold else Color(0x33000000), CircleShape),
        )
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Hue.Cinnabar))
    }
}
