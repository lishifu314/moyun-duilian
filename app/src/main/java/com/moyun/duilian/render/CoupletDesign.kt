package com.moyun.duilian.render

import com.moyun.duilian.fonts.CalligraphyFont

enum class PaperStyle(val label: String, val red: Boolean) {
    WANNIAN_HONG("万年红", true),
    SAJIN("洒金红", true),
    MIAOJIN("描金边", true),
    XUAN("宣纸", false),
}

enum class InkStyle(val label: String) {
    BLACK("浓墨"),
    GOLD("泥金"),
    CINNABAR("朱砂"),
}

/**
 * 贴春联的场景。printSize 是常见的成品规格（宽×高，厘米），只作打印参考。
 */
enum class SceneTemplate(
    val label: String,
    val note: String,
    val stripSize: String,
    val horizontalSize: String,
    val fuSize: String,
) {
    DOUBLE_DOOR("双开大门", "院门、单元楼大门", "33×180", "33×120", "60×60"),
    SINGLE_DOOR("单扇户门", "家门、房门", "26×130", "26×90", "40×40"),
    WINDOW("窗户", "窗联配窗心福字", "18×75", "18×55", "30×30"),
    PLAIN("素底", "只看对联本身，导出最干净", "", "", ""),
}

/** 部件在场景里的手动偏移，单位是场景宽度的比例。 */
data class PartOffset(val dx: Float = 0f, val dy: Float = 0f)

/** 一幅对联作品的全部排版参数。 */
data class CoupletDesign(
    val upper: String = "天增岁月人增寿",
    val lower: String = "春满乾坤福满门",
    val horizontal: String = "四季长春",
    val font: CalligraphyFont = CalligraphyFont.KAI,
    val paper: PaperStyle = PaperStyle.SAJIN,
    val ink: InkStyle = InkStyle.BLACK,
    val showFu: Boolean = true,
    /** 福字倒贴，取「福到」之意 */
    val fuUpsideDown: Boolean = false,
    /** 横批按传统从右往左书写 */
    val horizontalRtl: Boolean = true,
    val scene: SceneTemplate = SceneTemplate.DOUBLE_DOOR,
    /** 用挥毫页写的字代替字体 */
    val useHandwriting: Boolean = false,
    val offsets: Map<CoupletPart, PartOffset> = emptyMap(),
) {
    fun offset(p: CoupletPart) = offsets[p] ?: PartOffset()
    fun textOf(p: CoupletPart): String = when (p) {
        CoupletPart.UPPER -> upper
        CoupletPart.LOWER -> lower
        CoupletPart.HORIZONTAL -> horizontal
        CoupletPart.FU -> "福"
        CoupletPart.ALL -> ""
    }
}

/** 单独导出时可选的部件，方便分别打印。 */
enum class CoupletPart(val label: String) { ALL("整幅"), UPPER("上联"), LOWER("下联"), HORIZONTAL("横批"), FU("福字") }
