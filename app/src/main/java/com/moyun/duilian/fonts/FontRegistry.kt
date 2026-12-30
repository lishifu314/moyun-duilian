package com.moyun.duilian.fonts

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily

/**
 * 内置书法字体。均为 SIL Open Font License 1.1，可随应用免费分发，
 * 许可证原文见 assets/fonts/licenses。
 */
enum class CalligraphyFont(val label: String, val style: String, val asset: String, val credit: String) {
    KAI("马善政楷书", "楷书", "fonts/ma-shan-zheng.ttf", "Ma Shan Zheng"),
    XING("志莽行书", "行书", "fonts/zhi-mang-xing.ttf", "Zhi Mang Xing"),
    XINGKAI("龙藏体", "行楷", "fonts/long-cang.ttf", "Long Cang"),
    CAO("刘建毛草", "草书", "fonts/liu-jian-mao-cao.ttf", "Liu Jian Mao Cao"),
    SONG("站酷小薇", "宋韵", "fonts/zcool-xiaowei.ttf", "ZCOOL XiaoWei"),
    WENKAI("霞鹜文楷", "文楷", "fonts/lxgw-wenkai-bold.ttf", "LXGW WenKai"),
    SERIF("思源宋体", "粗宋", "fonts/noto-serif-sc-black.ttf", "Noto Serif SC"),
    HUANGYOU("庆科黄油体", "美术", "fonts/zcool-qingke-huangyou.ttf", "ZCOOL QingKe HuangYou"),
    ;

    companion object {
        private val typefaces = HashMap<CalligraphyFont, Typeface>()
        private val families = HashMap<CalligraphyFont, FontFamily>()

        fun typeface(context: Context, font: CalligraphyFont): Typeface = synchronized(typefaces) {
            typefaces.getOrPut(font) {
                runCatching { Typeface.createFromAsset(context.assets, font.asset) }.getOrDefault(Typeface.SERIF)
            }
        }

        fun family(context: Context, font: CalligraphyFont): FontFamily = synchronized(families) {
            families.getOrPut(font) { FontFamily(Font(font.asset, context.assets)) }
        }
    }
}
