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
            PageTitle("设置", "格律标准、AI 撰联与关于")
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
