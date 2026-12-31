package com.moyun.duilian.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.moyun.duilian.brush.PracticeView
import com.moyun.duilian.brush.StrokeData
import com.moyun.duilian.core.Bihua
import com.moyun.duilian.core.Note
import com.moyun.duilian.core.Stage
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.moyun.duilian.brush.StrokeOrder
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.ui.theme.Hue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 一课：标题、要领、练习字。 */
data class Lesson(val title: String, val intro: String, val chars: String)

object Lessons {
    val basics = listOf(
        Lesson(
            "运笔三步",
            "毛笔字的每一笔都分三段：起笔、行笔、收笔。起笔要「入锋」：横、竖多用藏锋，笔尖先往反方向逆入，再折回来一顿；" +
                "点、捺多用露锋，笔尖顺势轻轻落下。行笔讲「中锋」和「提按」：笔杆竖直，笔尖走在笔画中间，按下去笔画粗，提起来笔画细，" +
                "一笔里有轻有重、有快有慢。收笔要「收锋」：横、竖到头顿一下再回锋，撇、提、悬针边走边提，把锋送出去成尖。\n" +
                "屏幕上的笔也是这样：手写笔按得越重越粗，笔身放斜会更粗（侧锋）；用手指时，停住不动笔会慢慢压开，走得快就变细。" +
                "每一笔先看示范：上方字幕写着这一段怎么用笔，下方曲线是按下的深浅。",
            "一二三",
        ),
        Lesson("横与竖", "横要平中带一点向右上斜，竖要直。两笔都是先向反方向轻轻一顶再落笔（藏锋），收笔停一停再收回。", "十王土干"),
        Lesson("撇与捺", "撇向左下，越写越轻，最后出尖；捺向右下，越写越重，到捺脚处一顿再平着提出。撇捺要左右舒展、互相呼应。", "人八大天"),
        Lesson("点、提、钩", "点像石块落地，短而有力；提要快，向右上挑出；钩要先停一下蓄力再踢出去。", "小心水江"),
        Lesson("折与框", "折到转角先提笔，再向下按，转角要方。写「口」这类框，先写左竖，再写横折，最后封口的横。", "口日田中"),
        Lesson("永字八法", "「永」一个字里有点、横、竖、钩、提、撇、短撇、捺，练好它八种基本笔画就都练到了。", "永"),
        Lesson("春联常用字", "过年写春联最常用的几个字，熟了之后写整副对联就顺手了。", "福春安康吉祥如意"),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnScreen(vm: AppViewModel, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val ctx = LocalContext.current
    val design = vm.design
    val own = (design.upper + design.lower + design.horizontal).filter { !it.isWhitespace() }.toList().distinct().joinToString("")
    val lessons = remember(own) {
        Lessons.basics + if (own.isNotEmpty()) listOf(Lesson("写自己的对联", "把你正在写的这副对联里的字逐个练一遍。", own)) else emptyList()
    }
    var lessonIdx by rememberSaveable { mutableIntStateOf(if (vm.learnChar != null) lessons.lastIndex else 0) }
    val lesson = lessons[lessonIdx.coerceIn(0, lessons.lastIndex)]
    var charIdx by rememberSaveable(lessonIdx) {
        mutableIntStateOf(vm.learnChar?.let { c -> lesson.chars.indexOf(c).takeIf { it >= 0 } } ?: 0)
    }
    val ch = lesson.chars[charIdx.coerceIn(0, lesson.chars.lastIndex)]

    var data by remember { mutableStateOf<Map<Char, StrokeData>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(lesson.chars, retry) {
        loading = true
        val m = withContext(Dispatchers.IO) { StrokeOrder.load(ctx, lesson.chars.toSet()) }
        data = data + m
        error = StrokeOrder.lastError
        loading = false
    }

    var stepText by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var kind by remember { mutableStateOf<Bihua?>(null) }
    var stage by remember { mutableStateOf<Stage?>(null) }
    var technique by remember { mutableStateOf<Pair<Bihua, List<Note>>?>(null) }
    var charDone by remember { mutableStateOf(false) }
    var autoDemo by rememberSaveable { mutableStateOf(true) }
    val setKind: (Bihua) -> Unit = { kind = it }
    val setStage: (Stage) -> Unit = { stage = it }
    var view by remember { mutableStateOf<PracticeView?>(null) }
    val tf = remember { CalligraphyFont.typeface(ctx, CalligraphyFont.KAI) }
    val sd = data[ch]

    LaunchedEffect(ch, sd, view) {
        val v = view ?: return@LaunchedEffect
        feedback = null
        technique = null
        charDone = false
        stage = null
        v.setChar(ch, sd)
        if (sd == null) stepText = if (loading) "正在读取笔顺…" else "「$ch」不在笔顺库里，照着范字写"
        else v.playCurrent()
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val wide = maxWidth >= 720.dp
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") }
                    Text("跟我学写", fontFamily = calligraphy(), fontSize = 26.sp, modifier = Modifier.weight(1f))
                    Seal("学", 32.dp)
                    Spacer(Modifier.width(12.dp))
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lessons.forEachIndexed { i, l -> CnChip("${i + 1}·${l.title}", i == lessonIdx) { lessonIdx = i; charIdx = 0 } }
                }

                val board: @Composable (Modifier) -> Unit = { m ->
                    Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (charIdx > 0) charIdx-- }, enabled = charIdx > 0) { Icon(Icons.Outlined.ChevronLeft, "上一个字") }
                            Text("${charIdx + 1} / ${lesson.chars.length}", style = MaterialTheme.typography.labelLarge)
                            IconButton(onClick = { if (charIdx < lesson.chars.lastIndex) charIdx++ }, enabled = charIdx < lesson.chars.lastIndex) {
                                Icon(Icons.Outlined.ChevronRight, "下一个字")
                            }
                        }
                        Box(Modifier.widthIn(max = 520.dp).fillMaxWidth().aspectRatio(1f)) {
                            AndroidView(
                                factory = { c ->
                                    PracticeView(c).also { v ->
                                        v.fallbackTypeface = tf
                                        v.listener = object : PracticeView.Listener {
                                            override fun onStep(index: Int, total: Int, kind: Bihua) {
                                                stepText = "第 ${index + 1} 笔（共 $total 笔）：${kind.label}，永字八法里叫「${kind.fa}」"
                                                setKind(kind)
                                                stage = null
                                                charDone = false
                                            }
                                            override fun onFeedback(text: String, good: Boolean) { feedback = text to good }
                                            override fun onTechnique(kind: Bihua, notes: List<Note>) { technique = kind to notes }
                                            override fun onStage(stage: Stage, kind: Bihua) { setStage(stage) }
                                            override fun onCharDone(goodStrokes: Int, total: Int) {
                                                val ch = v.data?.char ?: ' '
                                                charDone = true
                                                stage = null
                                                stepText = if (goodStrokes == total) "「$ch」写完了，每一笔的位置都到位！"
                                                else "「$ch」写完了，$total 笔里 $goodStrokes 笔位置到位。可以点「从头写」再练一遍。"
                                            }
                                        }
                                        view = v
                                    }
                                },
                                update = { v ->
                                    v.brush = vm.write.brush
                                    v.inkTone = vm.write.inkTone.takeIf { it.name != "GOLD" } ?: com.moyun.duilian.brush.InkTone.THICK
                                    v.brushSize = vm.write.brushSize
                                    v.inkStrength = vm.write.inkStrength
                                    v.hapticsOn = vm.write.haptics
                                    v.autoDemo = autoDemo
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                        ) {
                            if (charDone && charIdx < lesson.chars.lastIndex) {
                                Button(onClick = { charIdx++ }, colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar)) {
                                    Text("写下一个字「${lesson.chars[charIdx + 1]}」"); HSpace(4.dp); Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp))
                                }
                            } else {
                                Button(onClick = { view?.playCurrent() }, colors = ButtonDefaults.buttonColors(containerColor = Hue.Cinnabar), enabled = sd != null && !charDone) {
                                    Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp)); HSpace(4.dp); Text("看这一笔")
                                }
                            }
                            OutlinedButton(onClick = { view?.playAll() }, enabled = sd != null) {
                                Icon(Icons.Outlined.AutoStories, null, Modifier.size(18.dp)); HSpace(4.dp); Text("看整字")
                            }
                            OutlinedButton(onClick = { if (view?.undo() == true) { feedback = null; technique = null; charDone = false } }) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, null, Modifier.size(18.dp)); HSpace(4.dp); Text("重写上一笔")
                            }
                            OutlinedButton(onClick = { view?.reset(); feedback = null; technique = null; charDone = false }) {
                                Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp)); HSpace(4.dp); Text("从头写")
                            }
                        }
                    }
                }

                val notes: @Composable (Modifier) -> Unit = { m ->
                    Column(m.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PaperCard(Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionHeader("第${lessonIdx + 1}课 · ${lesson.title}")
                                Text(lesson.intro, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        PaperCard(Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("现在写「$ch」", fontFamily = calligraphy(), fontSize = 20.sp)
                                Text(stepText.ifEmpty { "照着红色那一笔，从圆点起笔，沿箭头写。" }, style = MaterialTheme.typography.bodyMedium)
                                feedback?.let { (t, good) ->
                                    Text(
                                        (if (good) "✓ " else "↺ ") + t + if (!good) "（这一笔已擦掉，再写一次）" else "",
                                        color = if (good) Color(0xFF2E7D32) else Hue.Cinnabar,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.background(
                                            (if (good) Color(0xFF2E7D32) else Hue.Cinnabar).copy(alpha = 0.08f), RoundedCornerShape(8.dp),
                                        ).padding(8.dp).fillMaxWidth(),
                                    )
                                }
                                when {
                                    error != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("笔顺数据读取失败：$error", color = Hue.Cinnabar, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                        OutlinedButton(onClick = { retry++ }) { Text("重试") }
                                    }
                                    !loading && sd == null -> Text(
                                        "「$ch」不在笔顺库里（库里收了 3774 个常用简体字，繁体和生僻字暂时没有），这一格只显示范字。",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        technique?.let { (k, list) ->
                            if (list.isNotEmpty()) PaperCard(Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("刚才这一${k.label}的运笔", style = MaterialTheme.typography.labelLarge)
                                    list.forEach { n ->
                                        Text(
                                            (if (n.ok) "✓ " else "↺ ") + n.stage.label + "：" + n.text,
                                            color = if (n.ok) Color(0xFF2E7D32) else Hue.Cinnabar,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                        kind?.takeIf { sd != null && !charDone }?.let { k ->
                            PaperCard(Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("运笔要领 · ${k.label}（永字八法「${k.fa}」）", fontFamily = calligraphy(), fontSize = 18.sp)
                                    Stage.entries.forEach { st ->
                                        val now = st == stage
                                        Text(
                                            "${st.label} · ${k.method(st)}：${k.tip(st)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (now) Hue.Cinnabar else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.background(
                                                if (now) Hue.Cinnabar.copy(alpha = 0.08f) else Color.Transparent, RoundedCornerShape(6.dp),
                                            ).padding(horizontal = 6.dp, vertical = 3.dp).fillMaxWidth(),
                                        )
                                    }
                                    Text("欧阳询《八诀》：" + k.jue, style = MaterialTheme.typography.bodyMedium, color = Hue.Ink)
                                    Text("名家对照：" + k.mingjia, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("写的时候，走到哪一段，哪一段就会标红。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        PaperCard(Modifier.fillMaxWidth()) {
                            Column {
                                Text("笔锋粗细与墨色", style = MaterialTheme.typography.labelLarge)
                                LearnSlider("粗细", vm.write.brushSize, 0.4f..2.2f) { vm.write.brushSize = it }
                                LearnSlider("浓淡", vm.write.inkStrength, 0.35f..1.1f) { vm.write.inkStrength = it }
                                Text("和挥毫页共用同一支笔，在这里调好，回去写对联也是这个粗细。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LearnSwitch("写完一笔，自动示范下一笔", autoDemo) { autoDemo = it }
                                LearnSwitch("落笔、顿笔轻轻震动", vm.write.haptics) { vm.setHaptics(it) }
                            }
                        }
                        Text(
                            "笔法讲解依据传统楷书笔法（永字八法：侧、勒、努、趯、策、掠、啄、磔）、欧阳询《八诀》和欧、颜、柳三家楷书的常见讲法整理；" +
                                "示范的字形与笔顺来自开源的 Make Me a Hanzi 数据（文鼎 PL 楷体，Arphic 公共许可证），墨迹照这个楷体的笔画轮廓随笔展开。" +
                                "它是规范楷体，不是某一位名家的碑帖原字。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (wide) {
                    Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        board(Modifier.weight(1.2f).fillMaxHeight())
                        notes(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                        board(Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        notes(Modifier.fillMaxWidth().height(520.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LearnSwitch(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Hue.Cinnabar))
    }
}

@Composable
private fun LearnSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(40.dp))
        Slider(
            value, onChange, valueRange = range, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Hue.Cinnabar, activeTrackColor = Hue.Cinnabar),
        )
    }
}
