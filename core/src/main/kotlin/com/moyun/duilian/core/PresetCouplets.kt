package com.moyun.duilian.core

/**
 * 预设对联。名联均为古人作品或民间流传多年的春联、贺联，属于公有领域。
 * 每条都按「上联仄收、下联平收」排好；source 标注出处或「民间」。
 */
object PresetCouplets {

    private fun c(up: String, down: String, h: String, cat: Category, src: String = "民间") =
        Couplet(up, down, h, cat, src)

    val all: List<Couplet> = listOf(
        // 春联
        c("天增岁月人增寿", "春满乾坤福满门", "四季长春", Category.SPRING),
        c("新春富贵年年好", "佳岁平安步步高", "万象更新", Category.SPRING),
        c("春回大地千山秀", "日暖神州万物荣", "春意盎然", Category.SPRING),
        c("一帆风顺年年好", "万事如意步步高", "吉星高照", Category.SPRING),
        c("五湖四海皆春色", "万水千山尽得辉", "万象更新", Category.SPRING),
        c("年年顺景则源广", "岁岁平安福寿多", "吉星高照", Category.SPRING),
        c("绿竹别其三分景", "红梅正报万家春", "春回大地", Category.SPRING),
        c("春临大地百花艳", "节至人间万象新", "万象更新", Category.SPRING),
        c("家过小康欢乐日", "春回大地艳阳天", "人寿年丰", Category.SPRING),
        c("民安国泰逢盛世", "风调雨顺颂华年", "国泰民安", Category.SPRING),
        c("喜居宝地千年旺", "福照家门万事兴", "万事如意", Category.SPRING),
        c("春雨丝丝润万物", "红梅点点绣千山", "春意盎然", Category.SPRING),
        c("欢天喜地度佳节", "张灯结彩迎新春", "欢度春节", Category.SPRING),
        c("福旺财旺运气旺", "家兴人兴事业兴", "喜迎新春", Category.SPRING),
        c("春满人间欢歌阵阵", "福临门第喜气洋洋", "喜迎新春", Category.SPRING),
        c("爆竹两三声人间是岁", "梅花四五点天下皆春", "春满人间", Category.SPRING),
        c("和顺一门有百福", "平安二字值千金", "万象更新", Category.SPRING),
        c("百世岁月当代好", "千古江山今朝新", "万象更新", Category.SPRING),
        c("迎新春江山锦绣", "辞旧岁事泰辉煌", "春意盎然", Category.SPRING),
        // 名联
        c("风声雨声读书声声声入耳", "家事国事天下事事事关心", "", Category.FAMOUS, "明·顾宪成 题东林书院"),
        c("海纳百川有容乃大", "壁立千仞无欲则刚", "", Category.FAMOUS, "清·林则徐"),
        c("苟利国家生死以", "岂因祸福避趋之", "", Category.FAMOUS, "清·林则徐"),
        c("青山有幸埋忠骨", "白铁无辜铸佞臣", "", Category.FAMOUS, "杭州岳王庙"),
        c("世事洞明皆学问", "人情练达即文章", "", Category.FAMOUS, "清·曹雪芹《红楼梦》"),
        c("假作真时真亦假", "无为有处有还无", "太虚幻境", Category.FAMOUS, "清·曹雪芹《红楼梦》"),
        c("墙上芦苇头重脚轻根底浅", "山间竹笋嘴尖皮厚腹中空", "", Category.FAMOUS, "明·解缙"),
        c("大肚能容容天下难容之事", "开口便笑笑世间可笑之人", "", Category.FAMOUS, "弥勒殿联"),
        c("春风大雅能容物", "秋水文章不染尘", "", Category.FAMOUS, "清·邓石如"),
        c("室雅何须大", "花香不在多", "", Category.FAMOUS, "清·郑板桥"),
        // 励志
        c("宝剑锋从磨砺出", "梅花香自苦寒来", "", Category.INSPIRE, "《警世贤文》"),
        c("书山有路勤为径", "学海无涯苦作舟", "学无止境", Category.INSPIRE, "古训"),
        c("有志者事竟成破釜沉舟百二秦关终属楚", "苦心人天不负卧薪尝胆三千越甲可吞吴", "", Category.INSPIRE, "清·蒲松龄"),
        c("发奋识遍天下字", "立志读尽人间书", "", Category.INSPIRE, "宋·苏轼"),
        c("事能知足心常惬", "人到无求品自高", "", Category.INSPIRE, "古联"),
        c("静坐常思己过", "闲谈莫论人非", "", Category.INSPIRE, "古训"),
        // 婚联
        c("花好月圆欣喜日", "桃红柳绿幸福时", "喜结良缘", Category.WEDDING),
        c("一世良缘同地久", "百年佳偶共天长", "永结同心", Category.WEDDING),
        // 寿联
        c("福如东海长流水", "寿比南山不老松", "福寿双全", Category.LONGEVITY),
        // 商联
        c("生意兴隆通四海", "财源茂盛达三江", "招财进宝", Category.BUSINESS),
        c("财源滚滚随春到", "喜气洋洋伴福来", "招财进宝", Category.BUSINESS),
        // 乔迁
        c("乔迁喜遇三春暖", "福地欣开百业兴", "乔迁之喜", Category.HOME),
        // 书斋
        c("万卷古今消永日", "一窗昏晓送流年", "", Category.STUDY, "古联"),
    )

    fun byCategory(cat: Category) = all.filter { it.category == cat }

    /** 常用横批，按类别。 */
    val horizontals: Map<Category, List<String>> = mapOf(
        Category.SPRING to listOf("万象更新", "四季长春", "春回大地", "吉星高照", "五福临门", "国泰民安", "辞旧迎新", "春意盎然", "喜迎新春", "万事如意"),
        Category.WEDDING to listOf("喜结良缘", "永结同心", "百年好合", "天作之合", "佳偶天成"),
        Category.LONGEVITY to listOf("福寿双全", "寿比南山", "松鹤延年", "福寿康宁"),
        Category.BUSINESS to listOf("招财进宝", "生意兴隆", "财源广进", "开业大吉", "日进斗金"),
        Category.HOME to listOf("乔迁之喜", "安居乐业", "福满华堂", "吉宅生辉"),
        Category.STUDY to listOf("学无止境", "书香门第", "勤学苦读", "厚德载物"),
        Category.INSPIRE to listOf("自强不息", "厚德载物", "天道酬勤", "宁静致远"),
        Category.FAMOUS to listOf("宁静致远", "厚德载物"),
    )
}
