package com.moyun.duilian.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.ui.theme.Hue
import kotlin.random.Random

@Composable
fun calligraphy(font: CalligraphyFont = CalligraphyFont.KAI): FontFamily {
    val ctx = LocalContext.current
    return remember(font) { CalligraphyFont.family(ctx, font) }
}

/** 宣纸底：暖色渐变 + 细纤维，四角淡淡的祥云纹。 */
@Composable
fun PaperBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val bg = MaterialTheme.colorScheme.background
    val dark = bg.red < 0.5f
    Box(modifier.fillMaxSize().background(bg)) {
        val fibers = remember {
            val r = Random(7)
            List(420) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat() * 6.28f, 0.004f + r.nextFloat() * 0.012f) }
        }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(
                    if (dark) listOf(Color(0xFF1B1916), Color(0xFF14120F)) else listOf(Color(0xFFF9F4E8), Color(0xFFF1E6CF)),
                ),
            )
            val c = if (dark) Color(0x0FFFE9C0) else Color(0x14806030)
            for (f in fibers) {
                val x = f[0] * size.width
                val y = f[1] * size.height
                val l = f[3] * size.minDimension
                drawLine(c, Offset(x, y), Offset(x + kotlin.math.cos(f[2]) * l, y + kotlin.math.sin(f[2]) * l), strokeWidth = 1.2f)
            }
            val cloud = if (dark) Color(0x22D4A94E) else Color(0x26B3261E)
            drawCloud(Offset(size.width - 18.dp.toPx(), 70.dp.toPx()), 46.dp.toPx(), cloud)
            drawCloud(Offset(28.dp.toPx(), size.height - 40.dp.toPx()), 36.dp.toPx(), cloud)
        }
        content()
    }
}

/** 祥云：三个相连的卷云头加一条云尾。 */
fun DrawScope.drawCloud(center: Offset, r: Float, color: Color) {
    val st = Stroke(width = r * 0.08f)
    val p = Path()
    fun curl(cx: Float, cy: Float, rr: Float) {
        drawArc(color, 180f, 270f, false, Offset(cx - rr, cy - rr), androidx.compose.ui.geometry.Size(rr * 2, rr * 2), style = st)
        drawArc(color, 90f, 270f, false, Offset(cx - rr * 0.5f, cy - rr * 0.5f), androidx.compose.ui.geometry.Size(rr, rr), style = st)
    }
    curl(center.x - r * 0.7f, center.y, r * 0.45f)
    curl(center.x, center.y - r * 0.25f, r * 0.55f)
    curl(center.x + r * 0.75f, center.y, r * 0.42f)
    p.moveTo(center.x - r * 1.4f, center.y + r * 0.45f)
    p.cubicTo(center.x - r * 0.5f, center.y + r * 0.6f, center.x + r * 0.5f, center.y + r * 0.3f, center.x + r * 1.5f, center.y + r * 0.5f)
    drawPath(p, color, style = st)
}

/** 朱文方印 */
@Composable
fun Seal(text: String, size: Dp = 34.dp, modifier: Modifier = Modifier) {
    val font = calligraphy(CalligraphyFont.SONG)
    Box(
        modifier
            .size(size)
            .rotate(-3f)
            .background(Hue.Cinnabar, RoundedCornerShape(3.dp))
            .border(1.5.dp, Color(0x55F7F1E3), RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (text.length <= 1) {
            Text(text, color = Hue.Paper, fontFamily = font, fontSize = (size.value * 0.62f).sp)
        } else {
            Row(horizontalArrangement = Arrangement.Center) {
                // 印文竖排，从右列读起
                val chars = text.take(4)
                val right = chars.take(2)
                val left = chars.drop(2)
                if (left.isNotEmpty()) SealColumn(left, size, font)
                SealColumn(right, size, font)
            }
        }
    }
}

@Composable
private fun SealColumn(s: String, size: Dp, font: FontFamily) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        for (c in s) Text(c.toString(), color = Hue.Paper, fontFamily = font, fontSize = (size.value * 0.36f).sp, lineHeight = (size.value * 0.4f).sp)
    }
}

/** 页面标题：书法字 + 印章 */
@Composable
fun PageTitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = calligraphy(), fontSize = 34.sp, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Seal("墨韵", 40.dp)
    }
}

/** 小节标题：左侧一道朱红竖线 */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(18.dp).background(Hue.Cinnabar, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(8.dp))
        Text(text, fontFamily = calligraphy(), fontSize = 21.sp, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground)
        trailing?.invoke()
    }
}

/** 纸笺卡片：浅底 + 泥金细边 */
@Composable
fun PaperCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    Surface(
        modifier = modifier.border(0.8.dp, Hue.Gold.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
        shape = RoundedCornerShape(10.dp),
        color = if (dark) Color(0xFF221F1B) else Color(0xFFFBF7EE),
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
    ) {
        Box(Modifier.padding(14.dp)) { content() }
    }
}
