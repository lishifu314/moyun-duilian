package com.moyun.duilian.brush

/** 毛笔种类：决定最大笔锋宽度、软硬（宽度随速度变化的幅度）与含墨量。sizeDp 以 150 为一格计。 */
enum class BrushType(val label: String, val sizeDp: Float, val softness: Float, val capacity: Float, val bristles: Int) {
    XIAO_KAI("小楷·狼毫", 9f, 0.45f, 0.75f, 9),
    ZHONG_KAI("中楷·兼毫", 18f, 0.6f, 1.0f, 13),
    DA_KAI("大楷·羊毫", 30f, 0.8f, 1.35f, 17),
    DOU_BI("斗笔", 48f, 0.9f, 1.8f, 23),
}

/** 墨色：浓淡与颜色。 */
enum class InkTone(val label: String, val color: Int, val alpha: Float) {
    THICK("浓墨", 0xFF141210.toInt(), 0.96f),
    LIGHT("淡墨", 0xFF3B3833.toInt(), 0.58f),
    CINNABAR("朱砂", 0xFFB8241C.toInt(), 0.92f),
    GOLD("泥金", 0xFFD9AF55.toInt(), 0.95f),
}

enum class GridStyle(val label: String) { NONE("无格"), TIAN("田字格"), MI("米字格"), JIU("九宫格") }

/** 笔画大小以「一格 = 150 单位」换算，这样不论字格多大，同一支笔写出的比例都一样。 */
const val CELL_REF = 150f

/**
 * 一个采样点：位置、时间、压力（手指为 -1，表示用速度估算粗细）。
 * contact 是手指接触面积相对落笔时的倍数，设备不报告时为 0。手写笔的倾斜已经折算进 pressure。
 */
/**
 * 一个书写采样点。pressure < 0 表示没有真实压力（手指）。contact 是手指接触面积相对落笔时的倍数（0 = 没有）。
 * leanX/leanY：手写笔倾斜时笔毫铺向的方向（单位向量乘倾斜程度 0..1），用来画侧锋；竖直或不支持倾斜时为 0。
 */
data class InkPoint(
    val x: Float, val y: Float, val t: Long, val pressure: Float,
    val contact: Float = 0f, val leanX: Float = 0f, val leanY: Float = 0f,
)

/**
 * 一笔的完整记录。points 以「格」为单位（一格 = 1），scale 是书写时每格的像素数。
 * 重绘时先把点乘回 scale，再整体缩放到目标大小，所以笔触在任何尺寸下都和写的时候一模一样。
 */
data class StrokeRecord(
    val points: List<InkPoint>,
    val brush: BrushType,
    val ink: InkTone,
    val inkAtStart: Float,
    val seed: Int,
    val scale: Float,
    val bleed: Boolean,
    /** 书写时的笔锋粗细倍数与墨色浓淡倍数，重放时按原样还原。 */
    val size: Float = 1f,
    val strength: Float = 1f,
) {
    /** 外接框（格），含笔锋余量 */
    val bounds: FloatArray by lazy {
        var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        for (p in points) {
            if (p.x < x0) x0 = p.x; if (p.x > x1) x1 = p.x
            if (p.y < y0) y0 = p.y; if (p.y > y1) y1 = p.y
        }
        val pad = brush.sizeDp * size / CELL_REF * 2.2f + 0.04f
        floatArrayOf(x0 - pad, y0 - pad, x1 + pad, y1 + pad)
    }
}

/** 印章（落款章），位置与大小以格为单位。 */
data class SealRecord(val x: Float, val y: Float, val text: String, val size: Float, val seed: Int) {
    val bounds: FloatArray get() = floatArrayOf(x - size, y - size, x + size, y + size)
}
