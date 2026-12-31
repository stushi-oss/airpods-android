# 首版原生折叠屏界面原型（prototype-v1）

> **历史文档，冻结于 v0.2.0。** 下文所有“当前”“原型”“演示”“可点”均描述 2026-12-30 的旧原型快照，不再描述仓库主线。主应用 `:app` 已于 v0.3.0 替换为真实 Android 公开能力版：模拟耳机、电量、曲目、进度、听音模式与实验页均已从产品源码和资源移除。当前范围与验证见 [公开能力版 v0.3.0](../product/public-v1.md)；这里的旧截图、命令、包名与演示状态只用于保留设计历史，不应作为现状或安装说明。

状态日期（历史快照）：2026-12-30。当时交付的是一个 Kotlin + Jetpack Compose 原生界面原型，不是可连接真实 AirPods 的蓝牙管家。该历史版本可安装调试 APK 为 `lilt-prototype-debug.apk`（版本 `0.2.0-prototype-debug`，包名 `app.airpodsandroid.manager.debug`）。

## 设计目标与取舍

v0.2.0 原型的品牌为“栖声 / Lilt”：暖纸色底、深墨绿信息面、青柠提示色、薄荷与珊瑚状态点继续保留，顶部以暖陶红耳窝托住深色声粒的定稿图标和双语锁装替换旧品牌标记。最终色值、几何与预览见 [brand-v2.md](brand-v2.md)。当时演示用的耳机和充电盒是自绘的几何“信号星座”；v0.3.0 主产品已移除这些模拟设备图和模拟电量。

界面优先回答三个问题：现在把声音送到哪里、演示耳机还剩多少模拟电量、我接下来能安全点什么。标准能力、实验能力和暂不建设的能力分层展示；“能做”只表示研究中有公开路径，不表示本原型已经接通。仿制 Apple 的一键开盖配对、在产品首屏堆实验开关、用灰色按钮假装禁用功能、用真实耳机名称和百分比包装假数据，都被主动放弃。

## 信息架构与形态对应

底部固定保留 `设备 / 实验 / 边界` 三个一级入口，所有形态使用相同的选中语义和排列顺序。这样旋转、展开或进入桌面形态后，用户不需要重新寻找导航位置。每帧顶部都有不可关闭的提示条：`原型演示 · 待真机验证`，旁边直接标出当前是真实姿态还是手动预览。

| 形态 | 信息布局 | 保留的操作语义 |
| --- | --- | --- |
| 窄直板，小于 720dp | 单列滚动。设备与音频路由卡先给出 A2DP 模拟连接、附近广播和私有控制三个独立链路，并在同一张卡里展示双耳、充电盒和电量；其下是播放器；首屏底部是醒目的“实验能力 · 仅演示”入口。 | 播放/暂停、上/下一首、拖动进度、进入实验。实验开关离开首屏，只通过明确入口进入。 |
| 展开内屏，宽度至少 720dp | 左栏是“设备与双耳”，用更大的星座图展示左右耳和充电盒；右栏是“当前媒体”，播放器与实验入口仍紧邻。 | 与窄屏复用同一个 `PlayerCard` 和行为回调，不因形状改变按钮含义。 |
| 桌面形态 | 上方承托品牌、演示提示、设备状态、双耳/盒可视化和电量；下方承托播放器、实验入口和一级导航。中间留出与 `FoldingFeature.bounds` 等高的空带，不把按钮压进转轴区域。 | 仍使用同一组播放、进度、导航和实验控件。下半区高度不足或字体放大时只滚动内容，导航保留在底部。 |

`PrototypeRoute` 用 `WindowInfoTracker.windowLayoutInfo(activity)` 读取 `FoldingFeature`。只有 `isSeparating == true`、`state == HALF_OPENED` 且 `orientation == HORIZONTAL` 时才判为真实桌面姿态；分类器位于 `PrototypeModels.kt`，由纯 JVM 测试覆盖。真实转轴的 `bounds` 换算成上下留白：上容器结束在 hinge 顶边，下容器从 hinge 底边开始，控件不会画进空带。自动布局在普通平面屏上按 720dp 阈值选窄屏或双栏。竖向半开的书本形态当前回落到宽度布局，没有单独做铰链避让。

手动预览不改变判定规则。顶部“形态”菜单和 Activity intent extra 都能选 `auto / compact / expanded / tabletop`；手动模式始终写作“预览”。桌面预览使用约 46% 高度的合成 24dp 空带，并固定显示“桌面预览 · 非真实转轴”，不会冒充折叠真机。

## 状态与交互

界面状态由 `PrototypeViewModel` 持有，写入 `SavedStateHandle`。播放状态、当前曲目、进度、听音模式、自动暂停开关、模拟佩戴状态、最近一次演示提示和一级入口都与布局预览分开保存。因此切换形态、进入实验、旋转或 Activity 重建后，已做的选择仍在。

实际可点行为包括：

- 播放/暂停，上一首/下一首，拖动演示曲目进度；曲目和艺人都是为原型虚构的演示内容。
- 在“降噪 ANC / 通透 / 自适应”之间单选切换。选中项同时有对勾、文字“已选”和边框；未选项写“可切换”，不只靠颜色。
- 开关“入耳自动暂停（演示）”，再点“模拟摘下耳塞”。若演示正在播放且开关开启，演示播放立刻暂停并显示结果提示；关闭开关时摘耳不会暂停。点“模拟戴回耳塞”不会偷偷自动恢复播放。
- 通过底部导航在设备、实验、边界之间切换，并从实验入口跳到实验页。
- 通过“形态”菜单或 `adb` extra 改变布局；数据状态保持。

关键按钮带动作化 content description，例如“暂停演示播放”“下一首演示曲目”；进度带说明；模式使用 `Role.RadioButton` 并带“已选择/未选择”状态；自动暂停使用 `Role.Switch` 并带“已开启/已关闭”；底部导航使用 `Role.Tab`。主要点击目标不小于 48dp，播放主按钮为 54–58dp。文字不设单行截断，卡片随字体放大增高，外层可滚动。

## 能力分级与降级

| 能力 | 第一版呈现 | 依据与降级 |
| --- | --- | --- |
| 系统配对引导、A2DP/HFP 连接与音频路由、播放与媒体键 | 基础层。设备卡和播放器展示完整入口语义，但写有“模拟”，本轮不发真实蓝牙或媒体写入。 | 研究中存在公开安卓路径，仍没有本任务的真机实证；因此界面可评审，不代表 APK 已实现。 |
| 电量、入耳、ANC、通透、自适应、自动入耳暂停 | 只在实验页可操作，所有模式和传感器结果都写“演示 / 待真机验证”。 | 电量/入耳可能是 BLE 粗读或私有 AACP，容易缺失、过期或错配；听音模式依赖私有协议和系统栈条件。 |
| 对话感知 | 锁定说明卡，没有开关，标注“暂不开放”。 | 现有证据不足以确认普通安卓可发布路径。 |
| 查找、固件更新、空间音频渲染、Siri/原生语音播报 | 只在“边界”页作为不可操作的研究说明出现，标注“暂不建设 / 未开放”。 | 分别受 Apple 账户服务、缺少公开安全更新链路、没有安卓 HRTF 闭环和 Apple 生态限制。 |

这些分级不替代研究文档，也不把任何 B/C 级线索升级成 E 级真机实证。

## 演示数据边界

“演示耳机 A”、左右耳 72%/68%、充电盒 80%、A2DP 路由、附近广播可见、私有控制未验证和各听音模式全部来自本地常量与纯 Kotlin reducer。APK 没有申请蓝牙权限，不导入 Bluetooth、BluetoothGatt、AudioManager 或 MediaSession 写入路径，不解析 Apple 广播，不打开 socket，不调用 AirPods 私有协议。模拟摘耳只改变内存中的 `isWorn`。

三条链路始终分开显示：音频设备卡写 `A2DP 已连接（模拟）`，广播写 `模拟可见`，私有控制写 `未验证`。实验页顶部警示写明“不连接或写入真实耳机”。真实转轴标志与手动预览标志也分开，因此模拟数据、模拟姿态和真机姿态不会被混为同一个结论。

## 运行

需要 JDK 17 与 Android SDK Platform 37.1、Build-Tools 37。工程自带 Gradle Wrapper（Gradle 9.9.1），使用 AGP 9.5.3、Kotlin 2.4.21、Compose BOM 2026.12.00；`minSdk 26`、`targetSdk 37`。没有本地包缓存时 Gradle 会从 Google Maven 与 Maven Central 解析依赖。

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon assembleDebug
```

调试 APK：`app/build/outputs/apk/debug/lilt-prototype-debug.apk`。安装后可手工使用顶部“形态”菜单，也可直接指定预览：

```sh
adb install -r app/build/outputs/apk/debug/lilt-prototype-debug.apk
adb shell am start -S -n app.airpodsandroid.manager.debug/app.airpodsandroid.manager.MainActivity --es preview expanded
```

`preview` 可取 `auto`、`compact`、`expanded`、`tabletop`。这个 extra 只改变布局选择，不重置播放器或实验状态。Android Studio 里也有 `CompactPrototypePreview`、`ExpandedPrototypePreview`、`TabletopPrototypePreview` 三个 Compose 预览，均为可替换入口。

## 验证与截图

本机实际使用 JDK 17.0.21、Gradle 9.9.1、Android SDK API 37、Build-Tools 37.0.0 和现有 `ncm37` AVD（普通 Pixel 8 形态，Android 17/API 37，1080×2400，420dpi）。它不是折叠屏设备。

实际执行并通过的命令：

```sh
./gradlew --no-daemon testDebugUnitTest assembleDebug --console=plain
./gradlew --no-daemon lintDebug --console=plain
./gradlew --no-daemon connectedDebugAndroidTest --console=plain
SKIP_BUILD=1 CAPTURE_DELAY=3 ./scripts/capture_prototype_screenshots.sh
```

结果：

- `testDebugUnitTest`：9 个测试通过，0 失败；覆盖 reducer 的播放/曲目/进度/模式/自动暂停和 720dp、真实 `HALF_OPENED` 分类。
- `connectedDebugAndroidTest`：在 `ncm37(AVD) - 17` 上 2 个 Compose 交互测试通过；实际点击播放、实验、模式、展开预览与导航，验证暂停状态保持；另一个测试实际触发模拟摘耳自动暂停。
- `lintDebug`：0 error，2 个提示性 warning（可选的 Gradle 9.9.4、window 1.5.1）。
- `assembleDebug`：成功，直接输出 13,741,237 字节的 `lilt-prototype-debug.apk`；最终 SHA-256 为 `c6eb06c08115d06ec74e5a49b85d701c403dcac4d610be0afc1c64686988c37a`。
- 另用 `font_scale=2.0` 在 360×800dp 窄屏重新启动最终品牌版本：双语顶部锁装、英文副标、警示条、连接状态与导航均完整换行，没有关键字段被截断；字体放大后首屏内容变长，需要滚动。检查后恢复 `font_scale=1.0` 与设备窗口尺寸。

截图脚本临时设置窗口尺寸和密度，用 `adb exec-out screencap` 获取真实 Compose 渲染，并在退出时恢复设备。三张图都来自普通非折叠 AVD，不是手工示意图：

| 文件 | 尺寸 / 密度 | 性质 | SHA-256 |
| --- | --- | --- | --- |
| `prototype-v1/compact.png` | 945×2100 / 420dpi，即 360×800dp | AVD 上的窄直板手动预览，真实渲染；英文系统环境显示 `Lilt｜栖声`。 | `fcaabbf768577ae726c1b8384deb1df0863cfc070b6f3a76ff0997c48520b7b4` |
| `prototype-v1/expanded.png` | 2100×1680 / 420dpi，即 800×640dp | AVD 上的展开内屏手动预览，真实渲染；没有物理折叠屏参与。 | `b985cbe52f42ef6b674f7933de94742e7c6b25d8d2e1af99cf0f85c98331cd28` |
| `prototype-v1/tabletop-preview.png` | 2100×1680 / 420dpi，即 800×640dp | AVD 上的桌面/半折叠预览，使用合成空带，清楚标注“非真实转轴”；不是真机折叠截图。 | `3f11702bebeed12e761fd9293ad8f0c5e9002392b9d80ba934d6c4fd9c05549e` |

当前没有真实可折叠设备，所以真实 `WindowManager/FoldingFeature` 路径只有编译和纯分类测试，未取得真机姿态渲染证据。待有设备时，去掉 `preview` extra 或传 `auto`，用同一命令截图，再把实机姿态截图另存；不要覆盖这张桌面预览并改名为真机截图。

## 已知限制

- 本轮没有真实蓝牙读写、音频播放、权限申请、系统配对跳转或 MediaSession 接管；播放器只是状态演示，进度也不会随真实时间自动走。
- 桌面布局只识别隔开的横向 `HALF_OPENED`；竖向半开、悬停窗口、多窗口和双屏形态未专项设计。
- 真实铰链很靠上、屏幕很矮或系统字体倍率很高时，上下区域各自滚动；这是保证不截断与不进空带的降级方式。
- 数据是固定演示值，没有从广播恢复旧值、失败态注入、真实型号选择或权限拒绝流程；这些应在接入真实数据源时用显式状态机补齐。
- 界面正文仍为中文；应用名、顶部主辅字标和短副标提供中英文资源。release 未混淆也未配置发布签名，当前产物是本地评审用 debug APK。

## 需要 owner 决定的产品问题

1. 首台参考组合是否锁定研究建议的 Android 17 真机 + AirPods Pro 2 USB-C？无 root AACP 连通性的结论会决定“实验能力”是普通功能预览，还是只存在于专用研究构建。
2. 实验能力在真实版是否默认关闭并按“型号 + 固件 + Android build + 是否 root”白名单解锁？尤其在出现重连无声、爆音等风险报告后，谁有权限打开写入开关，失败时如何引导恢复？
3. 基础媒体控制的产品范围是应用内自带演示播放器，还是通过系统媒体键控制当前会话？两者权限、后台限制和用户预期不同，应决定后再替换本轮 reducer。
4. 在电量与入耳尚无真机证据前，消费版主屏是否保留“不可用”说明区，还是仅在收到可靠样本时出现电池卡？本原型为了评审首屏信息层级而固定展示模拟电量。
5. 真实折叠屏上，转轴空带之外是否还需要额外安全边距，以及桌面形态下半区内容很多时应固定播放器还是允许整区滚动？需要在真机上用握持和误触测试决定。
6. 对于查找、固件更新、空间音频等没有路径的功能，最终产品是只在能力说明页解释，还是彻底不展示？本轮选择解释但不提供可操作控件，避免制造错误预期。
