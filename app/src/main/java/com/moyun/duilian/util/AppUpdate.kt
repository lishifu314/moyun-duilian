package com.moyun.duilian.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** 版本信息、检查更新、分享安装包。 */
object AppUpdate {

    const val REPO = "lishifu314/moyun-duilian"
    const val REPO_URL = "https://github.com/$REPO"
    const val RELEASES_URL = "$REPO_URL/releases"
    private const val LATEST_API = "https://api.github.com/repos/$REPO/releases/latest"

    data class Release(val tag: String, val page: String, val apkUrl: String?, val notes: String)

    sealed interface Result {
        data class Newer(val release: Release) : Result
        data class UpToDate(val release: Release) : Result
        /** 发布页查不到：还没有发布，或仓库不公开。 */
        data object NoRelease : Result
        data class Failed(val reason: String) : Result
    }

    fun versionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "?"

    fun versionCode(context: Context): Long = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(0L)

    /** "v0.3.0" → [0,3,0]，非数字部分忽略。 */
    fun parse(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V").split('.', '-', '+').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }

    fun isNewer(remote: String, local: String): Boolean {
        val a = parse(remote); val b = parse(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    suspend fun check(context: Context): Result = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LATEST_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "moyun-duilian")
            }
            val code = conn.responseCode
            if (code == 404) return@withContext Result.NoRelease
            if (code !in 200..299) return@withContext Result.Failed("服务器返回 $code")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk", ignoreCase = true)) { apk = a.optString("browser_download_url"); break }
            }
            val rel = Release(
                tag = json.optString("tag_name"),
                page = json.optString("html_url", RELEASES_URL),
                apkUrl = apk,
                notes = json.optString("body").trim(),
            )
            if (isNewer(rel.tag, versionName(context))) Result.Newer(rel) else Result.UpToDate(rel)
        } catch (e: Exception) {
            Result.Failed("网络不通或超时")
        }
    }

    fun openUrl(context: Context, url: String): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    /** 把本机安装的安装包复制出来，用系统分享面板发给别人（微信、QQ、蓝牙、快传等）。 */
    suspend fun shareApk(context: Context) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val out = File(dir, "墨韵对联-v${versionName(context)}.apk")
            File(context.applicationInfo.sourceDir).inputStream().use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            out
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "墨韵对联 安装包")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "发送安装包").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
