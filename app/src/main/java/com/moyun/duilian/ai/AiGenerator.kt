package com.moyun.duilian.ai

import com.moyun.duilian.core.Category
import com.moyun.duilian.core.Couplet
import com.moyun.duilian.core.GenerateRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** 兼容 OpenAI Chat Completions 接口的大模型配置（DeepSeek、通义千问、Kimi、智谱等大多兼容）。 */
data class AiConfig(
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
) {
    val ready: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()
}

class AiException(msg: String) : Exception(msg)

object AiGenerator {

    private fun prompt(req: GenerateRequest, upperGiven: String?): String = buildString {
        append("你是精通楹联格律的书法家。")
        if (upperGiven != null) {
            append("请为上联「").append(upperGiven).append("」对出 ").append(req.count).append(" 个不同的下联，")
            append("要求字数相同、词性相对、平仄相对、下联末字为平声，并各配一个四字横批。")
        } else {
            append("请创作 ").append(req.count).append(" 副").append(req.category.label).append("。")
            append("要求：上联末字仄声、下联末字平声，字数相等，对仗工整，用字吉祥典雅，避免陈词滥调，并各配一个四字横批。")
            if (req.keywords.isNotBlank()) append("尽量融入这些字词：").append(req.keywords).append("。")
            if (req.acrostic.length >= 2) append("必须藏头：上联首字为「").append(req.acrostic[0]).append("」，下联首字为「").append(req.acrostic[1]).append("」。")
        }
        append("只输出 JSON 数组，不要任何解释，格式：[{\"upper\":\"…\",\"lower\":\"…\",\"horizontal\":\"…\"}]")
    }

    suspend fun generate(config: AiConfig, req: GenerateRequest, upperGiven: String? = null): List<Couplet> =
        withContext(Dispatchers.IO) {
            if (!config.ready) throw AiException("还没有设置大模型接口")
            val url = URL(config.baseUrl.trimEnd('/') + "/chat/completions")
            val body = JSONObject()
                .put("model", config.model)
                .put("temperature", 0.9)
                .put(
                    "messages",
                    JSONArray().put(JSONObject().put("role", "user").put("content", prompt(req, upperGiven))),
                )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 60000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (code !in 200..299) throw AiException("接口返回 $code：${text.take(160)}")
                val content = JSONObject(text).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content")
                parse(content, if (upperGiven != null) Category.SPRING else req.category, upperGiven)
            } finally {
                conn.disconnect()
            }
        }

    internal fun parse(content: String, category: Category, upperGiven: String?): List<Couplet> {
        val start = content.indexOf('[')
        val end = content.lastIndexOf(']')
        if (start < 0 || end <= start) throw AiException("没能读懂模型的回答")
        val arr = JSONArray(content.substring(start, end + 1))
        val out = ArrayList<Couplet>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val up = upperGiven ?: o.optString("upper").trim()
            val down = o.optString("lower").trim()
            if (up.isEmpty() || down.isEmpty()) continue
            out += Couplet(up, down, o.optString("horizontal").trim(), category, "AI 生成")
        }
        if (out.isEmpty()) throw AiException("模型没有给出可用的对联")
        return out
    }
}
