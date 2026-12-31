package com.moyun.duilian.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.graphics.Color
import com.moyun.duilian.brush.TouchFeel
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moyun.duilian.ai.AiConfig
import com.moyun.duilian.core.ToneStandard
import com.moyun.duilian.util.AppUpdate
import com.moyun.duilian.ui.theme.Hue

@Composable
fun SettingsScreen(vm: AppViewModel) {
    var showAbout by rememberSaveable { mutableStateOf(false) }
    if (showAbout) {
        AboutScreen(vm) { showAbout = false }
        return
    }
    val ctx = LocalContext.current
    val version = remember { AppUpdate.versionName(ctx) }
    var base by remember { mutableStateOf(vm.aiConfig.baseUrl) }
    var key by remember { mutableStateOf(vm.aiConfig.apiKey) }
    var model by remember { mutableStateOf(vm.aiConfig.model) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            PageTitle("设置", "格律标准、AI 撰联、手写笔与关于")
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PaperCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("格律标准")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToneStandard.entries.forEach { s -> CnChip(s.label, vm.toneStandard == s) { vm.setTone(s) } }
                        }
                        Text(
                            "新韵按普通话四声判平仄；古韵把「国、竹、福、节」这类古入声字归为仄声，更合传统楹联。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                PaperCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("AI 撰联（可选）")
                        Text(
                            "填一个兼容 OpenAI 接口的大模型，例如 DeepSeek、通义千问、Kimi、智谱。密钥只保存在本机。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(base, { base = it.trim() }, label = { Text("接口地址") }, placeholder = { Text("https://api.deepseek.com/v1") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                        OutlinedTextField(key, { key = it.trim() }, label = { Text("API Key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(model, { model = it.trim() }, label = { Text("模型名") }, placeholder = { Text("deepseek-chat") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { vm.saveAi(AiConfig(base, key, model)); vm.message = "已保存" },
                            colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar),
                        ) { Text("保存") }
                    }
                }
                PenCard(vm)
                PaperCard(Modifier.fillMaxWidth().clickable { showAbout = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Seal("墨韵", 36.dp)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("关于墨韵对联", fontFamily = calligraphy(), fontSize = 21.sp)
                            Text("版本 $version · 检查更新、下载安装包、字体与版权", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
                    }
                }
            }
        }
    }
}

/** 手写笔：这支笔实际支持什么、压感轻重、防误触、震动。 */
@Composable
private fun PenCard(vm: AppViewModel) {
    val caps = TouchFeel.caps
    PaperCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("手写笔")
            if (!caps.stylus) {
                Text(
                    "还没检测到手写笔。用笔在挥毫页或跟我学写里写几笔，这里就会显示这支笔支持什么。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("检测到：" + caps.name.ifBlank { "手写笔" }, style = MaterialTheme.typography.bodyMedium)
                CapRow("压感", when {
                    caps.pressure -> "支持：按得越重笔画越粗"
                    caps.pressureFlat -> "笔报了压感，但写下来压力一直不变，已改按手指的方式（快慢和停留）算粗细"
                    else -> "还没测出来，多写几笔，轻重换一换"
                }, caps.pressure)
                CapRow("倾斜", if (caps.tilt) "支持：笔身放斜，笔肚贴纸更多（侧锋），笔画变粗" else "没测到：笔竖直和放斜一样", caps.tilt)
                CapRow("方位", if (caps.orientation) "支持：笔杆倒向哪边，笔毫就铺向另一边" else "没测到：侧锋只加粗，不分方向", caps.orientation)
                CapRow("悬停", if (caps.hover) "支持：笔尖离屏幕不远时显示落笔的位置和粗细" else "没测到：笔靠近屏幕时不显示落点", caps.hover)
            }
            Text("压感轻重", style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("轻按就粗", style = MaterialTheme.typography.bodySmall)
                Slider(
                    vm.penCurve, { vm.changePenCurve((it * 20).roundToInt() / 20f) }, valueRange = 0.5f..2f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(thumbColor = Hue.Cinnabar, activeTrackColor = Hue.Cinnabar),
                )
                Text("重按才粗", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "手轻的人往左调，手重的人往右调。调完去挥毫页写一横试试：轻轻一碰应该是细尖，按下去能铺开。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SettingSwitch("用笔写字时，手指和手掌碰到屏幕不出墨", vm.rejectFingers) { vm.changeRejectFingers(it) }
            SettingSwitch("落笔、顿笔轻轻震动", vm.write.haptics) { vm.setHaptics(it) }
        }
    }
}

@Composable
private fun CapRow(label: String, text: String, ok: Boolean) {
    Row {
        Text((if (ok) "✓ " else "· ") + label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.widthIn(min = 64.dp),
            color = if (ok) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SettingSwitch(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Hue.Cinnabar))
    }
}
