package com.moyun.duilian

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

/**
 * 测试里渲染出的图：存到 build/shots，同时以 base64 分行打印到日志，
 * 方便在没有真机的情况下从 CI 日志里取回来看。
 */
object Shots {
    fun save(name: String, bmp: Bitmap, maxSide: Int = 900) {
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        val bytes = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        File("build/shots").apply { mkdirs() }.resolve("$name.png").writeBytes(bytes)
        val b64 = Base64.getEncoder().encodeToString(bytes)
        println("SHOT-BEGIN $name ${out.width}x${out.height} ${bytes.size}")
        b64.chunked(3000).forEachIndexed { i, s -> println("SHOT $name $i $s") }
        println("SHOT-END $name")
    }
}
