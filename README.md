# 墨韵对联

安卓手机与平板通用的对联书写 App，原生 Kotlin + Jetpack Compose。

## 功能

- **灵感**：离线撰联（春联、婚联、寿联、商联、乔迁、书斋、升学、添丁、生肖，按主题、关键字、藏头），结果全部经过格律检查；可选接入兼容 OpenAI 接口的大模型（DeepSeek、通义千问、Kimi、智谱等）做 AI 撰联、自由藏头、为上联对下联。内置公有领域的名联与传统春联。
- **创作**：对联贴在门上预览，可选双开大门（青砖门楼、门钉铺首、灯笼）、单扇户门、窗户、素底四种场景，并给出常见成品尺寸；按住任意一张对联或福字可拖到想贴的位置，一键复位。场景预设：新春、生肖（十二生肖各有春联，默认来年生肖）、乔迁新居、新婚、寿诞、开业、书房、升学、添丁、励志、名联。八款字体（楷、行、行楷、草、宋韵、文楷、粗宋、美术），四种纸，三种墨，福字斗方（可倒贴），横批从右往左。实时平仄标注和格律评分，支持新韵、古韵。门上可以换成自己在挥毫页写的字。导出整幅、分享，或分条导出用于打印。
- **挥毫**：上联、下联、横批、福字四张纸，在门型示意上点哪张就写哪张；按字数排格，不用调格子大小；整条看或逐字写。四种笔，手写笔按压力、手指按速度变粗细，笔头按物理模拟：笔尖先触纸、压下才铺开，笔尖拖在笔肚后，起笔尖、转折有棱、提笔出锋，按住不动墨慢慢洇开；墨量随书写消耗，墨少出现飞白，点砚台蘸墨；宣纸洇墨；田字格、米字格、九宫格；临摹范字或笔顺描红，可播放笔顺动画；落款钤印；墨宝面板可收起，留出整块纸书写。
- **实景**：打开相机对着自家门，或选一张门的照片，把对联叠上去，双指缩放、拖动对准门框，拍下效果图。
- **作品集**：存下排版和手写的字，随时打开接着改。
- **关于**：设置页里的「关于墨韵对联」显示版本、功能和字体版权；可检查发布页上的新版本并下载安装包，也能把本机装的这一版安装包直接分享给朋友。
- **红包与贺卡**：用当前对联做红包封面（957×1278）、横版或竖版贺卡，填称呼、祝福语、落款（自动刻成印章）。

## 流畅度

墨迹增量画在离屏位图上，每帧只贴图；读取 `MotionEvent` 历史点不丢点；按下时 `requestUnbufferedDispatch` 降低输入延迟；用 `androidx.input:input-motionprediction` 预测下一两帧笔迹。

## 结构

| 模块 | 内容 |
| --- | --- |
| `core` | 纯 Kotlin：平仄字典（pinyin4j + 常用入声字表）、格律检查、离线撰联、预设名联，带单元测试 |
| `app` | Android：Compose 界面、对联渲染器、毛笔引擎、AI 接口、导出 |

## 构建

```
./gradlew :core:test           # 格律与撰联单元测试
./gradlew :app:assembleDebug   # 调试版 APK
```

推送到 `main` 后 GitHub Actions 会自动编译，并在运行记录里提供调试版 APK 下载。

发布新版：改 `app/build.gradle.kts` 里的 `versionCode`、`versionName`，提交后打同名标签并推送（如 `git tag v0.4.0 && git push origin v0.4.0`），Actions 会把 APK 挂到 Releases。App 里的「检查更新」读取的是 Releases 的最新版，仓库公开时才能在不登录的情况下查到。

## 字体版权

字体均为 SIL Open Font License 1.1，可免费商用与分发，许可证见 `app/src/main/assets/fonts/licenses`。字体文件取自 Fontsource 的 Google Fonts 打包版，合并分片为 TTF，收录常用汉字约 7000 个，生僻字会回退到系统字体。

- Ma Shan Zheng（马善政楷书）
- Zhi Mang Xing（志莽行书）
- Long Cang（龙藏体）
- Liu Jian Mao Cao（刘建毛草）
- ZCOOL XiaoWei（站酷小薇）
- LXGW WenKai（霞鹜文楷）
- Noto Serif SC（思源宋体）
- ZCOOL QingKe HuangYou（站酷庆科黄油体）

笔顺数据来自 [hanzi-writer-data](https://github.com/chanind/hanzi-writer-data)，以 Arphic Public License 授权，许可证见 `app/src/main/assets/strokes/ARPHICPL.TXT`，收录 3774 个常用字。
