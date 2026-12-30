package com.moyun.duilian.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moyun.duilian.ai.AiConfig
import com.moyun.duilian.core.ToneStandard
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.ui.theme.Hue

@Composable
fun SettingsScreen(vm: AppViewModel) {
    var base by remember { mutableStateOf(vm.aiConfig.baseUrl) }
    var key by remember { mutableStateOf(vm.aiConfig.apiKey) }
    var model by remember { mutableStateOf(vm.aiConfig.model) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            PageTitle("设置", "格律标准、AI 撰联与字体说明")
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
                PaperCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader("字体与版权")
                        CalligraphyFont.entries.forEach { f ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(f.label, fontFamily = calligraphy(f), fontSize = 22.sp, modifier = Modifier.weight(1f))
                                Text("${f.style} · ${f.credit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            "以上字体均以 SIL Open Font License 1.1 授权，可免费商用与分发。笔顺数据来自 hanzi-writer-data（Arphic Public License，许可证见 assets/strokes）。预设名联均为古人作品或民间流传的公有领域联句。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
