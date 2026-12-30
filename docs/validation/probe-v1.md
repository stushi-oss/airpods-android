# Lilt 真机只读诊断探针 v1

版本：2026-12-31。工程入口为独立的 [`:probe`](../../probe/)，包名与 applicationId 均为 `app.airpodsandroid.probe`，可与 `:app` 的界面原型同时安装。本页记录第一版工程实现、构建与 Android 17 模拟器 smoke test；**当前没有 Android 17 真机 + AirPods Pro 3 的实测结果，不能把本页标为真机实证**。

界面首屏与导出页都固定显示“只读诊断 · 不写入耳机”。应用只调用 Android 公开蓝牙、音频和 MediaSession API；没有 root、反射、隐藏蓝牙构造器、GATT 连接/写入、L2CAP、AACP、固件或耳机控制命令，也没有网络、存储、麦克风或后台服务权限。

## 产物与复现

在仓库根目录执行：

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon :probe:assembleDebug
./gradlew --no-daemon :probe:testDebugUnitTest :probe:lintDebug
```

AGP 的 variant 输出命名为 `lilt-probe-debug.apk`，没有复制或改名步骤：

| 项目 | 本轮值 |
| --- | --- |
| APK | `probe/build/outputs/apk/debug/lilt-probe-debug.apk` |
| 大小 | 7,258,633 字节 |
| SHA-256 | `c60a99d0cf74e57b054b2718adbab0155a927f8fa6283df82e3dfe6c2a0d661e` |
| 包名 / 标签 | `app.airpodsandroid.probe` / `Lilt 只读探针` |
| 版本 | `0.1.0` (versionCode 1) |
| SDK | min 31 / target 37 / compile 37.1 |
| 构建工具 | Gradle Wrapper 9.9.1、AGP 9.5.3、JDK 17、Build-Tools 37.0.0 |
| 签名 | debug key；APK Signature Scheme v2 验证通过 |

实际验证命令：

```sh
SDK="$HOME/Library/Android/sdk"
"$SDK/build-tools/37.0.0/aapt2" dump badging probe/build/outputs/apk/debug/lilt-probe-debug.apk
"$SDK/build-tools/37.0.0/aapt2" dump permissions probe/build/outputs/apk/debug/lilt-probe-debug.apk
"$SDK/build-tools/37.0.0/apksigner" verify --verbose --print-certs probe/build/outputs/apk/debug/lilt-probe-debug.apk
shasum -a 256 probe/build/outputs/apk/debug/lilt-probe-debug.apk
```

结果：badging 读到 `minSdkVersion:'31'`、`targetSdkVersion:'37'`、标签“Lilt 只读探针”；`aapt2 dump permissions` 只有 `BLUETOOTH_SCAN`、`BLUETOOTH_CONNECT`、`ACCESS_COARSE_LOCATION`、`ACCESS_FINE_LOCATION`，以及 androidx.core 自动加入的 `app.airpodsandroid.probe.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` 签名级内部权限。清单树和 badging 均没有 `INTERNET`，也没有 `usesPermissionFlags="neverForLocation"`。APK 为 Android Debug 证书的 v2 签名；证书摘要与完整工具输出保存在本轮交付记录中，可用上列命令重建。

`:probe:testDebugUnitTest` 的 16 个 JVM 用例通过；`:probe:lintDebug` 通过且报告无错误；`:app:testDebugUnitTest :app:assembleDebug` 也通过，原原型模块的代码与依赖未改。单测覆盖 AD 结构与本地名清零、Apple 原始值及长度、地址别名并发稳定、状态/错误/按键映射、JSON 转义、危险字段拒绝、MAC 形态二次脱敏、事件上限与导出 schema，以及系统栏/cutout/IME 的视口 inset 合并。

## 权限为什么是这四个

2026-12-31 核对了 Android 官方[蓝牙权限说明](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)、[ScanRecord API](https://developer.android.com/reference/android/bluetooth/le/ScanRecord) 与本机 Platform 37.1 的公开 API 签名。

- `BLUETOOTH_SCAN` 与 `BLUETOOTH_CONNECT` 是 Android 12+ 的运行时权限，分别用于 BLE 扫描、读取绑定/Profile 状态。探针在用户点“申请所需权限”后才调用 `requestPermissions`；`onRequestPermissionsResult` 记录本次请求结果，界面始终重新读取 `checkSelfPermission` 的真实状态。拒绝后显示未授予；第二次不再询问时显示“本次运行不再询问”，按钮变为“打开应用设置”。
- 官方文档明确说明：给 `BLUETOOTH_SCAN` 加 `neverForLocation` 会过滤部分 BLE beacon。Apple 的厂商广播本来就可能是定位基础设施之外的 beacon 形态，任务又要求不静默过滤 `0x004C`，所以探针**不声明** `neverForLocation`。
- 未使用 `neverForLocation` 时，为取得未过滤扫描结果声明 `ACCESS_FINE_LOCATION`。Android 12+ 又要求请求 FINE 时同一运行时请求同时包含 `ACCESS_COARSE_LOCATION`，Lint 的 `CoarseFineLocation` 也验证了这一点；故四项一起请求。用户只给“大致位置”时 FINE 仍未授予，探针显示缺少精确位置并拒绝启动扫描，不把粗略位置当作足够证据。
- 探针不调用获得坐标或位置推断的 API。它只读 `LocationManager.isLocationEnabled` 这个系统开关，用来提示“关闭时未过滤扫描可能返回空结果”。清单没有后台位置，也没有 `neverForLocation` 来换取少一项权限。

界面同时显示厂商、型号、Android release/SDK、应用版本、适配器开关/状态、BLE 是否可用和四项权限的实际授予状态。蓝牙关闭、无适配器、扫描器为 null、缺少权限、系统拒绝 `startScan` 与 `ScanCallback.onScanFailed` 分别显示并写事件。屏幕常亮和前台的限制来自本轮设计：Activity 的 `onStop` 主动 `stopScan` 并释放 MediaSession，不申请前台服务。

## 每项能力实际读的是什么

| 能力 | 公开调用 | 证据含义与边界 |
| --- | --- | --- |
| 绑定/Profile | `BluetoothManager.adapter`、`getBondedDevices`、`getProfileProxy`、`BluetoothA2dp.getConnectionState`、`BluetoothHeadset.getConnectionState/isAudioConnected` | 显示 C1、C2… 会话别名和去除私有名的名称提示；保留绑定、A2DP、HFP、SCO 音频四组独立信号。数字只表示系统 Profile 状态，不能证明耳机真的出声或麦克风真的采到声音。Activity 前景期间才打开 proxy，退出时 `closeProfileProxy`。 |
| 动态蓝牙事件 | `ACTION_STATE_CHANGED`、`ACTION_BOND_STATE_CHANGED`、ACL、A2DP connection/playing、HFP connection/audio 广播 | 在应用前台注册 receiver，每条保存单调/UTC 时间、别名、前后状态；适配器离开 ON 时停止活动扫描。权限不足时记录观测错误，不伪造状态。 |
| 音频路由 | `AudioManager.getAudioDevicesForAttributes`、`getCommunicationDevice`、`AudioDeviceCallback`、`OnCommunicationDeviceChangedListener` | Android 17 上显示系统为媒体/语音属性返回的路由设备类型，以及当前通信设备；新设备增删和通信设备变更写事件。支持 API 31/32 的回退为已连接输出集合，导出记录查询方法。没有平台无关的“A2DP 正在可闻”回调，因此事件带 `actualAudibilityInferred:false`。 |
| BLE 原始观察 | `BluetoothLeScanner.startScan(null, settings, callback)`，仅 `ScanCallback`，**不调用 `connectGatt`** | 无 `ScanFilter`，`LOW_LATENCY`、`reportDelay=0`，记录每个回调的 RSSI、地址别名、地址类型（API 35+ 可得时）、connectable、legacy、PHY/TX power、回调类型和观测时间。原始广播最多 255 字节；`ScanRecord.getBytes()` 的可得字节会保存，但 0x08/0x09 本地名字值在记录前原地清零。 |
| Apple 厂商数据 | 从原始 AD 中选 type `0xFF`、company ID 小端 `4C 00` | `appleManufacturerDataHex` 是 **AD value**，即 `4c00` + payload；`appleManufacturerPayloadHex` 是 company ID 后的字节；`rawLength` 含两个 company ID 字节，另存完整 AD structure hex。多个 Apple structure 都仍保留在脱敏后的 raw scan hex 中，重点标量取第一个。只保留字节，不解析电量、入耳、充电或型号。 |
| MediaSession 捕获 | 当前 Application 创建 framework `MediaSession`，设 paused/silent 测试状态和回调，`setActive(true)`；停止时 `setActive(false)`、清回调、`release` | 捕获事件只从 `MediaSession.Callback.onMediaButtonEvent` 真正收到 `ACTION_DOWN/UP/REPEAT` 时产生。暂停且无音频的测试会话只为让系统选择器能选中它；应用不会把暂停改播放，也不生成成功回调。 |
| 真实媒体键请求 | `AudioManager.dispatchMediaKeyEvent(KeyEvent(ACTION_DOWN...))` 后紧跟 `ACTION_UP` | 单次请求事件名是 `media_key_dispatch_call_returned`，并标 `deliveryConfirmed:false`。DOWN 调用抛异常时不会发孤立 UP。请求控制当前系统媒体会话；是否被某播放器、本测试会话或 AirPods 采用由系统决定。 |
| 可选 440Hz | `AudioTrack` 生成 440Hz、1 秒、约 -22dBFS 的 PCM，以 `USAGE_MEDIA` 播放，相对增益 0.08 | 默认不播，只有点击按钮才创建/播放并释放。事件只记录调用与请求/完成；不录音，不判断耳机可闻。 |

BLE 扫描时间基：`ScanResult.getTimestampNanos` 与 `elapsedRealtimeNanos` 都是本次开机以来的单调时钟；回调到达时另取 UTC。每条事件外层还保存记录时的 `elapsedRealtimeNanos` 与 UTC。二者不能当墙上时间互相替代。

地址只以进程内原始值作为 `AddressAliasRegistry` 的查找键：BLE 用稳定 `A1/A2…`，经典设备用 `C1/C2…`。轮换地址会得到新别名；同一地址大小写归一，本次运行稳定。原始字符串不进入事件对象、界面或 JSON。自定义蓝牙名只显示 `AirPods` 或“其他蓝牙设备（名称已省略）”；不读序列号、IRK、ENC_KEY，不接触音频、联系人、通知或通话内容。

## 内存、并发与生命周期

系统回调、界面和导出线程共享线程安全 recorder；事件写后由 UI 以最多约 250ms 的节流刷新，不按每条 BLE 广播重组整页。BLE 每次结果都是一条事件，内存最多 12,000 条，最近 Apple 样本只保留 30 条供状态读取，屏幕显示最近 12 条；扫描结果另设 5,000 条硬上限，到顶自动停扫并写 `scan_stopped/reason=result_cap_reached`。若事件先到全局上限则写 `event_store_cap_reached`，导出含 `droppedEventCount`。

会话由 `ProbeApplication` 持有，不放在 Activity 的临时状态里。Activity 声明常见配置变化自行处理，旋转/尺寸/字体变化不会重建采集会话；即使极端配置触发重建，已收集事件仍在 Application 中。Activity 真正进入后台时主动停止扫描和媒体捕获，返回后保留旧结果。进程被系统杀死后不承诺恢复旧内存事件；为权限撤销这一场景，活动扫描会在应用私有目录留一个只含 run ID/开始时间与 `runId` 的标记。下次启动若权限已缺失，写 `scan_stopped`：`reason=permission_revoked_after_process_restart`、`observedBy=persisted_active_marker_recovered_on_next_start`、缺哪些权限及 `previousRunEventsRecovered:false`。这是基于中断标记和当前权限的恢复证据，不假称收到了旧进程的停止回调。

## 脱敏导出

界面“生成 JSON”把当前快照原子写到应用私有目录：

```text
/data/user/0/app.airpodsandroid.probe/files/exports/lilt-probe-<UTC>.json
```

JSON 顶层包含：`schemaVersion="lilt.probe.export/1"`、`generatedAtUtc`、`run`（run ID、开始时间、应用版本、单调时钟说明、保留/丢弃事件数）、`environment`、`permissions`、`safety`、`addressPolicy`、Apple 字段含义和 `events`。事件依次有 `seq`、`elapsedRealtimeNanos`、`utcTime`、`type`、`data`。生成后界面显示完整路径；“系统分享”经只读 FileProvider 授权系统分享面板，“另存到系统文件”走 `ACTION_CREATE_DOCUMENT`，由 owner 选择目标。应用不自动上传；清单无 INTERNET，备份/设备迁移规则也排除私有文件。

序列化前会再次递归扫描：拒绝 `address/mac/irk/enc_key/serial/deviceName` 等敏感键，对冒号或连字符 MAC 形态二次替换。原始 scan hex 不匹配该正则，因此不会误伤 Apple 原始字节。导出不包含 440Hz PCM、录音或任何密钥。

用 adb 取出最新文件（debug APK 可用 `run-as`）：

```sh
adb shell run-as app.airpodsandroid.probe ls -l files/exports
FILE='lilt-probe-20261230-233520-980.json'  # 换成屏幕显示的实际文件名
adb exec-out run-as app.airpodsandroid.probe cat "files/exports/$FILE" > "$FILE"
shasum -a 256 "$FILE"
```

## API 37 edge-to-edge 视口

Android 17 对目标 SDK 37 强制 edge-to-edge，旧版根 `ScrollView` 会绘制到透明状态栏下面。探针现在用铺满窗口的纸色 `FrameLayout` 作为背景根，再让内部 `ScrollView` 只占安全内容区；根退出系统栏绘制区域，但不退出背景。`WindowCompat.setDecorFitsSystemWindows(window, false)` 明确采用 edge-to-edge，Activity 同时声明 `adjustResize`。

`OnApplyWindowInsetsListener` 读取 `systemBars() or displayCutout()` 和 `ime()`，由纯逻辑 `WindowInsetPolicy` 对四边逐项取最大值后设为根的 padding，并返回 `WindowInsetsCompat.CONSUMED`。`ScrollView` 开启 `clipToPadding`，所以滚动内容在内容区上下边界硬裁剪，不再只是给首屏顶部留空白。状态栏和导航栏背景继续由根的纸色填充，浅色系统图标与背景保持一致；导航区域不额外叠加强制对比 scrim。

`ncm37` 更新后的 Accessibility 边界与截图为证：

- 初始状态：应用窗口 `ScrollView` 为 `[0,132][1080,2337]`，`LILT PROBE 0.1` 起点是 `[47,189]`，状态栏时间/信号在 y=132 以上，首屏标题完全离开状态图标区。
- 向上滚动后：首个可见控件的上沿被裁在 y=132，末尾文本被裁在 y=2337；状态栏与导航手势条仍在 ScrollView 之外。媒体回调截图和导出/场景截图采用同样的滚动位置，滚动卡片没有透到系统图标下面。
- 初始、媒体回调、导出/场景三张图已用最终 APK 重拍并人工查看。`WindowInsetPolicyTest` 另验证 docked IME 的底边大于导航栏时取 IME 高度。此次 Gboard 处于浮动键盘模式，系统向应用报告的 IME inset 为 0，因此不把浮动键盘覆盖内容计作 docked IME 的整屏人工证明。

## 本轮 Android 17 模拟器 smoke test

AVD `ncm37`：Google `sdk_gphone64_arm64`，Android 17 / SDK 37，build `CE2A.260420.051.A2`，fingerprint `google/sdk_gphone64_arm64/emu64a:17/CE2A.260420.051.A2/16418371:user/release-keys`，1080×2400，模拟器为 `-no-window -no-audio`。没有真实耳机、经典绑定或可控 Apple BLE 信标，以下只证明软件路径与失败状态，不是 AirPods 结果。

1. `adb install -r probe/build/outputs/apk/debug/lilt-probe-debug.apk` 成功，显式启动后进程存活；首屏核对 Android 17/SDK 37、蓝牙 ON、四项权限未授予、路由为 `BUILTIN_SPEAKER`。
2. 只点 UI 权限按钮才出现 Android 17 权限页。先分别拒绝位置与附近设备，界面显示未授予；再次请求并在系统提供“不再询问”的拒绝按钮上选择拒绝，四项显示“本次运行不再授予”，按钮变为“打开应用设置”。随后用 `pm grant` 准备后续 smoke，返回前台后实际状态变为四项已授予，按钮变回“刷新权限状态”。未授权时点扫描，状态是“缺少权限，未启动扫描”，没有调用仍尝试制造样本。
3. 授权后点击扫描，事件同时出现 `scan_start_requested → scan_started → scan_stopped`。一次模拟器 Bluetooth 系统服务自行崩溃，系统发出适配器离开 ON 的广播；探针未崩溃，收到广播后停扫并显示“蓝牙关闭，扫描已停止”。重启后再次扫描可保持“正在前台扫描（无过滤器）”，用户停止后回到已停止；点 Home 后再打开，显示“应用进入后台，扫描已停止”。多次扫描均为 0 个 BLE callback 样本，故 Apple 原始字段只由单测固定字节验证，未得到模拟 Apple 样本。
4. 活动扫描时执行 `adb shell pm revoke ... BLUETOOTH_SCAN`，Android 杀死进程；再次启动后界面显示“上次扫描被进程中断；重新打开时权限已缺失”，事件流 `seq=1` 是 `scan_stopped/reason=permission_revoked_after_process_restart`，明确列出缺少 SCAN 且不复原旧事件。
5. 取消另一个占用媒体键的模拟器会话后，测试 MediaSession 在 `dumpsys media_session` 中成为 `Media button session`。应用依次发送播放/暂停、播放、暂停、下一首、上一首：导出有 5 组共 10 条 `media_key_dispatch_call_returned`，同时 callback 真收到 10 条对应 DOWN/UP。停止后 `dumpsys media_session` 不再列出该会话。不选中本会话时多次请求曾得到 0 条回调，界面保持 0，证明没有自动伪造。
6. 点可选试音后记录 `tone_440hz_requested/started/finished`；模拟器无音频设备输出，不能确认可闻，不把完成误记成听到。
7. 点击“开盖”“ANC”等内置场景并输入自定义 `insets-note`；最终导出中的 `scene_marker` 包含这三条。
8. 点“生成 JSON”，最终应用私有目录出现 16,103 字节文件；系统分享面板识别到该文件名并提供 Quick Share，`ACTION_CREATE_DOCUMENT` 另存到 Downloads 的文件与应用私有文件 SHA-256 均为 `79e29793cc301a70e614fd70f4c41def732f4dce9fd345bfc1ae9f8039ecee45`。通过 `adb exec-out run-as ... cat` 取回的 [avd-export.json](probe-v1/avd-export.json) 可由 Python `json.load` 解析：schema 正确，52 条保留事件，0 个 MAC 形态字符串，5 对媒体分发与 10 条真实回调齐全。

同时保存的 AVD 截图是 [首屏](probe-v1/avd-initial.png)、[真实媒体回调](probe-v1/avd-media-callbacks.png)、[导出与场景页](probe-v1/avd-export.png)。截图中的 `Google / sdk_gphone64_arm64` 和空绑定列表不可当 Pro 3 真机证据。

## AirPods Pro 3 首轮实机操作顺序

建议在一次不切后台的 run 内完成，先保存环境再开始操作。开始前记下 Apple 端型号/左右/盒固件、AirPods 是否曾连接其他主机，移除旧绑定并做标准系统配对；关闭 Apple 主机自动切换，避免两主机同时改动。普通应用无法替 owner 完成标准配对，请用系统蓝牙设置。

1. 安装最终 APK并核 SHA-256；打开探针，摘录厂商/型号、Android 17 SDK、应用版本。只点 UI 授权四项，确认没有 `neverForLocation` 的说明和实际状态正确；保持屏幕点亮。
2. 先做**标准绑定/播放/通话**，此阶段先不扫描。标准配对后核对 C 别名与 bond；系统播放 30 秒普通曲目/440Hz 时，观察 A2DP、HFP/SCO、媒体属性路由和当前通信设备，同时用耳朵确认从手机还是耳机出声。发起一次隔离测试通话，确认 HFP/SCO、通信设备和实际双向听感；不要把 connected 数字写成可闻或可录。
3. 做**物理媒体按键**基线：先让普通音乐播放器实际播放，再依次按 AirPods 播放/暂停、切换等键，旁边记系统媒体会话与实际动作。此时探针未捕获也正常，说明系统把物理键交给了其他活动会话。
4. 开始前台 **BLE 静置组**，每组先点对应场景再等 60 秒；建议每组重复 3 次，保持手机与盒约 0.1/1/3 米且一次只改一个变量。顺序：合盒 → 开盖且双耳在盒充电 → 开盖双耳在盒不充电 → 单耳入耳/单耳在盒 → 双耳入耳并播放 → 摘下 → 一只离盒 → 双耳离盒不播放 → 断开 → 重连。每段记 UTC、场景、电量/盒盖/在耳真值和实际 RSSI；界面 12 条只便于现场观察，完整 run 的事件留在 JSON。不要为了扫描去 `connectGatt` 或打开第二中央设备抢占连接。
5. **媒体键捕获**：停止或暂时让普通播放器失焦/退出，再点“开始 MediaSession 捕获”，让系统选中 Lilt 测试会话后按 AirPods 物理键，确认 `media_button_callback` 是否真出现。再用应用内播放/暂停、上一首、下一首按钮发送真实 `dispatchMediaKeyEvent`，分别记录请求与回调；若回调 0，只能写“系统未派发给本测试会话”，不能写发送失败或 AirPods 不支持。停止捕获确认会话释放。
6. 最后补一次自定义备注、点“生成 JSON”，立即系统分享/另存。取文件后核对 schema、时间、四权限实际值、绑定/路由事件、扫描开始/停止、Apple 原始 hex、场景和按键回调；保存 APK、JSON、屏幕截图与本地 HCI/dumpsys 原始层，公开前再脱敏。

## 怎样解释成功、失败与无结果

- **标准音频成功**：A2DP/HFP/路由事件与系统状态相符，并且听感/通话客观上确实经由耳机。只有“已连接”、enabled 或系统图标不算实际出声。HFP 连接、SCO 音频连接、通信设备选择和麦克风实际采集是不同信号。
- **媒体键成功**：要分开写。请求返回只证明 `dispatchMediaKeyEvent` 方法返回；`media_button_callback` 才证明本测试会话收到按键；callback 有 DOWN 实际动作还要看播放器或人工观察，不自动写成耳机控制成功。无 callback 可以是系统选了别的会话、锁屏/焦点/厂商策略、没有活动播放或按键没被系统当媒体键。
- **BLE 成功**：`scan_started` 之后真收到 callback，Apple type/company ID/长度/hex 都保留，重复样本能按 UTC/单调时间、别名与场景对齐；地址变化保留为不同别名，不追成同一设备。看到广播仅证明公开扫描层可见，不证明 GATT 可写、AACP 可连或字段明文可解。
- **BLE 无 Apple 结果**：可能是合盒休眠/未广播、该型号/固件策略、权限/位置开关/扫描被系统限速、离得远、包已被旧 ScanRecord 截断，或现代广播末段受私有密钥保护。0 条 Apple 样本不能证明耳机没广播，也不能证明 AACP 加密就是唯一原因；记录时长、距离、负对照与状态后再解释。
- **失败要留原因**：明确区分权限拒绝、永久拒绝、蓝牙关闭、适配器不存在、扫描器/资源不可用、系统拒绝调用、`onScanFailed` 错误码、进程被杀后恢复和用户主动停止。它们不能合并成一个“蓝牙不可用”。

## 本版明确不能证明什么

本版没有 AACP/L2CAP 客户端、原始 ATT、GATT 读取/写入、固件或 Finder 代码。它**不能证明或执行** AACP 握手/控制、ANC/通透/自适应软件切换、精确电量读取、入耳/盒盖/充电解析、空间音频/头追踪、固件版本/序列读取、固件更新或任何 AirPods 状态写入。界面有 ANC/通透/自适应等按钮，只表示“owner 此刻做了该物理动作”，是人工场景标记，不能反推耳机已切模式；同样，“入耳”场景只对齐时间线，不作入耳广播解析。

Android 17 AVD 能验证权限契约、公开 API 调用、真实回调、文件与生命周期；它没有 AirPods Pro 3 射频、A2DP/HFP 真链路或声音输出。真机仍需补齐：Pro 3 在标准绑定下的 A2DP/HFP/真实路由与物理按键证据、各 BLE 场景原始 Apple 广播的重复样本、实际通话和试音听感、真机 ROM/厂商扫描策略，以及导出与 HCI/bugreport 的时间对齐。没有这些材料前，产品与公开结论只能维持“工程探针已构建，真机证据待采集”。
