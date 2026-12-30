package com.moyun.duilian.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 传统色 */
object Hue {
    val Cinnabar = Color(0xFFB3261E)   // 朱砂
    val Vermilion = Color(0xFFD9381E)  // 银朱
    val Gold = Color(0xFFD4A94E)       // 泥金
    val Paper = Color(0xFFF7F1E3)      // 宣纸
    val PaperDeep = Color(0xFFEDE3CC)
    val Ink = Color(0xFF1C1B19)        // 墨
    val InkSoft = Color(0xFF4A4640)
    val Celadon = Color(0xFF6E8B74)    // 青瓷
}

private val Light = lightColorScheme(
    primary = Hue.Cinnabar,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6D9CF),
    onPrimaryContainer = Color(0xFF410001),
    secondary = Color(0xFF8C6D2C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E1B5),
    onSecondaryContainer = Color(0xFF2B1F00),
    tertiary = Hue.Celadon,
    background = Hue.Paper,
    onBackground = Hue.Ink,
    surface = Hue.Paper,
    onSurface = Hue.Ink,
    surfaceVariant = Hue.PaperDeep,
    onSurfaceVariant = Hue.InkSoft,
    surfaceContainer = Color(0xFFF1E8D4),
    surfaceContainerHigh = Color(0xFFEBE0C8),
    surfaceContainerLow = Color(0xFFF4ECDB),
    outline = Color(0xFF9C8F78),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB4A6),
    onPrimary = Color(0xFF690003),
    primaryContainer = Color(0xFF8E1912),
    onPrimaryContainer = Color(0xFFFFDAD3),
    secondary = Hue.Gold,
    onSecondary = Color(0xFF3F2E00),
    secondaryContainer = Color(0xFF5B4300),
    tertiary = Color(0xFFA6C5AB),
    background = Color(0xFF171513),
    onBackground = Color(0xFFEDE3CC),
    surface = Color(0xFF171513),
    onSurface = Color(0xFFEDE3CC),
    surfaceVariant = Color(0xFF2C2925),
    onSurfaceVariant = Color(0xFFCFC4B0),
    surfaceContainer = Color(0xFF221F1C),
    surfaceContainerHigh = Color(0xFF2C2925),
    surfaceContainerLow = Color(0xFF1C1A17),
)

@Composable
fun MoyunTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
