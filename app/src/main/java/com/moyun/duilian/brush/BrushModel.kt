package com.moyun.duilian.brush

/** 毛笔种类：决定最大笔锋宽度、软硬（宽度随速度变化的幅度）与含墨量。 */
enum class BrushType(val label: String, val sizeDp: Float, val softness: Float, val capacity: Float, val bristles: Int) {
    XIAO_KAI("小楷·狼毫", 9f, 0.45f, 0.75f, 9),
    ZHONG_KAI("中楷·兼毫", 18f, 0.6f, 1.0f, 13),
    DA_KAI("大楷·羊毫", 32f, 0.8f, 1.35f, 17),
    DOU_BI("斗笔", 56f, 0.9f, 1.8f, 23),
}

/** 墨色：浓淡与颜色。 */
enum class InkTone(val label: String, val color: Int, val alpha: Float) {
    THICK("浓墨", 0xFF141210.toInt(), 0.96f),
    LIGHT("淡墨", 0xFF3B3833.toInt(), 0.58f),
    CINNABAR("朱砂", 0xFFB8241C.toInt(), 0.92f),
    GOLD("泥金", 0xFFD9AF55.toInt(), 0.95f),
}

enum class WritePaper(val label: String) { XUAN("宣纸"), RED("红纸"), SAJIN("洒金红纸") }

enum class GridStyle(val label: String) { NONE("无格"), TIAN("田字格"), MI("米字格"), JIU("九宫格") }

/** 一个采样点：位置、时间、压力（手指为 -1，表示用速度估算粗细）。 */
data class InkPoint(val x: Float, val y: Float, val t: Long, val pressure: Float)

/** 一笔的完整记录，用于撤销后重绘，保证结果一致。 */
data class StrokeRecord(
    val points: List<InkPoint>,
    val brush: BrushType,
    val ink: InkTone,
    val inkAtStart: Float,
    val seed: Int,
    val density: Float,
)

/** 印章（落款章）。 */
data class SealRecord(val x: Float, val y: Float, val text: String, val sizePx: Float, val seed: Int)
