# Lilt corelab：AirPods Pro 3 × Android 17 只读可行性实验室

`corelab` v0.1.3 是隔离的 debug／研究 APK，不属于主产品 `:app`，不参与产品发布。它用来回答一条窄问题：普通安装、无 root 的 API 37 APK 能否通过 Android 17 公开 API 连接 AACP PSM `0x1001`，并收到电量、入耳和当前听音模式。v0.1.3 的默认结论和实验重点是：API 37 的公开 `BluetoothSocketSettings` 只接受 RFCOMM 或 LE PSM，不能用它创建经典 BR/EDR PSM `0x1001`；实验室因此把 settings-build、create、connect 分开诊断，并提供完全不接触设备的公开 API 能力探测。完整证据与协议边界见 [Pro 3 核心可行性报告](../docs/research/pro3-core-feasibility.md)。

## 安全边界

- `minSdk`／`targetSdk` 都是 37；分阶段调用公开 `BluetoothSocketSettings` 和 `BluetoothDevice.createUsingSocketSettings`，以验证 `TYPE_L2CAP + 0x1001` 会在哪个公开契约处被拒绝。没有反射、隐藏 `createInsecureL2capSocket`、JNI、hidden API exemption、Xposed、Shizuku、root 或第三方协议源码。
- 默认只向外发 1 个会话握手和 2 个通知订阅，不发 `0x4D`。`0x4D` 是独立、默认禁用的可选步骤：仅在同一条已打开的 socket 上由用户确认后追加一次 CAPod 的 H2+ InitExt，预期只初始化本次协议会话的高级功能，不是听音模式写入，也不是持久设置；关闭实验后不重放。
- 不请求 `0x30/0x31` 的 IRK/ENC_KEY，不发 `0x09` 听音模式或设置写入；无 root、反射、JNI 或 native hook。
- BLE 只显示 Apple manufacturer payload 与进程内匿名序号；不显示本地名称、真实 MAC 或扫描到的完整广播。
- AACP 仅保留安全白名单内的握手回应、`0x04` 电量、`0x06` 入耳和 `0x09/0x0D` 当前模式；这些安全帧显示原始 hex。其他包可能含 MAC、序列号或密钥，只显示 opcode／长度，包体不保留到计数字符串或 UI。
- 异常诊断只显示阶段、细分操作、异常类型和稳定分类码；不显示 `Throwable.message`、`toString()` 或堆栈，避免系统异常文本带入地址等标识。
- 无 INTERNET、存储、导出、文件 provider、麦克风或备份；所有记录只在当前进程内存。退出会清空。
- 和 `:probe` 一样使用 edge-to-edge 根视图，消费 `statusBars`、`displayCutout`、`navigationBars` 与 IME insets；外层 FrameLayout 和 ScrollView 都裁剪到安全视口，标题、按钮和滚动内容不会进入系统栏。

## 构建

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon :corelab:testDebugUnitTest :corelab:lintDebug :corelab:assembleDebug
```

APK：`corelab/build/outputs/apk/debug/lilt-corelab-debug.apk`。这是一个调试签名预发布研究包，不是产品发布物。

## 先做无设备能力探测

启动后按“公开 API 能力探测（不连接、不选设备）”。它在内存中分别尝试 `setSocketType(TYPE_L2CAP=3)`、`setL2capPsm(0x1001)`，并用公开契约支持的 `TYPE_LE + PSM 129` 作正对照；不申请权限、不使用已绑定设备、不创建 socket。API 37 AOSP 参考实现预期前两项为 `IllegalArgumentException / INVALID_ARGUMENT`，第三项为 `ACCEPTED`。若结果如此，`TYPE_L2CAP + 0x1001` 的 IAE 在 settings-build 第一步就发生，不能解释成选错耳机或该 ROM 不支持经典 L2CAP。

2026-12-31 owner 的 Honor Android 17 已在 v0.1.2 对候选 1/2、2/2 各触发同一聚合 IAE。v0.1.3 用无设备探测和阶段输出复现并区分它；旧版本 catch 不能仅凭“参数被拒绝”字样区分 Builder、create 与 connect，新版本应记录明确方法后停止公开 API 路线。

## 手机上怎样做第一轮

1. 先确认手机是未被 root／Xposed 修改的 Android 17，关闭或卸载 CAPod、LibrePods、EveryPods 等其他会占 AACP 的应用。AirPods 通常通过系统蓝牙设置完成配对和音频连接。本实验不主动调用系统配对界面。
2. 安装 APK。首次启动若显示“尚无连接权限”是预期失败态。按“权限并扫描”，查看日志或截图前逐项确认没有出现真实地址、本地名称、密钥或序列号。
3. 保持耳机靠近，分别记录 Apple 端可见的电量、充电、在耳和盒盖真值；采“双耳在耳”“一盒内／一耳外”或“长按换模式”的变化。停止 BLE 后应保留最近 payload，未知格式明确写成未知。
4. 如需在 Honor 候选 1/2、2/2 上留 v0.1.3 证据，每个候选只按一次“只读握手并记录阶段”。输出若为 `settings-build / setSocketType(TYPE_L2CAP=3) / IllegalArgumentException / INVALID_ARGUMENT`，就应停止公开 API 尝试；它明确早于 `setL2capPsm`、设备创建和 connect，与耳机身份无关。不要再切换另一副耳机假定会解决。
5. 只有某 ROM 的异常真的发生在 `createUsingSocketSettings` 或 `connect`，才继续记录 ACL、系统栈和候选相关失败。当前公开 AOSP 17 实现在前一步已经拒绝，因而此 APK 的预期结果不是 AACP 电量或模式回读。
6. 要单独评估 Honor 的隐藏经典 L2CAP 栈，请用明确接受 GPL／hidden API 的独立 CAPod 或获批专用研究包；那不是本 MIT corelab 的功能。任何未来获准的隐藏只读 lab 仍应先取握手回应与 `0x04/0x06/0x09 0D`，不自动发 InitExt、不请求密钥、不写模式。

连接按钮会逐项标记 `settings-build` 的五个方法调用，之后才进入 `createUsingSocketSettings`、`connect` 和连接后的只读收发。每次尝试以候选序号开头；原始异常文本从不显示。在未替换公开 API／未明确放宽隐藏 API 约束之前，若 `setSocketType(TYPE_L2CAP=3)` 抛 IAE，实验应停止在这一层，不应继续用选另一副耳机来追求成功。

手机外最小记录：厂商／型号／ROM、Android release／SDK／build fingerprint、安全补丁、是否 root/Xposed、APK／commit/SHA-256 与 corelab 的三项探测／阶段结果。不要记录设备序列号、蓝牙 MAC 或任何密钥。若另做隐藏栈实验，再记录耳机型号、固件与 HCI；原始文件留在仓库外。

## 验证解释

单测覆盖公开 Pro 3 广播固定样本、边界值和包体隐藏；AACP JVM 单测覆盖电量／入耳／模式解析、默认出站不出 `0x09/0x30/0x31`、阶段边界和安全异常文本。API 37 AVD 的无设备探测是 D 级软件契约证据：`TYPE_L2CAP` 与 `0x1001` 均被公开 Builder 拒绝，`TYPE_LE + PSM 129` 被接受；它没有证明 Pro 3 AACP 互操作。Honor Android 17 已有的真机结果是两次公开 settings 拒绝，不能升级为隐藏栈兼容性结论。
