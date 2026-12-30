package com.moyun.duilian.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moyun.duilian.ui.theme.Hue
import com.moyun.duilian.util.WorkInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 作品集：存过的每一幅对联，连同挥毫写的字，点开接着改。 */
@Composable
fun WorksScreen(vm: AppViewModel, wide: Boolean) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { vm.refreshWorks(ctx) }
    var confirmDelete by remember { mutableStateOf<WorkInfo?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            PageTitle("作品", if (vm.works.isEmpty()) "存下的对联都在这里" else "共 ${vm.works.size} 幅，点开接着改", Modifier.weight(1f))
            Button(
                onClick = { vm.newWork(); vm.tab = Tab.CREATE },
                colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar),
                modifier = Modifier.padding(end = 16.dp),
            ) {
                Icon(Icons.Outlined.Add, null); HSpace(4.dp); Text("新作品")
            }
        }
        if (vm.works.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Seal("空", 56.dp)
                    Spacer(Modifier.height(16.dp))
                    Text("还没有作品", fontFamily = calligraphy(), fontSize = 22.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("在「创作」或「挥毫」页点「存入作品集」，就会出现在这里。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (wide) 200.dp else 150.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(vm.works, key = { it.id }) { w ->
                    WorkCard(
                        w,
                        current = w.id == vm.currentWorkId,
                        onOpen = { vm.openWork(ctx, w, Tab.CREATE) },
                        onWrite = { vm.openWork(ctx, w, Tab.WRITE) },
                        onDelete = { confirmDelete = w },
                    )
                }
            }
        }
    }

    confirmDelete?.let { w ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("删除「${w.title}」？") },
            text = { Text("这幅作品和在挥毫页写的字会一起删掉，删除后找不回来。") },
            confirmButton = {
                TextButton(onClick = { vm.deleteWork(ctx, w); confirmDelete = null }) { Text("删除", color = Hue.Cinnabar) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun WorkCard(w: WorkInfo, current: Boolean, onOpen: () -> Unit, onWrite: () -> Unit, onDelete: () -> Unit) {
    val thumb by produceState<ImageBitmap?>(null, w.id, w.time) {
        value = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(w.thumb.absolutePath)?.asImageBitmap() }.getOrNull() }
    }
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    PaperCard(Modifier.clip(shape).clickable(onClick = onOpen)) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(0.86f).clip(RoundedCornerShape(8.dp)).background(Hue.Ink.copy(alpha = 0.08f))) {
                thumb?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                if (current) {
                    Text(
                        "正在编辑",
                        fontSize = 11.sp,
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(4.dp)).background(Hue.Cinnabar).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(w.title, fontFamily = calligraphy(), fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(w.time)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "更多") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("打开到创作") }, leadingIcon = { Icon(Icons.Outlined.ViewColumn, null) }, onClick = { menu = false; onOpen() })
                        DropdownMenuItem(text = { Text("接着挥毫") }, leadingIcon = { Icon(Icons.Outlined.Brush, null) }, onClick = { menu = false; onWrite() })
                        DropdownMenuItem(text = { Text("删除") }, leadingIcon = { Icon(Icons.Outlined.Delete, null) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
        }
    }
}
