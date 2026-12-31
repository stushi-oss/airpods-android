# 栖声 / Lilt 公开能力版 v0.3.0

状态日期：2026-12-31。当前主产品 `:app` 版本为 `0.3.0`（`versionCode=3`），debug 包名为 `app.airpodsandroid.manager.debug`，debug 版本名为 `0.3.0-debug`；release 包名与版本名为 `app.airpodsandroid.manager`、`0.3.0`。它已把 v0.2.0 的全部模拟设备、曲目、电量、进度和听音模式逻辑移出主应用，改成 Android 无 root 公开 API 的真实读取与操作。

可直接安装验收的公开能力版位于 [GitHub v0.3.0-public 预发布](https://github.com/stushi-oss/airpods-android/releases/tag/v0.3.0-public)，资产为 debug 签名的 `lilt-debug.apk`（13,338,397 字节，SHA-256 `097022694cc411dc39ba6e29744d2f467f05754f89165dbabb4281bec92ed45c`）。它没有生产发布签名，不替代维护者使用自己的 release 证书构建正式包。

## 可用范围

| 能力 | v0.3.0 的真实行为 | 公开 API 与边界 |
| --- | --- | --- |
| 系统配对入口 | “打开系统蓝牙设置”启动 `Settings.ACTION_BLUETOOTH_SETTINGS`；蓝牙关闭时也直接进入该页 | 发现、配对、连接均由 Android 系统完成。应用不扫描、不提供 Apple 一键配对、不绕过系统 UI。 |
| 已绑定音频设备 | 读取 `BluetoothAdapter.getBondedDevices()`；按音频设备类别、活动 A2DP/HFP Profile 或 AirPods 名称补充识别 | 用户把 AirPods 或音箱改名后，只要 `BluetoothClass` 仍为音频类别或 Profile 活动，仍会列出。不是只匹配 “AirPods” 字样。 |
| 多设备选择 | 显示所有已绑定音频设备；可逐个选择当前查看对象。初次或自动模式下，优先已连接的 AirPods，再优先已连接的音频设备，然后是 AirPods 名称；用户手动选择后保持该对象，直到它消失。 | Activity 配置变化由 ViewModel 保留选择；这不是跨进程持久化偏好。 |
| 绑定与 Profile | 显示真实名称、`bondState`、A2DP 连接状态、HFP 连接状态、HFP SCO 音频状态、适配器状态、最后更新时间 | 使用公开 `BluetoothA2dp` / `BluetoothHeadset` profile proxy 与各自 `getConnectionState`；尚未取得 proxy 时写“正在读取…”，请求失败或读取受限时写“暂不可读”，不猜成断开。 |
| 媒体输出路由 | Android 13+ 用 `AudioManager.getAudioDevicesForAttributes(USAGE_MEDIA)` 返回真实系统当前媒体输出；显示系统提供的设备类型与产品名 | 没有结果时显示“系统没有返回”，不会默认填 AirPods。设备输出路由不代表人耳已确认听到。 |
| 通话 / 通信路由 | Android 12+ 用 `AudioManager.getCommunicationDevice()`；没有设备时明确显示未报告 | HFP 连接、HFP SCO 音频、通信设备选择是三个信号，不互相替代。 |
| Android 8–12 回退 | `getDevices(GET_DEVICES_OUTPUTS)` 只作为“可用输出候选”显示；Android 8–11 的通信路由同样只显示候选 | 旧版没有对应的公开精确查询。界面明确写“无法确认系统当前路由”，不把候选冒充输出。 |
| 系统媒体键 | 播放/暂停发送 `KEYCODE_MEDIA_PLAY_PAUSE(85)`，下一首发送 `KEYCODE_MEDIA_NEXT(87)`，上一首发送 `KEYCODE_MEDIA_PREVIOUS(88)`；每个命令先 DOWN 再 UP | `AudioManager.dispatchMediaKeyEvent` 的调用成功只表示键事件提交给系统。响应取决于当前播放器、会话焦点与厂商实现。 |
| 生命周期 | 前台注册蓝牙状态/绑定/ACL/A2DP/HFP 广播、两个 profile proxy、`AudioDeviceCallback`、通信设备 listener 与 becoming-noisy 广播；`onStop` 和 ViewModel 清理时释放 | 回调统一转到主线程，控制器用不可变 `StateFlow` 快照驱动 Compose。界面不注册 receiver。 |

“支持范围”页只说明公开 API 尚不能可靠提供的功能：精确电量、入耳/佩戴、主动降噪、通透、自适应、对话感知；查找、固件更新、空间音频与 Siri 也不在本版范围。它们没有按钮、开关、滑杆或点击区域。

## 权限与系统配对

清单只声明读取所需权限：

- Android 12 / API 31+：运行时 `BLUETOOTH_CONNECT`，用于读取绑定设备、适配器状态和 A2DP/HFP Profile。Android 系统把它归类为“附近的设备”。首次启动只解释用途，用户点击“允许读取蓝牙状态”后才显示系统授权页。
- Android 8–11：`BLUETOOTH`，以 `maxSdkVersion=30` 限定，属于安装时授予的普通权限。
- AndroidX 在 debug 合并清单中自动生成并声明 `app.airpodsandroid.manager.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，用于保护非导出动态 receiver，是签名级内部权限，不是用户运行时授权。

清单不包含 `INTERNET`、`ACCESS_FINE_LOCATION`、`ACCESS_COARSE_LOCATION`、`BLUETOOTH_SCAN`、后台位置、后台蓝牙扫描权限或前台服务。应用不调用 `BluetoothLeScanner`，看不到附近广播。

配对流程：

1. 首次启动按真实权限状态显示说明页。拒绝后若系统仍允许询问，显示“再次允许”和“打开应用设置”；被“不再询问”后，主按钮变为“打开应用设置”。从设置返回时在 `onResume` 重新读取。
2. 权限允许但蓝牙关闭时显示“蓝牙已关闭”；没有适配器时显示设备无蓝牙适配器。两种状态都不会显示旧设备。
3. 蓝牙开启且无绑定音频设备时，页面提示把 AirPods 放入充电盒并进入配对状态，再点“打开系统蓝牙设置”在 Android 系统页选择设备。
4. 配对后返回应用，广播与 `onResume` 会刷新列表；也可点“已配对，重新读取”。应用不掌握 Apple 的盒盖/电池私有广播，也不声称支持第三方一键配对。

## 状态怎样理解

“已绑定”说明 Android 保存了配对；A2DP/HFP“已连接”说明对应蓝牙 profile 连接握手；HFP SCO 音频是通话音频链路；系统媒体路由与通信路由则来自 `AudioManager`。任何一个“已连接”都不单独证明当前声音实际从哪副耳机可闻。生产验收必须以正在播放的媒体应用、实际通话和耳朵听感与这些状态交叉核对。

旧版 Android 的候选列表可能同时出现内置扬声器、听筒、有线或蓝牙输出。它不是路由优先级，也不表示所有候选正在同时发声。

媒体页不请求或订阅外部播放器状态，因此没有曲名、艺人、进度、时长、播放中图标或暂停状态。操作反馈固定说明“已向当前系统媒体会话发送…。是否响应取决于正在播放的应用。”DOWN 发送失败时不会再发孤立 UP；UP 失败会明确报告事件对不完整。

## 已移除的原型功能

旧的 `PrototypeViewModel`、reducer、模拟设备/电量/曲目模型、实验页、边界页假控件、演示测试和旧文案已从 `:app` 源码与资源删除。当前界面只保留暖纸、墨绿、青柠、暖陶品牌语汇，以及原有窄屏、展开双栏、横向半开桌面布局结构。顶部与启动器不再含“界面原型”；默认中文标签为“栖声”，英文资源为 “Lilt”。[旧设计文档](../design/prototype-v1.md) 与 [品牌文档](../design/brand-v2.md) 均标明旧演示截图为 v0.2.0 历史资料。

精确电量和听音模式尚未支持，原因是普通无 root 应用没有稳定公开 API：这些状态主要位于 Apple 私有协议、BLE 厂商数据或持续 GATT 会话中，需按型号、固件与 Android build 取得真机证据后才可能进入产品。本版不把研究线索放到可操作区域。

## 自动化与实际构建验证

最终本地验证环境：JDK 17、Android SDK Platform 37.1、Build-Tools 37.0.0、Gradle Wrapper 9.9.1；AVD 为 `ncm37`、Google `sdk_gphone64_arm64`、Android 17 / API 37、`CE2A.260420.051.A2`，物理窗口 1080×2400、420 dpi，模拟器没有经典蓝牙耳机或 AirPods。

实际执行的命令：

```sh
./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
./gradlew --no-daemon :app:connectedDebugAndroidTest --console=plain
```

结果：

- `testDebugUnitTest`：17 个 JVM 测试通过，0 失败。覆盖权限三态、适配器/Profile 文案、音频类型、改名与未知名称筛选、多设备自动/固定选择、控制器启动/停止/重启、媒体键 DOWN→UP 顺序、DOWN/UP 失败与路由限制文案。
- `connectedDebugAndroidTest`：4 个 Compose 测试通过，0 失败。测试直接用假状态与假回调驱动 `LiltApp`，验证权限与永久拒绝操作、空状态系统配对入口、真实连接与设备切换、媒体键命令与反馈，以及不存在模拟设备/电量/可点击 ANC；没有用真实系统蓝牙生成测试断言。
- `lintDebug`：0 error；3 个 warning 是 Gradle/AndroidX 可升级提示及旧版 adaptive icon 单色层提示，没有功能或权限错误。
- 在 360×800dp 紧凑形态把系统 `font_scale` 临时调到 2.0 后重新启动最终调试包：顶部双语、权限/适配器状态、空设备标题与页面按钮均改为多行且保留完整关键文字，内容纵向滚动；检查后恢复 `font_scale=1.0`。未出现固定高度裁切或不可滚动内容。
- `assembleDebug`：成功。调试 APK 为 `app/build/outputs/apk/debug/lilt-debug.apk`，大小 **13,338,397 字节**，SHA-256 **`097022694cc411dc39ba6e29744d2f467f05754f89165dbabb4281bec92ed45c`**。
- `apksigner verify --verbose --print-certs`：APK 通过验证，v2 签名有效，签名证书为 Android Debug；没有用调试证书冒充维护者 release。

`aapt2 dump badging/permissions` 与安装后 `dumpsys package` 核对到：

```text
package name='app.airpodsandroid.manager.debug'
versionCode='3' versionName='0.3.0-debug'
minSdkVersion='26' targetSdkVersion='37'
application-label:'栖声'
application-label-en:'Lilt'
uses-permission: BLUETOOTH_CONNECT
uses-permission: BLUETOOTH (maxSdkVersion=30)
```

唯一另外出现的权限是上述 AndroidX 非导出 receiver 内部签名权限；没有 `INTERNET`、位置或 BLE 扫描权限。

## Android 17 模拟器实际 smoke 边界

在 `ncm37` 上安装最终 debug APK 并清除应用数据后实际观察到：

1. 新安装首屏为权限说明，未自动弹系统授权。点击按钮才出现“附近的设备 / find, connect ... nearby devices”授权页；未出现位置、文件或互联网权限询问。
2. 第一次拒绝后显示“尚未允许读取蓝牙状态”并提供“再次允许 / 打开应用设置”；第二次系统“Don’t allow”后页面识别为权限关闭并提供“打开应用设置 / 重新检查权限”。点击应用设置确实进入本应用的系统设置页。用 `pm grant` 授权后返回，页面自动读取为蓝牙开启且无已绑定音频设备。
3. 空状态显示真实适配器与零绑定设备，并成功打开系统蓝牙设置。`svc bluetooth disable` 后页面变成“蓝牙已关闭”，恢复后又回到真实空状态；没有沿用模拟设备。
4. 音频页在 Android 17 上实际读到媒体路由“内置扬声器 / sdk_gphone64_arm64”，通信设备也由模拟器系统报告为同一真实输出；Profile 区显示未发现已绑定音频设备。没有硬编码 AirPods。
5. 点击媒体页播放/暂停后，真实 `dispatchMediaKeyEvent` 调用返回，页面显示“已向当前系统媒体会话发送播放/暂停键”。该 AVD 当时没有受控的外部播放会话，所以这里只证明系统调用返回，不证明某播放器执行，也没有可用的 AirPods 响应结论。
6. Compose 交互测试另行用假控制器点击播放/暂停、下一首、上一首并核对调用顺序；真实 USB/ACL/A2DP/HFP 多连接与物理按键链路由真机验收，不由模拟器宣称成功。

模拟器没有真实 AirPods，`getBondedDevices()` 没有带 A2DP/HFP proxy 的耳机，故多设备列表、改名后设备、A2DP 单连、A2DP+HFP 双连、Profile 状态改变与通话路由切换只在纯逻辑/假数据 Compose 测试中覆盖。它们不能替代 Pro 3 真机结果。

## 当前截图

三张图均为最终 APK 在普通非折叠 Android 17 AVD 上的真实 Compose 渲染，只记录模拟器的空绑定与内置输出状态：

- [紧凑空状态](public-v1/compact-empty.png)：1080×2400 / 420 dpi；SHA-256 `2de5a7060e470e56a181eb6ac31e21c208fded730491fb963b843300a565746e`。
- [展开空状态](public-v1/expanded-empty.png)：2100×1680 / 420 dpi；SHA-256 `d70e2078228f8699394c5a9e576788aa60c64700895f45bc3fe1f96e902b5554`。没有物理折叠屏参与，由调试 layout extra 固定为展开布局。
- [模拟桌面形态](public-v1/tabletop-emulated.png)：2100×1680 / 420 dpi；SHA-256 `36940f6fee75db4ce2768bfbbf149c4175565632d0da5f356ad947e9d9d29a3c`。调试 extra 合成转轴空带，画面只展示布局；它不是折叠真机截图。

这些图片均不包含任何模拟耳机、曲目或电量。调试 extra 只用于截图/布局测试，产品界面没有布局切换控件。

## AirPods Pro 3 真机验收清单

截至本文件日期，**没有在 AirPods Pro 3 或其他真实 AirPods 上验证过 v0.3.0**。owner 验收时应记录 Android 型号、ROM、安全补丁、应用 SHA-256、Pro 3 固件与时间，并避开日常唯一手机：

1. **安装与权限**：全新安装后确认先看到用途说明；第一次拒绝、再次询问、系统不再询问、应用设置授权四条路径都可回到真实状态。记录 manifest 没有扫描/位置/网络权限。
2. **系统配对**：无绑定设备时从应用进入系统蓝牙设置，按 Apple 官方方式让 Pro 3 进入配对状态并由 Android 系统配对。不在 Android 上启动 Apple 一键配对。返回后确认名称、bond 与最后更新时间来自新绑定。
3. **改名与多设备**：在系统蓝牙设置把 Pro 3 改成不含 “AirPods” 的名字，同时保留至少一个其他音频设备；返回后两者都应出现，可切换查看，改名设备不被漏掉。关闭再连接设备，确认自动选择优先已连接的 Pro 3；手动选另一个设备后保持选择。
4. **Profile 三态**：先确认仅绑定但未连接、仅 A2DP 连接、A2DP+HFP 同时连接时七类字段分别如何变化。打开普通音乐播放器并实际出声；发起一次隔离测试通话，观察 HFP/SCO 与通信路由。用耳朵核对，不能只用“已连接”宣称可闻。
5. **路由与内置回退**：Pro 3 断开或关闭蓝牙时，音频页应显示内置扬声器或系统实际其他输出；连接后 Android 17 媒体输出应出现蓝牙 A2DP。若系统因通话或厂商策略保留 SCO/扬声器，以真实结果显示，不应强写 Pro 3。
6. **媒体键**：让一个普通播放器实际播放，依次点击播放/暂停、下一首、上一首，同时在播放器侧确认动作和声音。再制造“无活动会话”或播放器不响应情形，确认应用只显示“已发送”，不改变成虚构的播放中状态。
7. **生命周期**：在设备页、路由页、媒体页之间切换并旋转/展开/折叠；进入后台再返回；关闭蓝牙、断连重连，确认无崩溃、无过期设备冒充实时状态。屏幕首次显示桌面形态时仍待真实折叠设备确认转轴避让。

建议把每次验收的 `dumpsys bluetooth_manager`、`dumpsys audio`、`dumpsys media_session`、屏幕记录和听感观察按 [真机验证手册](../research/validation-playbook.md) 保存。取得原始记录前，公开文档继续写“Pro 3 待实机验证”。
