# corelab v0.1.3：Android 17 公开 L2CAP 契约、阶段诊断与空结果记录

日期：2026-12-31。这是软件失败态和 UI smoke，不是 AirPods Pro 3 真机结果。

## 环境

- AVD：`sdk_gphone64_arm64`，Android `17`／SDK `37`；
- fingerprint：`google/sdk_gphone64_arm64/emu64a:17/CE2A.260420.051.A2/16418371:user/release-keys`；
- 串口目标：`emulator-5554`；
- APK：`corelab/build/outputs/apk/debug/lilt-corelab-debug.apk`，version `0.1.3`／code `4`，min/target SDK 37；
- APK SHA-256：`22eaaf157e6eac522e74bd5e051f58d0461844a1c486b8028018200566ac0eec`。

## 记录

1. `adb -s emulator-5554 install -r corelab/build/outputs/apk/debug/lilt-corelab-debug.apk` 返回 `Success`。
2. 最终 APK 覆盖安装后冷启动返回 `Status: ok`、`LaunchState: COLD`。v0.1.0 未授权时显示“等待权限”“尚无连接权限”；v0.1.1 在 AVD 权限已授予时显示“权限已授予”，不把持久权限误报成等待。
3. 为 AVD smoke 授予四项运行时权限后重启，UI 显示“没有已绑定的经典设备”；点击“权限并扫描”，随后点击“停止 BLE”，UI 显示 **“BLE 已停止（用户停止）：共见 0 条 Apple payload。”** 没有补造广播或 AACP 状态。
4. v0.1.1 改为 edge-to-edge 根 `FrameLayout` 消费 `statusBars/displayCutout/navigationBars/IME` insets，`FrameLayout` 与 `ScrollView` 均 `clipToPadding/clipChildren`。同一 AVD 的 UI 树中标题 bounds 从 v0.1.0 的 `[52,63][1028,143]` 移到 **`[52,195][1028,275]`**；截图可见标题完整位于系统状态栏下方，底部滚动视口也避开导航条。
5. 可选 InitExt 按钮在基线未连上前为禁用态，文案明确“默认不发”；默认只发 3 个包的常量与状态机由 JVM 单测覆盖。v0.1.2 为通过安全白名单的 18 字节握手回应保留并显示原始 hex，避免下一份真机证据只有状态摘要。AVD 没有已绑定目标设备，未点击、也未声称成功执行 AACP socket；没有 PSM 连通、可选 InitExt 真机阶段、电量、入耳或当前模式样本。
6. v0.1.3 在同一 API 37 AVD、没有选择任何候选设备时点击“公开 API 能力探测（不连接、不选设备）”。UI 记录：
   - `setSocketType(TYPE_L2CAP=3)` → `IllegalArgumentException / INVALID_ARGUMENT`，`settings-build`；
   - `setL2capPsm(0x1001)` → `IllegalArgumentException / INVALID_ARGUMENT`，`settings-build`；
   - `TYPE_LE + PSM 129 + build()` → `ACCEPTED`。
   探测只操作内存 Builder，没有权限请求、设备对象、socket 创建或 connect；它是 Android17 AOSP 契约的 D 级软件证据，不是 Honor／Pro3 互操作。[截图](corelab-v1/aosp17-public-l2cap-probe.png)。
7. 默认落地截图：[avd-no-samples.png](corelab-v1/avd-no-samples.png)。

## 自动化

- Python 离线分析器：11 个单测通过；对 `docs/validation/probe-v1/avd-export.json` 的 smoke 为 `scanResultCount=0`、`appleSampleCount=0`，消息含“无样本”。
- `:corelab:testDebugUnitTest`（24 个 JVM 测试）、`:corelab:lintDebug`、`:corelab:assembleDebug`：通过；包含 insets 纯策略、默认出站包隔离、InitExt 一次性阶段、失败分类、安全握手回应 raw、阶段边界和异常文本脱敏测试。

这些结果证明工具和 APK 的可构建／启动边界，不证明 Android 17 与 Pro 3 的互操作。
