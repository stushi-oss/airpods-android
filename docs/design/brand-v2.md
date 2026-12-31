# 栖声 / Lilt：品牌与图标定稿

> **适用范围说明。** 品牌名称、色值、图标几何与双语体系仍是 v0.3.0 当前产品采用的定稿；本文记录的部分截图、副标、产物名与“原型”描述来自 2026-12-30 的 v0.2.0 历史快照。主应用现已改为 [真实公开能力版](../product/public-v1.md)，顶部副标不再含“界面原型”，debug 产物为 `lilt-debug.apk`，并移除了模拟设备与电量。下文旧原型状态不描述当前行为。

状态日期：2026-12-30。本方案由 owner 确认名称、图标方向与产物名，当时只落地品牌与图标，不扩大 v0.2.0 原型的蓝牙、数据或交互范围。

## 名称与双语字标

- 中文主产品名是 **栖声**，默认资源与中文环境中的应用名为「栖声」。
- 英文主品牌是 **Lilt**，是真实英文词，读 `/lɪlt/`，指声音或旋律轻盈、有节奏地起伏。英文环境中的应用名与主字标为 `Lilt`，不使用拼音英文名。
- `Where sound rests.` 是确认过的英文副标语，保留为后续品牌物料可用的短句。v0.2.0 历史原型顶部曾显示「AirPods 安卓管家 · 界面原型」或英文对应文案；v0.3.0 已改成「AirPods 安卓管家」与 “AirPods companion for Android”。
- 顶部品牌锁装由新图标、主字标、暖陶红细分隔和辅助字标组成。默认中文资源显示「栖声｜Lilt」，英文资源显示「Lilt｜栖声」。`Lilt` 使用较深的陶红文字色 `#8F3F33`，在暖纸底色上保持清楚，同时不与青柠提示色争夺注意力。
- 应用内品牌图直接使用生产矢量 `ic_launcher_foreground.xml`，因此 40dp 顶部锁装、48dp 图标预览与系统启动器图标的耳窝、声粒、金色高光和气息保持一致。

默认 `values/strings.xml` 提供 `app_name=栖声`、`brand_name=栖声`、`brand_auxiliary=Lilt`；`values-en/strings.xml` 提供 `app_name=Lilt`、`brand_name=Lilt`、`brand_auxiliary=栖声`。v0.2.0 历史副标为 `AirPods companion · UI prototype` / `AirPods 安卓管家 · 界面原型`；v0.3.0 当前副标为 `AirPods companion for Android` / `AirPods 安卓管家`。系统标签由 `aapt2` 实测为默认「栖声」、`en` 为 `Lilt`。

## 图标概念

方向 B 被实现为暖陶色底上的奶油色开放式耳窝，托住一枚深墨绿色水滴声粒；声粒左上有暖金色高光，耳窝上方两侧各有一小段暖金色气息。它用「声音落下，有一处温柔接住它」的意象表达品牌，没有改为耳机正面、旧圆环或文字徽标。概念板上的占位字、文件示意和流程说明均未进入产品。

最终颜色定义在 `app/src/main/res/values/colors.xml`：

| 角色 | 色值 | 使用位置 |
| --- | --- | --- |
| 暖陶红 | `#C65A46` | adaptive icon 背景、顶部品牌图标底、字标分隔线 |
| 奶油 | `#FFF0D8` | 耳窝，9.6 单位圆头描边 |
| 深墨绿 | `#123034` | 水滴状声粒与单色遮罩中的负形基准 |
| 暖金 | `#FFD27D` | 声粒高光与两段气息 |
| 深陶红 | `#8F3F33` | 暖纸底上的辅助字标文字；只用于界面，不改变图标四色 |

## 几何与光学校正

图标以 `108 × 108` 为绘制层，启动器实际可见的是中央 `72 × 72`（坐标 `18..90`）；关键形全部收敛到中心 `(54, 54)`、半径 33 的 adaptive icon 安全圆内。

- 耳窝是中心线从 `(35, 44.2)` 下行、在 `(54, 79.6)` 形成托底、再回到 `(73, 44.2)` 的开放 U 形三次贝塞尔路径；圆头圆角描边为 9.6 单位。它没有闭合，也没有连接气息。
- 声粒是顶端 `(54, 38.2)`、最宽约 22.6 单位、底端 `(54, 71.8)` 的水滴；与耳窝内缘保留约 3 单位间隔。高光圆心为 `(50.2, 57)`、半径 2.6，偏左上的位置让水滴有光落入的方向感。
- 两段气息中心线分别为 `(34, 34.8) → (34, 30)` 与镜像的 `(74, 34.8) → (74, 30)`，中间向外轻弯约 1.2 单位，圆头描边宽 4 单位。气息下缘与耳窝圆帽保留约 2.6 单位的名义间隔，避免在小尺寸黏成一块。
- 按 48px 显示换算，耳窝约 6.4px、气息约 2.7px、高光圆直径约 3.5px。初稿在 432px 审阅时线条偏厚、气息几乎碰到圆帽，定稿收细耳窝与气息并上移、外移；原生 48px 放大逐像素检查后，两段金色气息仍各自可分，高光仍是一粒可见的暖金点。

最终路径与颜色以 `app/src/main/res/drawable/ic_launcher_background.xml`、`ic_launcher_foreground.xml` 和 `ic_launcher_monochrome.xml` 为准。

## Adaptive icon 与单色策略

- `mipmap-anydpi/ic_launcher.xml` 提供最低 API 26–32 可用的背景和前景；`mipmap-anydpi-v33/ic_launcher.xml` 在 Android 13+ 增加单色层。两层配置引用同一组最终 drawable，避免旧系统解析尚不存在的新标签。
- 背景是铺满 108 单位画布的暖陶红；前景只画耳窝、声粒、高光和气息。所有关键形都在 66 单位直径安全区内，因此圆形、圆角方形与 squircle 遮罩只改变外轮廓，不截断识别元素。
- 单色层不是彩色前景直接充数：它用单一不透明遮罩保留耳窝与两段气息，声粒用 `evenOdd` 挖出真实透明的圆形高光孔。系统只负责按壁纸选取前景和背景颜色，轮廓与负形不会丢失。
- 已在 API 37 的 `ncm37` AVD 上安装最终 debug APK。Pixel Launcher 应用抽屉显示普通彩色圆形图标与英文标签 `Lilt`；启动器随后在主页坞区给出了系统着色后的单色 themed icon，实机截图保存为 `lilt-themed-launcher-ncm37.png`。

## 最终预览与核验

`docs/design/brand-v2/` 中的生成图不是概念板截图。`scripts/render_brand_icons.py` 直接解析最终 Android 矢量 XML 的颜色、路径、线宽与端点，在中央 72 单位可见窗口中套用三种遮罩；`scripts/render_svg_batch.cjs` 用 resvg 光栅化。

- `lilt-icon-preview.png`：普通主图标总览，圆形、圆角方形、squircle 各含 48px、96px、432px 原生尺寸。
- `lilt-icon-{circle,rounded-square,squircle}-{48,96,432}.png`：9 张独立透明背景主图标。
- `lilt-themed-icon-preview.png`：Android 13+ 单色层总览，用模拟 Material You 陶色配色显示；真实系统配色由启动器选择。
- `lilt-themed-{circle,rounded-square,squircle}-{48,96,432}.png`：9 张独立单色预览，几何来自 `ic_launcher_monochrome.xml`。
- `lilt-launcher-ncm37.png`：API 37 Pixel Launcher 应用抽屉的真实系统截图，可见最终彩色图标和 `Lilt` 标签。
- `lilt-themed-launcher-ncm37.png`：同一 AVD 主页的真实系统截图，可见启动器实际选择的 themed icon；不把模拟配色冒充系统配色。

主预览总览 SHA-256 为 `27bb5b4597049b44a3792ffc9b825518a6d3cd0cb7ceddc12cd8b2f784423672`，单色预览总览为 `41942654378b8f0423a8017da4c152d25a028ba9bfd89590ead698d594b91307`。`lilt-launcher-ncm37.png` 与 `lilt-themed-launcher-ncm37.png` 的 SHA-256 分别为 `f3e19d07dd2f704679074794ee0f54dd89e7a0fdfe0579ae50aa1fc4b8d06777` 与 `d485a92f7041d9f73f4883668a0e01dcd7e11c7c1eb7f734259e59acd6a01f10`。

普通 AVD 上的原型界面也已由最终 APK 重拍。系统语言为英文时顶部完整显示 `Lilt｜栖声`，中文默认资源则显示 `栖声｜Lilt`；三张图中都不再出现旧字标、拼音占位或概念板文字。界面功能与形态提示保持原文语义，截图仍明确是手动原型预览。

## 旧命名清理与产物

已替换 Manifest 应用标签、顶部品牌字标、旧圆环品牌图、旧颜色资源、文案与当前设计文档引用。`namespace` 与 `applicationId` 保持 `app.airpodsandroid.manager`，debug 仍自动加 `.debug` 后缀，避免破坏覆盖安装和既有测试。功能 reducer、演示数据、能力边界、交互语义、可访问性标签与折叠判断未改。

版本提升为 `versionCode=2`、`versionName=0.2.0-prototype`，debug 完整版本为 `0.2.0-prototype-debug`。`app/build.gradle.kts` 使用 Gradle 标准 `base.archivesName.set("lilt-prototype")` 交给 AGP 生成变体文件名，debug 构建直接输出 `app/build/outputs/apk/debug/lilt-prototype-debug.apk`，没有 README 别名、`mv` 或复制脚本。

工程验证用 debug APK 为 13,741,237 字节，SHA-256 为 `c6eb06c08115d06ec74e5a49b85d701c403dcac4d610be0afc1c64686988c37a`。它的 `aapt2 dump badging` 摘要：

```text
package: name='app.airpodsandroid.manager.debug' versionCode='2' versionName='0.2.0-prototype-debug'
application-label:'栖声'
application-label-en:'Lilt'
application-label-zh-CN:'栖声'
application-icon-160:'res/mipmap-anydpi-v33/ic_launcher.xml'
launchable-activity: name='app.airpodsandroid.manager.MainActivity'
```

公开下载使用另外构建并签名的 release 变体：`app/build/outputs/apk/release/lilt-prototype-release.apk`，包名 `app.airpodsandroid.manager`，版本 `0.2.0-prototype`，大小 9,254,264 字节，SHA-256 为 `0dc21faf945fb98b42d7e557b295237220f17681abd11c0ac060798a51fb3125`。`apksigner` 验证 APK Signature Scheme v2 通过，签名证书 DN 为 `CN=Lilt Android Prototype, O=stushi-oss`，证书 SHA-256 为 `b885c744e5f6298ae5c369907e4e6808710e1a701522352f10dd67b2cdbc2344`。该包已在 `ncm37(AVD) - 17` 上实际安装并冷启动到设备页；签名密钥只保存在维护者本机，不进入仓库或 Release。

最终验证：JVM 单元测试 9 个通过；`lintDebug` 0 error、3 个提示性 warning（Gradle 9.9.4、window 1.5.1，以及对基础 adaptive icon 未写单色标签的静态提示；实际单色层由 API 33 专用资源提供）；`assembleDebug` 成功；`connectedDebugAndroidTest` 在 `ncm37(AVD) - 17` 上 2 个 Compose 交互测试通过；三张 `prototype-v1` AVD 渲染已更新。真实折叠屏与 AirPods 真机结论仍保持“待验证”，本轮系统截图只证明普通模拟器的启动器渲染。

## 重建方法

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug

# 预览只依赖最终矢量 XML；resvg 是预览工具，不参与 APK。
npm install --prefix /tmp/lilt-resvg @resvg/resvg-js@2.6.2 --no-audit --no-fund
LILT_RESVG_MODULE=/tmp/lilt-resvg/node_modules/@resvg/resvg-js \
  python3 scripts/render_brand_icons.py

# 有多台在线设备时显式选目标 AVD。
ANDROID_SERIAL=emulator-5554 SKIP_BUILD=1 \
  scripts/capture_prototype_screenshots.sh
```
