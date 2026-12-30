package com.moyun.duilian.core

/**
 * 十二生肖与对应的春联。春联均为民间常见的贺岁句式，按「上联仄收、下联平收」排好。
 * 年份按农历年计：1984 年为甲子鼠年，之后每年顺延一位。
 */
enum class Zodiac(val animal: Char, val branch: String) {
    RAT('鼠', "子"), OX('牛', "丑"), TIGER('虎', "寅"), RABBIT('兔', "卯"),
    DRAGON('龙', "辰"), SNAKE('蛇', "巳"), HORSE('马', "午"), GOAT('羊', "未"),
    MONKEY('猴', "申"), ROOSTER('鸡', "酉"), DOG('狗', "戌"), PIG('猪', "亥"),
    ;

    val couplets: List<Couplet> get() = data.getValue(this).map { (u, l, h) -> Couplet(u, l, h, Category.ZODIAC, "${animal}年春联") }

    /** 这一生肖年的常用横批。 */
    val horizontals: List<String> get() = data.getValue(this).map { it.third }.distinct()

    companion object {
        /** 农历年份对应的生肖。 */
        fun ofLunarYear(year: Int): Zodiac = entries[Math.floorMod(year - 1984, 12)]

        /**
         * 准备春联时通常是为「下一个春节」写的：9 月以后按下一年算，
         * 春节前（1、2 月）按当年算。
         */
        fun forUpcomingSpring(year: Int, month: Int): Zodiac = ofLunarYear(if (month >= 9) year + 1 else year)

        private fun t(u: String, l: String, h: String) = Triple(u, l, h)

        private val data: Map<Zodiac, List<Triple<String, String, String>>> = mapOf(
            RAT to listOf(
                t("金鼠迎春春意闹", "银花报喜喜盈门", "鼠年大吉"),
                t("鼠岁平安家业旺", "春风和顺福星高", "金鼠报春"),
                t("子夜钟声辞旧岁", "金鼠瑞气贺新春", "喜迎鼠年"),
            ),
            OX to listOf(
                t("金牛奋蹄开盛世", "紫燕衔春闹新年", "牛年大吉"),
                t("牛耕沃野千仓满", "人跃新程百业兴", "春满神州"),
                t("春风送暖牛年好", "瑞雪迎祥福寿长", "牛气冲天"),
            ),
            TIGER to listOf(
                t("虎跃龙腾生紫气", "风调雨顺兆丰年", "虎年大吉"),
                t("金虎迎春添锦绣", "东风入户送吉祥", "虎啸新春"),
                t("虎啸青山千里秀", "龙吟碧海万家春", "虎虎生威"),
            ),
            RABBIT to listOf(
                t("玉兔迎春至", "黄莺报喜来", "兔年大吉"),
                t("金虎辞旧岁", "玉兔迎新春", "玉兔呈祥"),
                t("玉兔呈祥家兴旺", "春风送暖福满堂", "喜迎兔年"),
            ),
            DRAGON to listOf(
                t("龙腾盛世千家乐", "春满神州万象新", "龙年大吉"),
                t("巨龙腾飞开新纪", "东风化雨润九州", "龙凤呈祥"),
                t("祥龙献瑞迎春到", "喜鹊登梅报福来", "龙腾四海"),
            ),
            SNAKE to listOf(
                t("金蛇狂舞迎新岁", "紫燕翩飞报早春", "蛇年大吉"),
                t("灵蛇献瑞家家喜", "紫燕衔春处处新", "金蛇献瑞"),
                t("龙归大海腾千浪", "蛇舞神州展宏图", "辞旧迎新"),
            ),
            HORSE to listOf(
                t("骏马奔腾辞旧岁", "东风浩荡贺新春", "马年大吉"),
                t("金马迎春添锦绣", "红梅报岁展芳华", "马到成功"),
                t("一马当先登骏业", "三阳开泰展宏图", "龙马精神"),
            ),
            GOAT to listOf(
                t("三阳开泰千家乐", "五福临门万户欢", "三羊开泰"),
                t("金羊报喜丰年景", "紫燕衔春富贵家", "羊年大吉"),
                t("羊引吉祥迎新岁", "春回大地展宏图", "喜气羊羊"),
                t("骏马奔腾辞旧岁", "金羊起舞贺新春", "吉祥如意"),
            ),
            MONKEY to listOf(
                t("金猴献瑞迎新岁", "喜鹊登枝报早春", "猴年大吉"),
                t("猴年喜庆丰收景", "盛世欢歌幸福家", "灵猴献瑞"),
                t("羊归牧野辞旧岁", "猴跃枝头报新春", "喜迎新春"),
            ),
            ROOSTER to listOf(
                t("金鸡报晓千门喜", "紫燕迎春万户欢", "鸡年大吉"),
                t("金鸡唱响丰收曲", "瑞雪迎来幸福年", "金鸡报晓"),
                t("鸡鸣晓日江山丽", "莺啭春风大地新", "闻鸡起舞"),
            ),
            DOG to listOf(
                t("金狗旺财临福地", "春风送暖到人间", "狗年大吉"),
                t("犬守平安家业旺", "春回大地岁华新", "金犬报春"),
                t("金鸡唱罢千家乐", "玉犬迎来万户春", "喜迎新春"),
            ),
            PIG to listOf(
                t("金猪拱户家家富", "瑞雪迎春处处新", "猪年大吉"),
                t("犬去猪来添福寿", "春回燕舞报平安", "五谷丰登"),
                t("肥猪拱门财源旺", "瑞雪迎春景色新", "诸事如意"),
            ),
        )
    }
}
