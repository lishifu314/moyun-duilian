package com.moyun.duilian.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moyun.duilian.core.Couplet
import com.moyun.duilian.ui.theme.Hue
import kotlin.random.Random

/** 一条竖排的红纸小条，带洒金点，用于列表里的缩略展示。 */
@Composable
fun MiniStrip(text: String, font: FontFamily, charSize: Dp = 22.dp, modifier: Modifier = Modifier, vertical: Boolean = true) {
    val shape = RoundedCornerShape(2.dp)
    Box(modifier.clip(shape), contentAlignment = Alignment.Center) {
        val seed = text.hashCode()
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.linearGradient(listOf(Color(0xFFC82A22), Color(0xFFA31816)), Offset.Zero, Offset(size.width, size.height)))
            val r = Random(seed)
            repeat((size.width * size.height / 900f).toInt().coerceIn(6, 80)) {
                drawCircle(
                    Color(0xFFE8C25A).copy(alpha = 0.5f + r.nextFloat() * 0.4f),
                    radius = 0.6.dp.toPx() + r.nextFloat() * 1.4.dp.toPx(),
                    center = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height),
                )
            }
        }
        val pad = charSize * 0.28f
        if (vertical) {
            Column(Modifier.padding(horizontal = pad, vertical = pad * 1.3f), horizontalAlignment = Alignment.CenterHorizontally) {
                for (c in text) {
                    Text(c.toString(), fontFamily = font, fontSize = charSize.value.sp, lineHeight = (charSize.value * 1.08f).sp, color = Color(0xFF15120F), textAlign = TextAlign.Center)
                }
            }
        } else {
            Text(text, fontFamily = font, fontSize = charSize.value.sp, color = Color(0xFF15120F), modifier = Modifier.padding(horizontal = pad * 1.3f, vertical = pad))
        }
    }
}

/** 列表里的一副对联：横批居上，上联在右、下联在左，与贴法一致。 */
@Composable
fun CoupletCard(c: Couplet, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val font = calligraphy()
    val size = if (maxOf(c.upper.length, c.lower.length) > 9) 15.dp else 19.dp
    PaperCard(modifier.clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (c.horizontal.isNotBlank()) {
                // 横批传统自右向左
                MiniStrip(c.horizontal.reversed(), font, 15.dp, vertical = false)
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
                MiniStrip(c.lower, font, size)
                MiniStrip(c.upper, font, size)
            }
            if (c.source.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(c.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun HSpace(w: Dp) = Spacer(Modifier.width(w))
