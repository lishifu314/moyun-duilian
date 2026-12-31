package com.moyun.duilian.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.moyun.duilian.core.Category
import com.moyun.duilian.core.PresetCouplets
import com.moyun.duilian.ui.theme.Hue

private val genCategories = Category.entries.filter { it != Category.FAMOUS }

@Composable
fun InspireScreen(vm: AppViewModel, wide: Boolean) {
    var presetCat by rememberSaveable { mutableStateOf(Category.SPRING) }
    val presets = PresetCouplets.byCategory(presetCat)

    // 整行条目用 maxLineSpan：0.6 以前写成 GridItemSpan(Int.MAX_VALUE)，跨度相加溢出，整页一个条目都排不出来（灵感页空白）
    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (wide) 220.dp else 160.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { PageTitle("墨韵对联", "择一副好联，挥毫迎新岁", Modifier.padding(horizontal = 0.dp)) }

        // 今日一联：按日期从全部名联里取一副，打开就有东西可写
        item(span = { GridItemSpan(maxLineSpan) }) {
            val today = remember { java.time.LocalDate.now().toEpochDay() }
            val pick = remember(today) { PresetCouplets.all.let { it[Math.floorMod(today * 37 + 11, it.size.toLong()).toInt()] } }
            PaperCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("今日一联")
                    CoupletPreview(pick)
                    UseRow(pick, vm)
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            PaperCard(Modifier.fillMaxWidth().clickable { vm.openLearn() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.School, null, tint = Hue.Cinnabar, modifier = Modifier.size(30.dp))
                    HSpace(12.dp)
                    Column(Modifier.weight(1f)) {
                        Text("不会写毛笔字？跟我学写", fontFamily = calligraphy(), fontSize = 20.sp)
                        Text("从横竖撇捺学起，红笔带着一笔一笔写，每写完一笔都告诉你哪里写偏了。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Outlined.ChevronRight, null)
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            PaperCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("智能撰联")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        genCategories.forEach { cat ->
                            CnChip(cat.label, vm.genCategory == cat) { vm.genCategory = cat }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            vm.genKeywords, { vm.genKeywords = it.take(12) },
                            label = { Text("想写进去的字") }, placeholder = { Text("如：梅 安 康") },
                            singleLine = true, modifier = Modifier.weight(1.4f),
                        )
                        OutlinedTextField(
                            vm.genAcrostic, { vm.genAcrostic = it.take(2) },
                            label = { Text("藏头") }, placeholder = { Text("两个字") },
                            singleLine = true, modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = vm::generateOffline,
                            colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar),
                            enabled = !vm.generating,
                        ) {
                            Icon(Icons.Outlined.Casino, null, Modifier.size(18.dp)); HSpace(6.dp); Text("离线撰联")
                        }
                        OutlinedButton(onClick = { vm.generateAi() }, enabled = !vm.generating) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp)); HSpace(6.dp); Text("AI 撰联")
                        }
                        if (vm.generating) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                    Text(
                        if (vm.aiConfig.ready) "AI 撰联使用你在设置里接入的模型；离线撰联无需联网，结果都已过格律检查。"
                        else "离线撰联无需联网，结果都已过格律检查；在设置里接入大模型后可用 AI 撰联和自由藏头。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (vm.results.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionHeader("撰得 ${vm.results.size} 副") {
                    TextButton(onClick = vm::generateOffline, enabled = !vm.generating) { Text("换一批") }
                }
            }
            itemsIndexed(vm.results, key = { i, c -> "r$i" + c.id }) { _, c -> ActionCard(c, vm) }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "选好主题，点「离线撰联」马上撰出 6 副；也可以直接在下面的名联里挑。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Spacer(Modifier.height(6.dp))
                SectionHeader("名联雅集")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Category.entries.forEach { cat ->
                        if (PresetCouplets.byCategory(cat).isNotEmpty()) CnChip(cat.label, presetCat == cat) { presetCat = cat }
                    }
                }
            }
        }
        if (presets.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { Text("这一类暂时没有收录名联", style = MaterialTheme.typography.bodyMedium) }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("共 ${presets.size} 副，点联文去创作页排版，点「挥毫」直接去写。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            itemsIndexed(presets, key = { i, c -> "p$i" + c.id }) { _, c -> ActionCard(c, vm) }
        }
    }
}

/** 一副联 + 去创作 / 去挥毫两个按钮。 */
@Composable
private fun ActionCard(c: com.moyun.duilian.core.Couplet, vm: AppViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CoupletCard(c, onClick = { vm.useCouplet(c) })
        UseRow(c, vm)
    }
}

@Composable
private fun UseRow(c: com.moyun.duilian.core.Couplet, vm: AppViewModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        TextButton(onClick = { vm.useCouplet(c, Tab.CREATE) }) { Text("排版") }
        TextButton(onClick = { vm.useCouplet(c, Tab.WRITE) }) { Text("挥毫") }
    }
}

/** 今日一联的大字预览。 */
@Composable
private fun CoupletPreview(c: com.moyun.duilian.core.Couplet) {
    val font = calligraphy()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (c.horizontal.isNotBlank()) Text(c.horizontal, fontFamily = font, fontSize = 22.sp, color = Hue.Cinnabar)
        Text(c.upper, fontFamily = font, fontSize = 24.sp, textAlign = TextAlign.Center)
        Text(c.lower, fontFamily = font, fontSize = 24.sp, textAlign = TextAlign.Center)
        if (c.source.isNotBlank()) Text(c.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun CnChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Hue.Cinnabar,
            selectedLabelColor = Color.White,
        ),
    )
}
