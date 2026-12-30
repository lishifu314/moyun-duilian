# 墨韵对联

安卓手机与平板通用的对联书写 App，原生 Kotlin + Jetpack Compose。

## 功能

- **灵感**：离线撰联（春联、婚联、寿联、商联、乔迁、书斋，按主题、关键字、藏头），结果全部经过格律检查；可选接入兼容 OpenAI 接口的大模型（DeepSeek、通义千问、Kimi、智谱等）做 AI 撰联、自由藏头、为上联对下联。内置公有领域的名联与传统春联。
- **创作**：输入上联、下联、横批即排版成图。五款书法字体（楷、行、行楷、草、宋韵），四种纸（万年红、洒金红、描金边、宣纸），三种墨（浓墨、泥金、朱砂），福字斗方（可倒贴），横批从右往左。实时平仄标注（○ 平 ● 仄 ◐ 可平可仄）和格律评分，支持新韵、古韵（入声归仄）。导出整幅到相册、分享，或分条导出上联、下联、横批、福字用于打印。
- **挥毫**：屏幕手写毛笔字。四种笔（小楷狼毫、中楷兼毫、大楷羊毫、斗笔），手写笔按压力、手指按速度变粗细，起笔顿、收笔出锋；墨量随书写消耗，墨少出现飞白，点砚台蘸墨；宣纸洇墨；田字格、米字格、九宫格；临摹范字；落款钤印；撤销、清空、保存、分享。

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

## 字体版权

字体均为 SIL Open Font License 1.1，可免费商用与分发，许可证见 `app/src/main/assets/fonts/licenses`。字体文件取自 Fontsource 的 Google Fonts 打包版，合并分片为 TTF，收录常用汉字约 7000 个，生僻字会回退到系统字体。

- Ma Shan Zheng（马善政楷书）
- Zhi Mang Xing（志莽行书）
- Long Cang（龙藏体）
- Liu Jian Mao Cao（刘建毛草）
- ZCOOL XiaoWei（站酷小薇）
