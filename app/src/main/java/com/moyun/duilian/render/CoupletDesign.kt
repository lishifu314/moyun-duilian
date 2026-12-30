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
)

/** 单独导出时可选的部件，方便分别打印。 */
enum class CoupletPart(val label: String) { ALL("整幅"), UPPER("上联"), LOWER("下联"), HORIZONTAL("横批"), FU("福字") }
