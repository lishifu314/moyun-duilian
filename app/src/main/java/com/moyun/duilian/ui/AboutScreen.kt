package com.moyun.duilian.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.ui.theme.Hue
import com.moyun.duilian.util.AppUpdate
import kotlinx.coroutines.launch

private val FEATURES = listOf(
    "撰联" to "按主题、字数自动生成，平仄检查，可接大模型",
    "名联" to "新春、乔迁、寿诞、婚庆、开业等预设联句",
    "创作" to "多种书法字体、洒金万年红纸、门景预览、实景相机",
    "挥毫" to "蘸墨提按的毛笔手写，浓淡朱砂泥金，笔顺临写",
    "作品" to "作品集保存，导出图片、红包封面与贺卡",
)

@Composable
fun AboutScreen(vm: AppViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = remember { AppUpdate.versionName(ctx) }
    var checking by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<AppUpdate.Result?>(null) }

    fun open(url: String) { if (!AppUpdate.openUrl(ctx, url)) vm.message = "没有可以打开网页的浏览器" }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回") }
                Text("关于", fontFamily = calligraphy(), fontSize = 22.sp)
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Seal("墨韵", 76.dp)
                Spacer(Modifier.height(12.dp))
                Text("墨韵对联", fontFamily = calligraphy(), fontSize = 40.sp, color = MaterialTheme.colorScheme.onBackground)
                Text("版本 $version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(
                    "一纸红笺，半池墨韵。撰联、挥毫、贴门，都在掌中。",
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PaperCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("更新与下载")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                enabled = !checking,
                                onClick = {
                                    checking = true
                                    scope.launch { result = AppUpdate.check(ctx); checking = false }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar),
                            ) { Text(if (checking) "正在检查…" else "检查更新") }
                            if (checking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                        when (val r = result) {
                            is AppUpdate.Result.Newer -> {
                                Text("有新版本 ${r.release.tag}（当前 $version）", color = Hue.Cinnabar, style = MaterialTheme.typography.bodyMedium)
                                if (r.release.notes.isNotBlank()) {
                                    Text(r.release.notes.take(600), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = { open(r.release.apkUrl ?: r.release.page) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar),
                                ) { Text("下载新版安装包") }
                                Text("下载完成后点开安装包即可覆盖安装，作品不会丢。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            is AppUpdate.Result.UpToDate -> Text("已经是最新版（${r.release.tag}）", style = MaterialTheme.typography.bodyMedium)
                            AppUpdate.Result.NoRelease -> Text(
                                "发布页暂时没有可下载的版本，可以打开项目主页看看。",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            is AppUpdate.Result.Failed -> Text("检查失败：${r.reason}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            null -> {}
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { open(AppUpdate.RELEASES_URL) }) { Text("发布页") }
                            OutlinedButton(
                                enabled = !sharing,
                                onClick = {
                                    sharing = true
                                    scope.launch {
                                        runCatching { AppUpdate.shareApk(ctx) }.onFailure { vm.message = "安装包导出失败" }
                                        sharing = false
                                    }
                                },
                            ) { Text(if (sharing) "正在准备…" else "把安装包发给朋友") }
                        }
                        Text(
                            "“把安装包发给朋友”会把这台设备上装的这一版直接分享出去，不用联网下载。",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                PaperCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader("能做什么")
                        FEATURES.forEach { (k, v) ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text(k, fontFamily = calligraphy(), fontSize = 18.sp, color = Hue.Cinnabar, modifier = Modifier.widthIn(min = 48.dp))
                                Text(v, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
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
                            "以上字体均以 SIL Open Font License 1.1 授权，可免费商用与分发。笔顺数据来自 hanzi-writer-data（Arphic Public License，许可证见 assets/strokes）。预设名联均为古人作品或民间流传的公有领域联句。应用图标的「联」字取自马善政楷书字形。运笔讲解参考永字八法、欧阳询《八诀》（据《历代书法论文选》）和欧、颜、柳三家楷书的常见讲法；示范字形是文鼎 PL 楷体，不是名家碑帖原字。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                PaperCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionHeader("项目")
                        Text("开源仓库：${AppUpdate.REPO}", style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { open(AppUpdate.REPO_URL) }) { Text("打开项目主页") }
                        Text("采用安卓原生 Kotlin 与 Jetpack Compose 编写。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
