# 本地环境只读清点（2026-12-30）

目的：固定本次调研的 D 级证据边界。只清点本机工具、SDK 和已有模拟器状态；未配对设备、未改模拟器设置、未启动蓝牙写入测试、未收集邻近设备原始流量。

## 工具与镜像

| 项目 | 本次结果 | 对研究的作用 |
| --- | --- | --- |
| 主机 | Apple 芯片 macOS，arm64 | 不是安卓射频验证主机 |
| Android SDK | ~/Library/Android/sdk；Platforms android-36、android-37.0、android-37.1；Build-tools 36.0.0、36.1.0、37.0.0；cmdline-tools、emulator、platform-tools、NDK、system-images 存在 | 可以离线看公开 SDK stub 和启动 AVD；不能代替物理蓝牙硬件 |
| ADB | 37.0.3-16887417（1.0.41） | 可做真机只读日志与 bugreport；本次没有物理机 |
| AVD 清单 | ncm、ncm37 | 仅是模拟镜像 |
| 最初在线的 AVD | emulator-5554；sdk_gphone64_arm64；Android 16；API 36；fingerprint google/sdk_gphone64_arm64/emu64a:16/BE2A.250530.026.D1/13818094:user/release-keys | 只证明虚拟安卓能启动、蓝牙服务能开启，不能识别 AirPods 或证明模拟射频 |
| 模拟器蓝牙只读状态 | 初次 dumpsys 显示 enabled=true、state=ON、Number of Ble app registered=0；features 包含 bluetooth 与 bluetooth_le；随后 AVD 退出，最终 adb devices 列表为空 | 初始状态可用于工具可用性记录；没有保留模拟器原始 AirPods 流量 |
| 抓包/蓝牙工具 | tcpdump 4.99.1（Apple 版本）在 /usr/sbin/tcpdump；未发现 tshark、Wireshark、btmon、bluetoothctl、gatttool；未发现外部嗅探器 | tcpdump 不自动提供 BLE/经典蓝牙链路解码；下一轮要加 Wireshark、HCI snoop 和旁路嗅探器 |
| macOS Bluetooth 清单 | 已连接项只有 HID 输入设备；未见已连接的 Apple 耳机 | macOS 既不是安卓也不是 Apple 对照时已连接的真实 AirPods |

## 可复现的只读命令与关键输出

SDK stub 检查：

~~~sh
javap -classpath ~/Library/Android/sdk/platforms/android-36/android.jar -public android.bluetooth.BluetoothDevice
javap -classpath ~/Library/Android/sdk/platforms/android-37.0/android.jar -public android.bluetooth.BluetoothGatt
~~~

API 36 的公开 stub 可列出 BluetoothDevice.createBond、getAlias、setAlias、connectGatt；BluetoothGatt 可列出 discoverServices、readCharacteristic、writeCharacteristic、writeDescriptor；API 37 stub 还出现 BluetoothDevice.connect/disconnect。**stub 有签名不等于运行时已获权限或 OEM 已实现。** AOSP 主分支源码进一步显示 setAlias 的条件权限，详见主报告 D12。

设备清点时实际执行的模式：

~~~sh
adb devices -l
adb -s emulator-5554 shell getprop ro.product.model
adb -s emulator-5554 shell getprop ro.build.version.release
adb -s emulator-5554 shell getprop ro.build.version.sdk
adb -s emulator-5554 shell getprop ro.build.fingerprint
adb -s emulator-5554 shell dumpsys bluetooth_manager
adb -s emulator-5554 shell pm list features
~~~

关键结果已脱敏写在工具表。初次发现模拟器后，它自行退出；最终只读复核显示 adb devices 无设备、上述 adb -s emulator-5554 查询返回 device not found。没有为制造“已完成实验”而重启它或安装任何程序。

## 未执行与结论

- 未在安卓真机上配对真实 AirPods，未播放音频、发起通话或触发任何 AirPods 模式/提示音。
- 未运行 APK 原型；本阶段只比较公开 SDK 签名、AOSP 源码、官方文档与已有开源实现。
- 未抓包 Apple 设备、AirPods 或其他人的蓝牙流量，也未读取/保存 IRK、ENC_KEY、链路密钥或真实设备 MAC。
- 因此本项目的全部能力试验仍是待真机验证；D 级仅用于环境和 API 可达性，不进入“AirPods 已成功读取/控制”的成功计数。
