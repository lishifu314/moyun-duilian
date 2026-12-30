package com.moyun.duilian.ui

import android.Manifest
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moyun.duilian.core.Zodiac
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.render.CoupletRenderer
import com.moyun.duilian.render.Greeting
import com.moyun.duilian.render.GreetingKind
import com.moyun.duilian.render.GreetingRenderer
import com.moyun.duilian.util.ImageExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private val WishPresets = listOf(
    "新春快乐，万事如意！",
    "阖家欢乐，岁岁平安。",
    "身体健康，前程似锦。",
    "财源广进，生意兴隆。",
    "福满新居，安居乐业。",
    "新婚快乐，百年好合。",
    "福如东海，寿比南山。",
    "金榜题名，前程万里。",
)

/** 用当前对联做红包封面或贺卡：填称呼、祝福语、落款，存到相册或直接分享。 */
@Composable
fun GreetingDialog(vm: AppViewModel, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            GreetingContent(vm, onClose)
        }
    }
}

@Composable
private fun GreetingContent(vm: AppViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val d = vm.design
    val upcoming = remember {
        val c = Calendar.getInstance()
        Zodiac.forUpcomingSpring(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }
    var g by remember { mutableStateOf(Greeting(zodiac = upcoming)) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pendingSave by remember { mutableStateOf(false) }

    fun render(): Bitmap = GreetingRenderer.render(
        CoupletRenderer(CalligraphyFont.typeface(ctx, d.font)),
        CalligraphyFont.typeface(ctx, CalligraphyFont.KAI),
        CalligraphyFont.typeface(ctx, CalligraphyFont.SONG),
        d,
        g,
    )

    LaunchedEffect(g, d) {
        delay(150)
        preview = withContext(Dispatchers.Default) { render() }
    }

    fun doSave() {
        scope.launch {
            val ok = withContext(Dispatchers.Default) { ImageExporter.saveToGallery(ctx, render(), "duilian_" + g.kind.name.lowercase()) }
            vm.message = if (ok) "${g.kind.label}已存到相册「墨韵对联」" else "保存失败"
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok && pendingSave) doSave() else if (!ok) vm.message = "没有存储权限，无法保存"
        pendingSave = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PageTitle("红包·贺卡", "用这副对联做红包封面或贺卡", Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.padding(end = 8.dp)) { Icon(Icons.Outlined.Close, "关闭") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GreetingKind.entries.forEach { k -> CnChip(k.label, g.kind == k) { g = g.copy(kind = k) } }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            val ratio = g.kind.w.toFloat() / g.kind.h
            Box(
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(if (ratio < 1f) 0.72f else 1f)
                    .aspectRatio(ratio)
                    .shadow(6.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val b = preview
                if (b != null && b.width == g.kind.w) Image(b.asImageBitmap(), g.kind.label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                else CircularProgressIndicator()
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PaperCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("生肖")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Zodiac.entries.forEach { z -> CnChip(z.animal.toString() + if (z == upcoming) "（来年）" else "", g.zodiac == z) { g = g.copy(zodiac = z) } }
                    }
                    OutlinedTextField(g.to, { g = g.copy(to = it.take(16)) }, label = { Text("称呼，比如：亲爱的爸妈") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(g.wish, { g = g.copy(wish = it.take(80)) }, label = { Text("祝福语") }, minLines = 2, modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WishPresets.forEach { w -> CnChip(w, g.wish == w) { g = g.copy(wish = w) } }
                    }
                    OutlinedTextField(g.from, { g = g.copy(from = it.take(12)) }, label = { Text("落款，会刻成印章") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (ImageExporter.needsLegacyPermission) {
                            pendingSave = true
                            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else doSave()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = com.moyun.duilian.ui.theme.Hue.Cinnabar),
                    modifier = Modifier.weight(1f),
                ) { Icon(Icons.Outlined.Download, null, Modifier.size(18.dp)); HSpace(6.dp); Text("存到相册") }
                OutlinedButton(onClick = {
                    scope.launch {
                        val b = withContext(Dispatchers.Default) { render() }
                        ImageExporter.share(ctx, b, "duilian_" + g.kind.name.lowercase())
                    }
                }, modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)); HSpace(6.dp); Text("分享") }
            }
            if (g.kind == GreetingKind.ENVELOPE) {
                Text(
                    "按微信红包封面的尺寸（957×1278）出图。要做成真正的微信红包封面，需要自己在微信红包封面开放平台上传并通过审核。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
