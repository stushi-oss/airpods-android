# corelab v0.1.0：Android 17 AVD 启动与空结果记录

日期：2026-12-31。这是软件失败态和 UI smoke，不是 AirPods Pro 3 真机结果。

## 环境

- AVD：`sdk_gphone64_arm64`，Android `17`／SDK `37`；
- fingerprint：`google/sdk_gphone64_arm64/emu64a:17/CE2A.260420.051.A2/16418371:user/release-keys`；
- 串口目标：`emulator-5554`；
- APK：`corelab/build/outputs/apk/debug/lilt-corelab-debug.apk`，version `0.1.0`／code `1`，min/target SDK 37；
- APK SHA-256：`310222cf40676faa8a9dfc508000e6d504c0e1c91f1f0da1b25b54d7e2b49ebb`。

## 记录

1. `adb -s emulator-5554 install -r corelab/build/outputs/apk/debug/lilt-corelab-debug.apk` 返回 `Success`。
2. 初始安装后冷启动、最终 APK 覆盖安装后重启均返回 `Status: ok`（分别记录 `COLD`／`WARM`）；未授权时 UI 显示“等待权限”“尚无连接权限”。
3. 为 AVD smoke 授予四项运行时权限后重启，UI 显示“没有已绑定的经典设备”；点击“权限并扫描”，随后点击“停止 BLE”，UI 显示 **“BLE 已停止（用户停止）：共见 0 条 Apple payload。”** 没有补造广播或 AACP 状态。
4. 未点击或声称成功执行 AACP socket；AVD 无已绑定目标设备，所以没有 PSM 连通、电量、入耳或当前模式样本。
5. 截图：[avd-no-samples.png](corelab-v1/avd-no-samples.png)。

## 自动化

- Python 离线分析器：9 个单测通过；对 `docs/validation/probe-v1/avd-export.json` 的 smoke 为 `scanResultCount=0`、`appleSampleCount=0`，消息含“无样本”。
- `:corelab:testDebugUnitTest`、`:corelab:lintDebug`、`:corelab:assembleDebug`：通过。

这些结果证明工具和 APK 的可构建／启动边界，不证明 Android 17 与 Pro 3 的互操作。
