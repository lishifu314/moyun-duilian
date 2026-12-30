package com.moyun.duilian.core

/** 一副对联：上联、下联、横批（可空）。 */
data class Couplet(
    val upper: String,
    val lower: String,
    val horizontal: String = "",
    val category: Category = Category.SPRING,
    val source: String = "",
) {
    val id: String get() = "$upper|$lower"
}

enum class Category(val label: String) {
    SPRING("春联"),
    FAMOUS("名联"),
    INSPIRE("励志"),
    WEDDING("婚联"),
    LONGEVITY("寿联"),
    BUSINESS("商联"),
    HOME("乔迁"),
    STUDY("书斋"),
    GRADUATION("升学"),
    BIRTH("添丁"),
    ZODIAC("生肖"),
}
