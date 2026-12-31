package com.moyun.duilian.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moyun.duilian.ai.AiConfig
import com.moyun.duilian.ai.AiGenerator
import com.moyun.duilian.core.Category
import com.moyun.duilian.core.CheckReport
import com.moyun.duilian.core.Couplet
import com.moyun.duilian.core.GenerateRequest
import com.moyun.duilian.core.OfflineGenerator
import com.moyun.duilian.core.PingzeChecker
import com.moyun.duilian.core.ToneStandard
import com.moyun.duilian.render.CoupletDesign
import com.moyun.duilian.render.InkStyle
import com.moyun.duilian.render.PaperStyle
import com.moyun.duilian.brush.InkTone
import com.moyun.duilian.render.CoupletRenderer
import com.moyun.duilian.render.SceneComposer
import com.moyun.duilian.brush.StrokeOrder
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.util.WorkInfo
import com.moyun.duilian.util.WorkStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab(val label: String) { INSPIRE("灵感"), CREATE("创作"), WRITE("挥毫"), WORKS("作品"), SETTINGS("设置") }

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("moyun", Context.MODE_PRIVATE)

    var tab by mutableStateOf(Tab.INSPIRE)
    var design by mutableStateOf(CoupletDesign())
        private set
    var report by mutableStateOf<CheckReport?>(null)
        private set

    var toneStandard by mutableStateOf(
        if (prefs.getString("tone", "") == ToneStandard.CLASSICAL.name) ToneStandard.CLASSICAL else ToneStandard.MODERN,
    )
        private set

    var aiConfig by mutableStateOf(
        AiConfig(
            prefs.getString("ai_base", "") ?: "",
            prefs.getString("ai_key", "") ?: "",
            prefs.getString("ai_model", "") ?: "",
        ),
    )
        private set

    // 生成
    var genCategory by mutableStateOf(Category.SPRING)
    var genKeywords by mutableStateOf("")
    var genAcrostic by mutableStateOf("")
    var results by mutableStateOf<List<Couplet>>(emptyList())
        private set
    var generating by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    // 挥毫
    val write = WriteState()

    // 作品集
    var works by mutableStateOf<List<WorkInfo>>(emptyList())
        private set
    var currentWorkId by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    // 相机实景、红包贺卡
    var cameraOpen by mutableStateOf(false)
    var greetingOpen by mutableStateOf(false)

    // 跟我学写：learnChar 为从挥毫页带过来的字（定位到「写自己的对联」那一课）
    var learnOpen by mutableStateOf(false)

    /** 挥毫的专心写：收起导航和选纸，整块屏幕留给纸。 */
    var focusWrite by mutableStateOf(false)
    var learnChar by mutableStateOf<Char?>(null)

    fun openLearn(c: Char? = null) {
        learnChar = c
        learnOpen = true
    }

    init {
        write.haptics = prefs.getBoolean("haptics", true)
        viewModelScope.launch {
            androidx.compose.runtime.snapshotFlow { write.haptics }.collect { prefs.edit().putBoolean("haptics", it).apply() }
        }
        recheck()
    }

    fun updateDesign(transform: (CoupletDesign) -> CoupletDesign) {
        val old = design
        var next = transform(old)
        // 红纸上的朱砂字看不清：刚选了朱砂就换成宣纸，刚选了红纸就把朱砂换成墨
        if (next.paper.red && next.ink == InkStyle.CINNABAR) {
            next = if (old.ink != InkStyle.CINNABAR) next.copy(paper = PaperStyle.XUAN) else next.copy(ink = InkStyle.BLACK)
        }
        design = next
        // 挥毫页写字的纸与门上贴的纸始终是同一种
        if (write.paper != next.paper) write.paper = next.paper
        if (next.paper.red && write.inkTone == InkTone.CINNABAR) write.inkTone = InkTone.THICK
        if (old.upper != design.upper || old.lower != design.lower) recheck()
    }

    /** 挥毫页换笔墨：红纸上选朱砂时把纸换成宣纸，返回提示语。 */
    fun setWriteInk(t: InkTone): String? {
        write.inkTone = t
        if (t == InkTone.CINNABAR && design.paper.red) {
            updateDesign { it.copy(paper = PaperStyle.XUAN) }
            return "朱砂写在红纸上看不清，已换成宣纸"
        }
        return null
    }

    fun useCouplet(c: Couplet, then: Tab = Tab.CREATE) {
        updateDesign { it.copy(upper = c.upper, lower = c.lower, horizontal = c.horizontal) }
        tab = then
    }

    fun swapLines() = updateDesign { it.copy(upper = it.lower, lower = it.upper) }

    private fun recheck() {
        val d = design
        val std = toneStandard
        viewModelScope.launch {
            report = withContext(Dispatchers.Default) { PingzeChecker.check(d.upper, d.lower, std) }
        }
    }

    // 手写笔
    var penCurve by mutableStateOf(prefs.getFloat("pen_curve", 1f).also { com.moyun.duilian.brush.TouchFeel.curve = it })
        private set
    var rejectFingers by mutableStateOf(prefs.getBoolean("pen_reject", true).also { com.moyun.duilian.brush.TouchFeel.rejectFingers = it })
        private set

    fun changePenCurve(v: Float) {
        penCurve = v
        com.moyun.duilian.brush.TouchFeel.curve = v
        prefs.edit().putFloat("pen_curve", v).apply()
    }

    fun changeRejectFingers(v: Boolean) {
        rejectFingers = v
        com.moyun.duilian.brush.TouchFeel.rejectFingers = v
        prefs.edit().putBoolean("pen_reject", v).apply()
    }

    fun setHaptics(v: Boolean) {
        write.haptics = v
        prefs.edit().putBoolean("haptics", v).apply()
    }

    fun setTone(std: ToneStandard) {
        toneStandard = std
        prefs.edit().putString("tone", std.name).apply()
        recheck()
    }

    fun saveAi(c: AiConfig) {
        aiConfig = c
        prefs.edit().putString("ai_base", c.baseUrl).putString("ai_key", c.apiKey).putString("ai_model", c.model).apply()
    }

    private fun request() = GenerateRequest(genCategory, genKeywords, genAcrostic, count = 6)

    fun generateOffline() {
        viewModelScope.launch {
            generating = true
            val list = withContext(Dispatchers.Default) { OfflineGenerator.generate(request()) }
            results = list
            generating = false
            if (list.isEmpty()) {
                message = if (genAcrostic.length >= 2) "离线词库里没有以「${genAcrostic.take(2)}」开头的联，可在设置里接入大模型来藏头" else "没有找到合适的对联"
            }
        }
    }

    fun generateAi(upperGiven: String? = null) {
        if (!aiConfig.ready) {
            message = "请先在「设置」里填写大模型接口"
            return
        }
        viewModelScope.launch {
            generating = true
            try {
                results = AiGenerator.generate(aiConfig, request(), upperGiven)
            } catch (e: Exception) {
                message = "生成失败：${e.message ?: e.javaClass.simpleName}"
            } finally {
                generating = false
            }
        }
    }

    // ------------------------------------------------------------ 笔顺

    fun loadStrokes(ctx: Context) {
        val d = design
        val chars = (d.upper + d.lower + d.horizontal + "福").toSet()
        val app = ctx.applicationContext
        viewModelScope.launch {
            write.strokeLoading = true
            val m = withContext(Dispatchers.IO) { StrokeOrder.load(app, chars) }
            write.strokeData = m
            write.strokeError = StrokeOrder.lastError
            write.strokeLoading = false
        }
    }

    // ------------------------------------------------------------ 作品集

    fun refreshWorks(ctx: Context) {
        val app = ctx.applicationContext
        viewModelScope.launch { works = withContext(Dispatchers.IO) { WorkStore.list(app) } }
    }

    fun saveWork(ctx: Context) {
        if (busy) return
        val app = ctx.applicationContext
        val d = design
        val id = currentWorkId
        busy = true
        viewModelScope.launch {
            try {
                val info = withContext(Dispatchers.Default) {
                    val w = 540
                    val h = (w / SceneComposer.aspect(d.scene)).toInt()
                    val renderer = CoupletRenderer(CalligraphyFont.typeface(app, d.font))
                    val hw = write.handwriting(d, 120f)
                    val thumb = SceneComposer.render(renderer, d, hw, w, h)
                    hw.values.forEach { it.bitmap.recycle() }
                    withContext(Dispatchers.IO) { WorkStore.save(app, id, d, write.sheets, thumb) }
                }
                currentWorkId = info.id
                message = if (id == null) "已存入作品集" else "已更新作品「${info.title}」"
                works = withContext(Dispatchers.IO) { WorkStore.list(app) }
            } catch (e: Exception) {
                message = "保存失败：${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    fun openWork(ctx: Context, info: WorkInfo, then: Tab = Tab.CREATE) {
        if (busy) return
        val app = ctx.applicationContext
        busy = true
        viewModelScope.launch {
            try {
                val d = withContext(Dispatchers.Default) {
                    WorkStore.load(info, write.sheets, CalligraphyFont.typeface(app, CalligraphyFont.SONG))
                }
                design = d
                recheck()
                currentWorkId = info.id
                write.focus = 0
                tab = then
            } catch (e: Exception) {
                message = "打不开这件作品：${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    fun deleteWork(ctx: Context, info: WorkInfo) {
        val app = ctx.applicationContext
        viewModelScope.launch {
            withContext(Dispatchers.IO) { WorkStore.delete(info) }
            if (currentWorkId == info.id) currentWorkId = null
            works = withContext(Dispatchers.IO) { WorkStore.list(app) }
            message = "已删除「${info.title}」"
        }
    }

    /** 开一件新作品：清空挥毫的字，排版保留。 */
    fun newWork() {
        write.sheets.values.forEach { it.clear(); it.cellsOverride = null }
        updateDesign { it.copy(useHandwriting = false, offsets = emptyMap()) }
        currentWorkId = null
        message = "已开始新作品"
    }
}
