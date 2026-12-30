package com.moyun.duilian.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import com.moyun.duilian.brush.Sheet
import com.moyun.duilian.brush.WriteTarget
import com.moyun.duilian.fonts.CalligraphyFont
import com.moyun.duilian.render.CoupletDesign
import com.moyun.duilian.render.CoupletPart
import com.moyun.duilian.render.InkStyle
import com.moyun.duilian.render.PaperStyle
import com.moyun.duilian.render.PartOffset
import com.moyun.duilian.render.SceneTemplate
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class WorkInfo(val id: String, val time: Long, val title: String, val dir: File) {
    val thumb: File get() = File(dir, "thumb.png")
}

/**
 * 作品集：每件作品一个文件夹，存排版（work.json）、挥毫墨迹（sheets.bin）和缩略图。
 * 都在应用私有目录里，卸载应用时一并删除。
 */
object WorkStore {

    private fun root(ctx: Context) = File(ctx.filesDir, "works").apply { mkdirs() }

    fun list(ctx: Context): List<WorkInfo> = root(ctx).listFiles()?.mapNotNull { dir ->
        runCatching {
            val j = JSONObject(File(dir, "work.json").readText())
            WorkInfo(dir.name, j.optLong("time"), j.optString("title"), dir)
        }.getOrNull()
    }.orEmpty().sortedByDescending { it.time }

    fun save(ctx: Context, id: String?, d: CoupletDesign, sheets: Map<WriteTarget, Sheet>, thumb: Bitmap): WorkInfo {
        val wid = id ?: ("w" + System.currentTimeMillis())
        val dir = File(root(ctx), wid).apply { mkdirs() }
        val now = System.currentTimeMillis()
        val title = d.horizontal.ifBlank { d.upper.take(4) }.ifBlank { "无题" }
        val j = toJson(d).put("time", now).put("title", title)
        File(dir, "work.json.tmp").apply { writeText(j.toString()) }.renameTo(File(dir, "work.json"))
        DataOutputStream(BufferedOutputStream(FileOutputStream(File(dir, "sheets.bin")))).use { out ->
            out.writeInt(1)
            val withInk = sheets.filterValues { it.hasInk || it.cellsOverride != null }
            out.writeInt(withInk.size)
            for ((t, s) in withInk) {
                out.writeUTF(t.name)
                s.write(out)
            }
        }
        FileOutputStream(File(dir, "thumb.png")).use { thumb.compress(Bitmap.CompressFormat.PNG, 92, it) }
        return WorkInfo(wid, now, title, dir)
    }

    /** 读出作品：返回排版，并把墨迹写回 sheets（需在后台线程调用）。 */
    fun load(info: WorkInfo, sheets: Map<WriteTarget, Sheet>, sealTypeface: Typeface): CoupletDesign {
        val d = fromJson(JSONObject(File(info.dir, "work.json").readText()))
        sheets.values.forEach { it.clear(); it.cellsOverride = null }
        val f = File(info.dir, "sheets.bin")
        if (f.exists()) {
            DataInputStream(BufferedInputStream(FileInputStream(f))).use { input ->
                input.readInt()
                repeat(input.readInt()) {
                    val t = WriteTarget.valueOf(input.readUTF())
                    sheets.getValue(t).read(input, sealTypeface)
                }
            }
        }
        return d
    }

    fun delete(info: WorkInfo) {
        info.dir.deleteRecursively()
    }

    private fun toJson(d: CoupletDesign): JSONObject = JSONObject()
        .put("upper", d.upper).put("lower", d.lower).put("horizontal", d.horizontal)
        .put("font", d.font.name).put("paper", d.paper.name).put("ink", d.ink.name)
        .put("showFu", d.showFu).put("fuUpsideDown", d.fuUpsideDown).put("rtl", d.horizontalRtl)
        .put("scene", d.scene.name).put("hand", d.useHandwriting)
        .put("offsets", JSONObject().apply {
            d.offsets.forEach { (p, o) -> put(p.name, JSONObject().put("dx", o.dx.toDouble()).put("dy", o.dy.toDouble())) }
        })

    private inline fun <reified E : Enum<E>> enumOr(v: String, def: E): E = runCatching { enumValueOf<E>(v) }.getOrDefault(def)

    private fun fromJson(j: JSONObject): CoupletDesign {
        val def = CoupletDesign()
        val offs = LinkedHashMap<CoupletPart, PartOffset>()
        j.optJSONObject("offsets")?.let { o ->
            o.keys().forEach { k ->
                val p = runCatching { CoupletPart.valueOf(k) }.getOrNull() ?: return@forEach
                val v = o.getJSONObject(k)
                offs[p] = PartOffset(v.optDouble("dx").toFloat(), v.optDouble("dy").toFloat())
            }
        }
        return CoupletDesign(
            upper = j.optString("upper", def.upper),
            lower = j.optString("lower", def.lower),
            horizontal = j.optString("horizontal", def.horizontal),
            font = enumOr(j.optString("font"), CalligraphyFont.KAI),
            paper = enumOr(j.optString("paper"), PaperStyle.SAJIN),
            ink = enumOr(j.optString("ink"), InkStyle.BLACK),
            showFu = j.optBoolean("showFu", true),
            fuUpsideDown = j.optBoolean("fuUpsideDown", false),
            horizontalRtl = j.optBoolean("rtl", true),
            scene = enumOr(j.optString("scene"), SceneTemplate.DOUBLE_DOOR),
            useHandwriting = j.optBoolean("hand", false),
            offsets = offs,
        )
    }
}
