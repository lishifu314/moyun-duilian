package com.moyun.duilian.ui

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
import androidx.compose.foundation.lazy.grid.items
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

private val genCategories = listOf(Category.SPRING, Category.WEDDING, Category.LONGEVITY, Category.BUSINESS, Category.HOME, Category.STUDY)

@Composable
fun InspireScreen(vm: AppViewModel, wide: Boolean) {
    var presetCat by rememberSaveable { mutableStateOf(Category.SPRING) }
    val presets = PresetCouplets.byCategory(presetCat)
    val full = GridItemSpan(Int.MAX_VALUE)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (wide) 220.dp else 160.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { full }) { PageTitle("墨韵对联", "择一副好联，挥毫迎新岁", Modifier.padding(horizontal = 0.dp)) }

        item(span = { full }) {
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
            item(span = { full }) { SectionHeader("撰得 ${vm.results.size} 副 · 点选即用") }
            items(vm.results, key = { "r" + it.id }) { c -> CoupletCard(c, onClick = { vm.useCouplet(c) }) }
        }

        item(span = { full }) {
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
        items(presets, key = { "p" + it.id }) { c -> CoupletCard(c, onClick = { vm.useCouplet(c) }) }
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
