package com.moyun.duilian.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moyun.duilian.ui.theme.Hue

private fun Tab.icon(): ImageVector = when (this) {
    Tab.INSPIRE -> Icons.Outlined.AutoAwesome
    Tab.CREATE -> Icons.Outlined.ViewColumn
    Tab.WRITE -> Icons.Outlined.Brush
    Tab.WORKS -> Icons.Outlined.CollectionsBookmark
    Tab.SETTINGS -> Icons.Outlined.Settings
}

/** 宽度 ≥ 600dp（平板、折叠屏展开、横屏）时用侧边导航，内容左右分栏。 */
@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.message = null
        }
    }
    if (vm.cameraOpen) CameraScreen(vm) { vm.cameraOpen = false }
    if (vm.greetingOpen) GreetingDialog(vm) { vm.greetingOpen = false }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val tall = maxHeight >= 480.dp
        PaperBackground {
            if (wide) {
                Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbar) }) { pad ->
                    Row(Modifier.padding(pad).fillMaxSize()) {
                        if (!(vm.tab == Tab.WRITE && vm.focusWrite)) NavigationRail(containerColor = Color.Transparent, modifier = Modifier.fillMaxHeight()) {
                            // 横屏手机高度不够时不放印章，免得最下面的导航被挤出去
                            if (tall) {
                                Spacer(Modifier.height(12.dp))
                                Seal("墨韵", 44.dp)
                                Spacer(Modifier.height(24.dp))
                            }
                            Tab.entries.forEach { t ->
                                NavigationRailItem(
                                    selected = vm.tab == t,
                                    onClick = { vm.tab = t },
                                    icon = { Icon(t.icon(), null) },
                                    label = { Text(t.label, fontFamily = calligraphy(), fontSize = 16.sp) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        indicatorColor = Hue.Cinnabar,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight()) { Content(vm, wide = true) }
                    }
                }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        if (!(vm.tab == Tab.WRITE && vm.focusWrite)) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Tab.entries.forEach { t ->
                                NavigationBarItem(
                                    selected = vm.tab == t,
                                    onClick = { vm.tab = t },
                                    icon = { Icon(t.icon(), null) },
                                    label = { Text(t.label, fontFamily = calligraphy(), fontSize = 15.sp) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        indicatorColor = Hue.Cinnabar,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                        }
                    },
                ) { pad ->
                    Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) { Content(vm, wide = false) }
                }
            }
        }
        if (vm.learnOpen) LearnScreen(vm) { vm.learnOpen = false }
    }
}

@Composable
private fun Content(vm: AppViewModel, wide: Boolean) {
    AnimatedContent(vm.tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { t ->
        when (t) {
            Tab.INSPIRE -> InspireScreen(vm, wide)
            Tab.CREATE -> CreateScreen(vm, wide)
            Tab.WRITE -> WriteScreen(vm, wide)
            Tab.WORKS -> WorksScreen(vm, wide)
            Tab.SETTINGS -> SettingsScreen(vm)
        }
    }
}
