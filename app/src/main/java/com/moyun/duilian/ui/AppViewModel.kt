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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab(val label: String) { INSPIRE("灵感"), CREATE("创作"), WRITE("挥毫"), SETTINGS("设置") }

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

    init {
        recheck()
    }

    fun updateDesign(transform: (CoupletDesign) -> CoupletDesign) {
        val old = design
        design = transform(old)
        if (old.upper != design.upper || old.lower != design.lower) recheck()
    }

    fun useCouplet(c: Couplet) {
        updateDesign { it.copy(upper = c.upper, lower = c.lower, horizontal = c.horizontal) }
        tab = Tab.CREATE
    }

    fun swapLines() = updateDesign { it.copy(upper = it.lower, lower = it.upper) }

    private fun recheck() {
        val d = design
        val std = toneStandard
        viewModelScope.launch {
            report = withContext(Dispatchers.Default) { PingzeChecker.check(d.upper, d.lower, std) }
        }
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
}
