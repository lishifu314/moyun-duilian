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
        c("年年顺景财源广", "岁岁平安福寿多", "吉星高照", Category.SPRING),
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
        c("春风入喜财入户", "岁月更新福满门", "新春大吉", Category.SPRING),
        c("红梅含苞傲冬雪", "绿柳吐絮迎新春", "欢度春节", Category.SPRING),
        c("东风化雨山山翠", "政策归心处处春", "春满人间", Category.SPRING),
        c("一年四季春常在", "万紫千红永开花", "喜迎新春", Category.SPRING),
        c("旧岁又添几个喜", "新年更上一层楼", "辞旧迎新", Category.SPRING),
        c("春满人间百花吐艳", "福临小院四季常安", "欢度春节", Category.SPRING),
        c("迎春迎喜迎富贵", "接财接福接平安", "吉祥如意", Category.SPRING),
        c("丹凤呈祥龙献瑞", "红桃贺岁杏迎春", "福满人间", Category.SPRING),
        c("百年天地回元气", "一统山河际太平", "国泰民安", Category.SPRING),
        c("冬去山明水秀", "春来鸟语花香", "春意盎然", Category.SPRING),
        c("春风吹绿柳", "喜鹊闹红梅", "春回大地", Category.SPRING),
        c("人勤春来早", "家和福满门", "五福临门", Category.SPRING),
        c("花开富贵", "竹报平安", "春", Category.SPRING),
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
        c("精诚所至", "金石为开", "", Category.INSPIRE, "古语"),
        // 婚联
        c("花好月圆欣喜日", "桃红柳绿幸福时", "喜结良缘", Category.WEDDING),
        c("一世良缘同地久", "百年佳偶共天长", "永结同心", Category.WEDDING),
        c("红梅多结子", "绿竹广生孙", "百年好合", Category.WEDDING),
        c("喜气盈门迎淑女", "春风得意配佳人", "天作之合", Category.WEDDING),
        c("花烛笑迎比翼鸟", "洞房喜开并头梅", "永结同心", Category.WEDDING),
        // 寿联
        c("福如东海长流水", "寿比南山不老松", "福寿双全", Category.LONGEVITY),
        c("鹤算千年寿", "松龄万古春", "寿比南山", Category.LONGEVITY),
        c("松龄长岁月", "鹤语寄春秋", "松鹤延年", Category.LONGEVITY),
        c("寿诞欣逢盛世", "春风喜到高堂", "福寿康宁", Category.LONGEVITY),
        // 商联
        c("生意兴隆通四海", "财源茂盛达三江", "招财进宝", Category.BUSINESS),
        c("财源滚滚随春到", "喜气洋洋伴福来", "招财进宝", Category.BUSINESS),
        c("一帆风顺吉星到", "万事如意福临门", "开业大吉", Category.BUSINESS),
        c("门迎晓日财源广", "户纳春风吉庆多", "财源广进", Category.BUSINESS),
        // 乔迁
        c("乔迁喜遇三春暖", "福地欣开百业兴", "乔迁之喜", Category.HOME),
        c("莺迁仁里", "燕贺德邻", "乔迁之喜", Category.HOME),
        c("旭日临门早", "春风及第先", "安居乐业", Category.HOME),
        c("新居落成千家喜", "吉宅初开百业兴", "吉宅生辉", Category.HOME),
        // 书斋
        c("万卷古今消永日", "一窗昏晓送流年", "", Category.STUDY, "古联"),
        c("忠厚传家远", "诗书继世长", "书香门第", Category.STUDY, "古联"),
        c("读书好营商好效好便好", "创业难守业难知难不难", "", Category.STUDY, "古联"),
        // 升学
        c("金榜题名光门第", "鹏程万里展宏图", "金榜题名", Category.GRADUATION),
        c("十年寒窗磨利剑", "一朝折桂展宏图", "前程似锦", Category.GRADUATION),
        c("学海无涯勤可渡", "书山有路志能攀", "学业有成", Category.GRADUATION),
        c("金秋送爽传喜讯", "学子登科报佳音", "喜报佳音", Category.GRADUATION),
        // v0.6 补充：更多传统名联与民间贺联
        c("笔锋杀尽中山兔", "墨池飞出北溟鱼", "翰墨飘香", Category.FAMOUS, "民间相传"),
        c("删繁就简三秋树", "领异标新二月花", "别开生面", Category.FAMOUS, "郑板桥"),
        c("青山不墨千秋画", "绿水无弦万古琴", "山高水长", Category.FAMOUS),
        c("竹影扫阶尘不动", "月轮穿沼水无痕", "心静自然", Category.FAMOUS),
        c("不经一番寒彻骨", "怎得梅花扑鼻香", "苦尽甘来", Category.INSPIRE),
        c("黑发不知勤学早", "白首方悔读书迟", "惜时如金", Category.INSPIRE, "颜真卿"),
        c("少壮不努力", "老大徒伤悲", "惜时如金", Category.INSPIRE, "汉乐府"),
        c("海阔凭鱼跃", "天高任鸟飞", "鹏程万里", Category.INSPIRE),
        c("读书破万卷", "下笔如有神", "学富五车", Category.INSPIRE, "杜甫"),
        c("一勤天下无难事", "百忍堂中有太和", "天道酬勤", Category.INSPIRE),
        c("书田菽粟皆真味", "心地芝兰有异香", "书香满室", Category.STUDY),
        c("十年寒窗苦读日", "一朝金榜题名时", "金榜题名", Category.GRADUATION),
        c("鲤跃龙门添锦绣", "鹏程万里展宏图", "前程似锦", Category.GRADUATION),
        c("金榜题名光耀祖", "鹏程万里福盈门", "金榜题名", Category.GRADUATION),
        c("喜看庭前添玉树", "欣闻室内降麟儿", "喜得贵子", Category.BIRTH),
        c("门迎百福添丁喜", "户纳千祥满院春", "添丁之喜", Category.BIRTH),
        c("琴瑟和鸣鸳鸯比翼", "珠联璧合龙凤呈祥", "百年好合", Category.WEDDING),
        c("比翼双飞成大业", "同心共建好家园", "永结同心", Category.WEDDING),
        c("身健犹如松不老", "寿高恰似鹤长春", "福寿双全", Category.LONGEVITY),
        c("新居落成添吉庆", "华堂焕彩纳祥光", "乔迁之喜", Category.HOME),
        c("迁居喜遇春风暖", "创业欣逢旭日红", "安居乐业", Category.HOME),
        c("千门万户曈曈日", "总把新桃换旧符", "辞旧迎新", Category.SPRING, "王安石"),
        c("绿柳舒眉辞旧岁", "红桃开口贺新春", "喜迎新春", Category.SPRING),
        c("岁通盛世家家富", "人遇年华个个欢", "国泰民安", Category.SPRING),
        c("门迎春夏秋冬福", "户纳东西南北财", "五福临门", Category.SPRING),
        c("大地流金万家富", "春光普照一门新", "万象更新", Category.SPRING),
        c("生意兴隆添百福", "财源茂盛进千祥", "生意兴隆", Category.BUSINESS),
        c("一帆风顺财源广", "四季平安客似云", "开业大吉", Category.BUSINESS),
        c("开张喜遇千家客", "创业欣逢万里春", "开张大吉", Category.BUSINESS),
        c("货真价实人人赞", "店雅客多处处夸", "顾客盈门", Category.BUSINESS),
        c("好读书不求甚解", "勤学问每有会心", "学无止境", Category.STUDY),
        c("几卷好书传后代", "满园翠竹伴清风", "书香门第", Category.STUDY),
        c("书中乾坤大", "笔下天地宽", "翰墨飘香", Category.STUDY),
        c("百岁康强称大寿", "千秋健在乐长生", "寿比南山", Category.LONGEVITY),
        c("春秋不老松常翠", "日月长明鹤永年", "松鹤延年", Category.LONGEVITY),
        c("喜气盈门添贵子", "春风送暖到新家", "喜得贵子", Category.BIRTH),
        c("华堂新筑昌百代", "吉宅初成耀千秋", "乔迁之喜", Category.HOME),
        c("红烛高烧映喜字", "新人携手入华堂", "喜结良缘", Category.WEDDING),
        c("春风入户家家喜", "瑞气盈门处处欢", "喜迎新春", Category.SPRING),
        // 添丁
        c("喜得麟儿家业旺", "欣逢盛世福星高", "喜得贵子", Category.BIRTH),
        c("天赐麟儿家有庆", "门迎紫气福无疆", "弄璋之喜", Category.BIRTH),
        c("一枝新秀添春色", "满院欢声庆弄璋", "添丁之喜", Category.BIRTH),
    )

    fun byCategory(cat: Category) =
        if (cat == Category.ZODIAC) Zodiac.entries.flatMap { it.couplets } else all.filter { it.category == cat }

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
        Category.GRADUATION to listOf("金榜题名", "前程似锦", "学业有成", "鹏程万里"),
        Category.BIRTH to listOf("喜得贵子", "弄璋之喜", "添丁之喜", "麟趾呈祥"),
    )
}
