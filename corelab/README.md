# Lilt corelab：AirPods Pro 3 × Android 17 只读可行性实验室

`corelab` v0.1.2 是隔离的 debug／研究 APK，不属于主产品 `:app`，不参与产品发布。它用来回答一条窄问题：普通安装、无 root 的 API 37 APK 能否通过 Android 17 公开 API 连接 AACP PSM `0x1001`，并收到电量、入耳和当前听音模式。它还提供一个分离的会话初始化诊断，以确认这些回读是否依赖 `0x4D` InitExt，并显示经安全白名单保留的握手回应原始字节。完整证据与协议边界见 [Pro 3 核心可行性报告](../docs/research/pro3-core-feasibility.md)。

## 安全边界

- `minSdk`／`targetSdk` 都是 37；只调用公开 `BluetoothSocketSettings`、`BluetoothSocket.TYPE_L2CAP` 和 `BluetoothDevice.createUsingSocketSettings`。没有反射、JNI、hidden API exemption、Xposed、Shizuku、root 或第三方协议源码。
- 默认只向外发 1 个会话握手和 2 个通知订阅，不发 `0x4D`。`0x4D` 是独立、默认禁用的可选步骤：仅在同一条已打开的 socket 上由用户确认后追加一次 CAPod 的 H2+ InitExt，预期只初始化本次协议会话的高级功能，不是听音模式写入，也不是持久设置；关闭实验后不重放。
- 不请求 `0x30/0x31` 的 IRK/ENC_KEY，不发 `0x09` 听音模式或设置写入；无 root、反射、JNI 或 native hook。
- BLE 只显示 Apple manufacturer payload 与进程内匿名序号；不显示本地名称、真实 MAC 或扫描到的完整广播。
- AACP 仅保留安全白名单内的握手回应、`0x04` 电量、`0x06` 入耳和 `0x09/0x0D` 当前模式；这些安全帧显示原始 hex。其他包可能含 MAC、序列号或密钥，只显示 opcode／长度，包体不保留到计数字符串或 UI。
- 无 INTERNET、存储、导出、文件 provider、麦克风或备份；所有记录只在当前进程内存。退出会清空。
- 和 `:probe` 一样使用 edge-to-edge 根视图，消费 `statusBars`、`displayCutout`、`navigationBars` 与 IME insets；外层 FrameLayout 和 ScrollView 都裁剪到安全视口，标题、按钮和滚动内容不会进入系统栏。

## 构建

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon :corelab:testDebugUnitTest :corelab:lintDebug :corelab:assembleDebug
```

APK：`corelab/build/outputs/apk/debug/lilt-corelab-debug.apk`。这是一个调试签名预发布研究包，不是产品发布物。

## 手机上怎样做第一轮

1. 先确认手机是未被 root／Xposed 修改的 Android 17，关闭或卸载 CAPod、LibrePods、EveryPods 等其他会占 AACP 的应用。AirPods 通常通过系统蓝牙设置完成配对和音频连接。本实验不主动调用系统配对界面。
2. 安装 APK。首次启动若显示“尚无连接权限”是预期失败态。按“权限并扫描”，查看日志或截图前逐项确认没有出现真实地址、本地名称、密钥或序列号。
3. 保持耳机靠近，分别记录 Apple 端可见的电量、充电、在耳和盒盖真值；采“双耳在耳”“一盒内／一耳外”或“长按换模式”的变化。停止 BLE 后应保留最近 payload，未知格式明确写成未知。
4. 在 AACP 区，“下一个已绑定经典设备”只轮换对象、不显示名字或地址。试验手机最好只有一副目标耳机；多个候选时先记下系统列表里的次序。按“只读握手并订阅通知”，此时事件标为“默认基线 · 未发 InitExt”。先在基线阶段用物理按键改变一次模式或取下一耳，观察是否也收到变化包。
5. 只有基线中出现 **PSM `0x1001` 已连通**，并收到至少一个通过校验的电量通知和一条当前模式，才记为默认基线只读成功；入耳再按变化单独确认。握手回应会显示状态、协议版本及安全 raw hex；电量／入耳／模式各有 raw 行。只有一组已绑定候选时可直接测试；有多组时每个候选序号分别断开、切换并重复，不能从候选序号推定耳机身份。基线没有目标状态时，先记录有没有握手回应／其他协议回应，再决定是否按“可选 InitExt（默认不发）”；确认框会说明它追加的是 `0x4D`。二次确认后当前 socket 最多发一次；此后事件标为“可选 InitExt 后”。
6. 补发后才出现只能记“时间关联”，不能自动写成依赖；补发后仍无目标或从头没有任何回应要分开记录。权限拒绝、socket 超时、握手无回应、有回应但无目标状态都不是同一种失败。

手机外最小记录：厂商／型号／ROM、Android release／SDK／build fingerprint、安全补丁、是否 root/Xposed、AirPods 型号和 Apple 显示的固件原文、APK／commit/SHA-256、Apple 真值与 corelab 屏幕结果。不要记录设备序列号、蓝牙 MAC 或任何密钥。需要升级为可提交的 E1 时再取原始 HCI snoop/bugreport；原始文件留在仓库外，公开摘要应只含匿名地址和所需安全字段。

## 验证解释

单测覆盖公开 Pro 3 广播固定样本、边界值和包体隐藏；AACP JVM 单测覆盖电量／入耳／模式解析和“出站没有 `0x09` 或 `0x30`”。API 37 AVD smoke 只证明 APK 能启动、权限入口和空结果失败态；它没有蓝牙射频或有意义的配对，不能证明 Pro 3／PSM 互操作。本轮真实手机结果是 **未证明／尚待 owner 采集**。
