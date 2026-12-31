# 栖声（Lilt）：Android 公开能力版 AirPods 管家

栖声是面向 Android 8.0+ 的原生应用。当前主应用 `:app` 已从演示原型改为**真实公开能力版**：通过 Android 公开 API 读取系统已绑定的音频设备、绑定状态、A2DP/HFP Profile、系统媒体与通信路由，并打开系统配对入口、向当前系统媒体会话发送播放/暂停与切歌键。

品牌沿用暖纸、墨绿、青柠、暖陶和「栖声 / Lilt」双语锁装。界面不再出现虚构耳机、电量百分比、曲目、进度、模拟连接或听音模式开关。公开 API 无法可靠提供的精确电量、入耳/佩戴、ANC、通透、自适应和对话感知只出现在“支持范围”说明中，不提供可操作控件。

## 当前构建

- 产品模块：[`:app`](app/)，命名空间与 release 包名 `app.airpodsandroid.manager`，debug 包名追加 `.debug`，便于覆盖旧调试安装。
- 版本：`0.3.0`，`versionCode=3`；debug 版本名自动追加 `-debug`。
- 调试 APK：`app/build/outputs/apk/debug/lilt-debug.apk`。
- release APK：维护者提供 `LILT_RELEASE_STORE_FILE`、`LILT_RELEASE_STORE_PASSWORD`、`LILT_RELEASE_KEY_ALIAS`、`LILT_RELEASE_KEY_PASSWORD` 四个环境变量后，由 `assembleRelease` 输出 `app/build/outputs/apk/release/lilt-release.apk`；仓库不保存任何密钥。
- 可安装的公开能力版：[下载 `lilt-debug.apk`](https://github.com/stushi-oss/airpods-android/releases/download/v0.3.0-public/lilt-debug.apk)，或查看 [v0.3.0 发布记录](https://github.com/stushi-oss/airpods-android/releases/tag/v0.3.0-public)。这是使用 Android Debug 证书签名、供直接真机验收的预发布包；正式发布仍由维护者环境变量提供 release 签名。GitHub 上的 [v0.2.0-prototype 发布记录](https://github.com/stushi-oss/airpods-android/releases/tag/v0.2.0-prototype) 与旧证书签名 APK 只属于历史原型。

当前产品范围、权限原因、状态含义、验证结果与 Pro 3 验收步骤见 [公开能力版 v0.3.0](docs/product/public-v1.md)。

## 核心可行性实验（非产品）

为验证 Pro 3 的电量与听音模式能否在 Android 17 无 root 下读取，本仓库包含隔离实验模块 [`:corelab`](corelab/) 和[核心可行性报告](docs/research/pro3-core-feasibility.md)。它不属于主产品，`minSdk/targetSdk` 都是 37，只调用 Android 17 公开 L2CAP API，默认仅发送握手和通知订阅，不写听音模式、不请求密钥、无 INTERNET；所有记录只在进程内存。

[下载 `lilt-corelab-debug.apk` v0.1.3](https://github.com/stushi-oss/airpods-android/releases/download/v0.1.3-corelab/lilt-corelab-debug.apk) · [实验发布记录](https://github.com/stushi-oss/airpods-android/releases/tag/v0.1.3-corelab)。这是 debug 签名的研究预发布包。v0.1.3 与 AOSP/荣耀结果已确认：API 37 公开 settings 不接受经典 L2CAP PSM `0x1001`，因此该包只固定公开边界，不是可用的电量或听音模式功能。

## 本版实际做什么

1. **权限与真实状态**：Android 12+ 仅申请 `BLUETOOTH_CONNECT`；Android 8–11 使用清单中设有 `maxSdkVersion=30` 的旧版 `BLUETOOTH`。不声明互联网、位置、蓝牙扫描或后台扫描权限。权限页区分首次请求、可再次询问、系统不再询问与进入应用设置。
2. **系统配对引导**：按钮直接打开系统蓝牙设置；无绑定设备、蓝牙关闭、无适配器与读取失败各有真实页面。发现、配对和连接由 Android 系统完成，不声称提供 Apple 一键配对。
3. **设备与连接**：前台打开 A2DP/HFP profile proxy，读取 `getBondedDevices()`；以设备类别、活动 Profile 和 AirPods 名称补充识别音频设备，因此改名后仍可按音频类别保留。多个音频设备可手动选择；初次或未固定选择时优先已连接设备，再考虑 AirPods 名称。
4. **音频路由**：Android 13+ 用 `AudioManager.getAudioDevicesForAttributes` 查询媒体输出，Android 12+ 用 `getCommunicationDevice()` 查询通信输出；旧版老实显示已连接输出候选，并说明不能确认当前路由。Profile、媒体路由与通话路由分开展示。
5. **真实媒体键**：播放/暂停、上一首、下一首都通过 `AudioManager.dispatchMediaKeyEvent` 成对发送 DOWN/UP，反馈只说明系统调用已发送，不假装掌握外部播放器的曲目、播放状态或响应结果。
6. **资源释放**：Activity 进入前台时注册系统广播、Profile proxy、音频设备 callback 与通信路由 listener；`onStop` 与 ViewModel 清理时释放。Composable 只消费 `StateFlow` 状态，不注册系统 receiver。

## 构建与验证

需要 JDK 17、Android SDK Platform 37.1 与 Build-Tools 37：

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew --no-daemon :app:connectedDebugAndroidTest  # 需已启动 Android 设备或 AVD
```

自动化测试用假权限、假蓝牙源、假路由与假媒体传输验证状态和 Compose 页面，不依赖模拟器或真机蓝牙。实际 AVD smoke 只证明权限契约、系统调用、模拟器空绑定与内置扬声器路由，不能替代 AirPods Pro 3 真机证据。当前验证结果记录在产品文档中。

紧凑、展开和模拟桌面截图在 [docs/product/public-v1](docs/product/public-v1/)；可用 `scripts/capture_product_screenshots.sh` 重拍。桌面图通过调试 layout extra 合成转轴空带，不是折叠真机截图。

## 工程与历史资料

- 独立工程诊断器 [`:probe`](probe/) 仍保留原包名 `app.airpodsandroid.probe`、原用途与产物 `lilt-probe-debug.apk`，不参与主产品 UI 或权限声明。它用于原始环境、绑定、BLE 与媒体回调取证；验证记录见 [probe-v1.md](docs/validation/probe-v1.md)。
- [首版原型设计（历史 v0.2.0）](docs/design/prototype-v1.md) 记录旧的模拟界面、实验开关与布局取舍；其中演示行为已被当前 `:app` 替换，截图与数据只作为历史资料保留。
- [品牌与图标定稿](docs/design/brand-v2.md) 的色值、图标几何与中英文体系继续有效；文中旧原型截图和文案按 v0.2.0 历史理解。
- [Android AirPods 能力矩阵](docs/research/android-airpods-capability-matrix.md) 与 [真机验证手册](docs/research/validation-playbook.md) 保留公开 API、私有协议条件和 Pro 3 取证规程。
- [本次环境清点](docs/research/evidence/environment-2026-12-30.md) 记录当时的 SDK、ADB、AVD 与工具基线。

## 许可证

本项目采用 [MIT License](LICENSE)。
