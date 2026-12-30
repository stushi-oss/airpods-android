# 栖声（Lilt）：AirPods 安卓能力边界研究与界面原型

本项目研究普通安卓手机在没有 root、没有 Apple 设备协作时，究竟能读取和控制 AirPods 的哪些功能，并据此制作原生 Android 折叠屏界面原型。界面原型的品牌为「栖声 / Lilt」。研究与界面原型严格分层：APK 可以评审、安装和交互，但只使用本地演示数据，不连接或写入真实 AirPods，不申请蓝牙权限，也不是可发布的产品控制功能。

截至 2026-12-30，本机只有安卓 SDK、模拟器和抓包基础工具，没有真实 AirPods + 安卓真机的本次实证。研究结论把 Android 官方 API、Apple 产品声明、开源实现、公开 issue 和本地可复现实验分开；模拟器、开源 README 与营销页面都不计为真机验证。界面原型的设备与实验状态全部持久标明“原型演示 · 待真机验证”。

## 下载 APK

[下载 `lilt-prototype-release.apk`](https://github.com/stushi-oss/airpods-android/releases/download/v0.2.0-prototype/lilt-prototype-release.apk)，或查看 [v0.2.0-prototype 发布记录](https://github.com/stushi-oss/airpods-android/releases/tag/v0.2.0-prototype)。公开 APK 由 `release` 构建变体生成，使用独立 release 证书签名；包名 `app.airpodsandroid.manager`，版本 `0.2.0-prototype`，支持 Android 8.0+。它仍是只使用演示数据的界面原型，不连接或写入真实 AirPods。

APK SHA-256：`0dc21faf945fb98b42d7e557b295237220f17681abd11c0ac060798a51fb3125`。

## 工程入口

- 原生工程：Kotlin + Jetpack Compose，`minSdk 26`、`targetSdk 37`，Gradle Wrapper 9.9.1、AGP 9.5.3、Kotlin 2.4.21。入口在 [app](app/)，包名与命名空间为 `app.airpodsandroid.manager`；debug 构建带 `.debug` 后缀。
- 首版设计说明：[prototype-v1.md](docs/design/prototype-v1.md)，包含设计取舍、信息架构、三种形态、能力降级、演示边界、验证、限制和待决产品问题。
- 品牌与图标定稿：[brand-v2.md](docs/design/brand-v2.md)，记录「栖声 / Lilt」双语体系、最终色值与几何、adaptive icon 和单色策略、产物命名及重建方法；真实预览与启动器截图在 [docs/design/brand-v2](docs/design/brand-v2/)。
- 真实渲染截图：[docs/design/prototype-v1](docs/design/prototype-v1/)。`compact.png` 与 `expanded.png` 是普通 AVD 上的 Compose 渲染预览；`tabletop-preview.png` 明确是非真实转轴的桌面预览，不是折叠真机截图。
- 交互边界：可切换播放状态、演示曲目与进度、ANC/通透/自适应、入耳自动暂停和页面；折叠形态变化不会重置这些状态。查找、固件更新、空间音频渲染等没有可靠安卓路径的功能只出现在不可操作的能力边界说明里。

构建和测试使用 JDK 17 与 Android SDK Platform 37.1 / Build-Tools 37：

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon assembleDebug
./gradlew --no-daemon testDebugUnitTest lintDebug
./gradlew --no-daemon connectedDebugAndroidTest  # 需要已启动的设备或 AVD
```

调试 APK 由 Gradle/AGP 的变体命名直接输出到 `app/build/outputs/apk/debug/lilt-prototype-debug.apk`。现有普通非折叠 AVD 上可运行 `SKIP_BUILD=1 scripts/capture_prototype_screenshots.sh` 重拍截图；脚本会临时覆盖窗口尺寸并在退出时恢复。真实 `WindowManager.FoldingFeature` 横向半开判定已实现并由单元测试覆盖，但本轮没有折叠真机实证。

维护者签名 `release` 构建时，通过 `LILT_RELEASE_STORE_FILE`、`LILT_RELEASE_STORE_PASSWORD`、`LILT_RELEASE_KEY_ALIAS`、`LILT_RELEASE_KEY_PASSWORD` 四个环境变量提供自己的密钥信息，再执行 `./gradlew --no-daemon assembleRelease`；密钥和密码不进入仓库。签名构建直接输出 `app/build/outputs/apk/release/lilt-prototype-release.apk`，不设置这四个变量时 Gradle 不会使用调试密钥冒充发布签名。

独立工程诊断模块 [probe](probe/) 与演示原型并存，包名 `app.airpodsandroid.probe`、minSdk 31、target/compile SDK 37。它只调用公开 Android API，进行权限/环境、绑定/Profile/路由、未过滤 BLE 原始观察、真实媒体键收发和脱敏 JSON 导出；不连接 GATT、不写耳机、不联网。调试产物为 `probe/build/outputs/apk/debug/lilt-probe-debug.apk`。实现、Android 17 AVD smoke test、Pro 3 首轮顺序与证据边界见 [probe-v1.md](docs/validation/probe-v1.md)；目前仍没有真机 AirPods 结果。

## 文档入口

- [安卓可读取与控制的能力矩阵](docs/research/android-airpods-capability-matrix.md)：逐能力判断“能、可能能但有条件、不能、未知”，按 AirPods 代际与型号列出边界、失败方式、证据等级和原始来源。
- [真机验证手册](docs/research/validation-playbook.md)：设备与工具、日志字段、只读顺序、受控写入、Apple 对照、成功/失败信号、脱敏和原始证据保存。
- [本次环境只读清点](docs/research/evidence/environment-2026-12-30.md)：本机 SDK、ADB、AVD、抓包工具和未完成事项。
- [首版原型设计与验证](docs/design/prototype-v1.md)：界面、自适应形态、演示数据边界和实际验证记录。
- [栖声 / Lilt 品牌与图标](docs/design/brand-v2.md)：名称与词义、字标、最终图标色值和几何、单色策略、预览与 APK 验证。

## 当前工程判断

标准蓝牙路径适合作为首版基础：系统协作配对、A2DP/HFP 连接与音频路由、MediaSession 媒体键和本机播放控制。详细电量、入耳、降噪、通透、空间音频等主要落在 Apple 私有协议或 Apple 服务内；其中已有逆向源码的功能仍只具备条件性证据，不能直接变成普通 APK 的产品承诺。下一轮最值得做的是在一台 Android 17 真机和已知固件的 AirPods Pro 2 USB-C 上，把标准音频基线与无 root AACP 连通性放进同一组 HCI/Apple 对照实验。

## 许可证

本项目采用 [MIT License](LICENSE)。
