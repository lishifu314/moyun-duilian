package com.moyun.duilian.brush

import android.content.Context
import android.graphics.Path
import android.graphics.PointF
import androidx.core.graphics.PathParser
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

/**
 * 一个字的笔顺：每笔的轮廓（用于描红与裁剪）和中线（用于演示运笔方向）。
 * 坐标为 1024×1024，已翻转为 y 向下（原始数据 y 向上，基线 900）。
 */
class StrokeData(val char: Char, val outlines: List<Path>, val medians: List<List<PointF>>) {
    val count get() = outlines.size
}

/** 笔顺数据来自 hanzi-writer-data（Arphic Public License），共收 3774 个常用字。 */
object StrokeOrder {
    /**
     * 笔顺库是 gzip 压缩的文本。注意不能用 .gz 结尾：Android 打包时会把 .gz 资源自动解压并去掉扩展名，
     * 0.5 及以前版本正是因此在手机上打不开文件，所有字都显示「暂无笔顺」。
     * 这里按顺序试几个名字，并按文件头判断是否压缩，打包方式变了也能读。
     */
    private val ASSETS = listOf("strokes/strokes.dat", "strokes/strokes.txt", "strokes/strokes.txt.gz")
    private val cache = ConcurrentHashMap<Char, StrokeData>()
    private val missing = ConcurrentHashMap.newKeySet<Char>()

    /** 最近一次读取失败的原因（读文件出错时才有），界面据此提示并可重试。 */
    @Volatile var lastError: String? = null
        private set

    /** 读取一组字的笔顺。需在后台线程调用：一次扫描文件，命中的字放进缓存。 */
    fun load(context: Context, chars: Collection<Char>): Map<Char, StrokeData> {
        val want = chars.filter { !cache.containsKey(it) && it !in missing && !it.isWhitespace() }.toMutableSet()
        if (want.isNotEmpty()) {
            try {
                openLibrary(context).use { raw ->
                    BufferedReader(InputStreamReader(raw, Charsets.UTF_8), 1 shl 16).use { br ->
                        while (want.isNotEmpty()) {
                            val line = br.readLine() ?: break
                            if (line.isEmpty()) continue
                            val ch = line[0]
                            if (ch !in want) continue
                            // 单个字解析失败只跳过这个字，不影响后面的字
                            val data = runCatching { parse(line) }.getOrNull()
                            if (data != null) cache[ch] = data else missing += ch
                            want.remove(ch)
                        }
                    }
                }
                // 整个文件读完仍没找到的，才算笔顺库里没有
                missing.addAll(want)
                lastError = null
            } catch (e: Exception) {
                // 读文件出错：不记为「没有」，下次还会重试
                lastError = e.javaClass.simpleName + (e.message?.let { "：$it" } ?: "")
            }
        }
        return chars.mapNotNull { c -> cache[c]?.let { c to it } }.toMap()
    }

    private fun openLibrary(context: Context): java.io.InputStream {
        var last: Exception? = null
        for (name in ASSETS) {
            val raw = try { context.assets.open(name) } catch (e: java.io.IOException) { last = e; continue }
            val buf = java.io.BufferedInputStream(raw, 1 shl 16)
            buf.mark(2)
            val gz = buf.read() == 0x1f && buf.read() == 0x8b
            buf.reset()
            return if (gz) GZIPInputStream(buf, 1 shl 16) else buf
        }
        throw last ?: java.io.FileNotFoundException("strokes")
    }

    /** 读过文件、确认笔顺库里没有这个字。 */
    fun isMissing(c: Char): Boolean = c in missing

    fun cached(c: Char): StrokeData? = cache[c]

    private fun parse(line: String): StrokeData? {
        val parts = line.split('\t')
        if (parts.size < 3) return null
        val outlines = parts[1].split('|').map { d ->
            val p = PathParser.createPathFromPathData(d)
            // 数据坐标 y 向上，以 900 为顶：y' = 900 - y
            val m = android.graphics.Matrix()
            m.setScale(1f, -1f)
            m.postTranslate(0f, 900f)
            p.transform(m)
            p
        }
        val medians = parts[2].split(';').map { seg ->
            seg.trim().split(' ').mapNotNull { xy ->
                val k = xy.indexOf(',')
                if (k <= 0) null else PointF(xy.substring(0, k).toFloat(), 900f - xy.substring(k + 1).toFloat())
            }
        }
        if (outlines.size != medians.size) return null
        return StrokeData(line[0], outlines, medians)
    }
}
