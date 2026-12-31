# Owner 手机 corelab 截图取证：2026-12-31

范围：只读检查 owner 提供的两张真机截图。它们是 `:corelab` UI 观察，不是原始 HCI 或完整 `:probe` JSON；没有记录手机 build、AirPods 型号／固件原文或 Apple 真值，因此不能升级为本项目的 E1。

## 不可变输入

- [第一张：212 条 Apple payload](owner-probe-2026-12-31/ble-212.jpg)，本地 SHA-256 `3880b78637c46306ea8f206c038db7527b0554f3bdf4758baf1226cb40f9eddb`。
- [第二张：BLE 后续样本与 AACP 候选 1/2](owner-probe-2026-12-31/ble-aacp-candidates.jpg)，本地 SHA-256 `49c3c764e90ad9e5ec0138fb5922ffb33ff93b001570926702c088eeaeb7f669`。

截图显示 BLE 已停止、共见 212 条 Apple payload；所有显示地址均为 corelab 进程内匿名别名，`type=1` 是界面记录的地址类型数值。没有真实 MAC、设备名、密钥或序列号。截图没有原始 `rawScanRecordHex`、厂商 AD 字节或 HCI，故本次只能把可见 payload 当作 Continuity 字节序列验证；单元测试为它们构造合法厂商 AD 外壳以测试分析器字段一致性，这不补造真机原始 AD。

## 逐字节观察

| 别名 | 截图中的 RSSI／时间例子 | 原始 payload | 长度结构 | 解码结论 |
| --- | --- | --- | --- | --- |
| A1 | `-19 dBm` #208，#206；另见 `-21/-22 dBm` 多次相同值 | `07 11 06 a0 96 87 23 1e ab 62 92 56 dd 2f d9 90 18 c1 13` | type `0x07`；声明 data length `0x11`＝17；总长 19；data prefix `0x06` | 上游不支持的 type `0x07` 变体；无型号／电量候选；无法确认具体连接帧名称或是否加密 |
| A3 | `-53 dBm` #211；另见 -46、-50、-55 dBm，字节相同 | `10 07 3a 1f 4c b1 2e 8a 68` | type `0x10`；data length 7；总长 9 | Continuity 外层有效；三套固定状态解码器不解释为耳机电量／身份 |
| A9 | `-34 dBm` #210 | `10 05 4f 1c 35 81 7b` | type `0x10`；data length 5；总长 7 | 同上；不能因 type 相同就归到 A3 同一设备 |
| A6 | `-69 dBm` #212 | `12 02 00 02` | type `0x12`；data length 2；总长 4 | 同上；只保留原始字节 |

固定 CAPod `60e5603` 的 `ProximityPairing` 把 type `0x07` 当 Proximity Pairing 类型，只接受 data length `0x19`（25）和 data prefix `0x01`。`AirPodsGen4Test`／#603 有连接期 `07 19 07 ...` 的非明文反例，CAPod 现在丢弃所有非 `01` prefix，防止把连接帧误认成第二副耳机。本机 A1 是 `07 11 06 ...`，在长度和 prefix 两项都不满足；它只与“非明文／未知连接期变体”的上下文相似，不能据此确认 prefix `0x06` 的专名或加密方式。OpenPods 只接受 27 字节 `07 19`，LibrePods 的本地扫描过滤也只收 27 字节并先匹配 `07 19`，都不能解码这四帧。

RSSI 最强仅说明在这个采样窗口、无过滤扫描里信号强；它不能建立型号、已绑定身份、序号、BLE 与经典候选的对应，甚至不能证明四个别名来自同一物理产品。因此 A1 不被断言为 Pro 3。

## 离线分析器回归

`scripts/analyze_probe_apple_adverts.py` 对上述四种固定值输出：

- `classification = unsupported_continuity_record_only`；
- `candidates = null`；
- 保留每个 record 的 type、声明长度、data 长度、前 3 个 data 字节与 `modelOrBatteryDecoded = false`；
- 保留原始 payload。

即使 A1 的 RSSI 设为 -19 dBm，结果仍没有 `model` 或 `batteryCandidates`。公开 Pro 3 的 `07 19 01 27 20 ...` 固定正样本继续单独测试，不用本机负样本冒充它。

## AACP 画面能说明什么

第二张图显示“已选候选 1/2”、只读按钮可用、可选 InitExt 禁用，同时没有任何 AACP 事件或状态回读。截图本身只记录 `:corelab` v0.1.2 的一个时刻。owner 随后补充：手机为**荣耀 Android 17**，已分别对候选 1/2、2/2 点击只读握手，两次均显示聚合错误“失败：公开 L2CAP 参数被拒绝。”该 catch 当时覆盖 Builder、create、connect，不能仅凭旧文案定阶段。

对照 AOSP `android-17.0.0_r2` 后可以确定：v0.1.2 调用顺序的第一个公开 API 就是 `Builder.setSocketType(TYPE_L2CAP=3)`，而 AOSP 校验只允许 `TYPE_RFCOMM(1)`／`TYPE_LE(4)`，因此它在此确定抛 IAE；`setL2capPsm(0x1001)`、`createUsingSocketSettings`、`connect` 均未执行，任何候选设备对象也尚未使用。两次相同结果不是“两个候选都选错”，也不评价 Honor ROM 的隐藏经典 L2CAP 连通性。

## 下一份最小真机证据（v0.1.3 起）

使用 corelab v0.1.3；它不显示原始异常消息，并把阶段与细分方法写清楚。

1. 在 Honor 手机先按“公开 API 能力探测（不连接、不选设备）”。需要保留三项：`setSocketType(TYPE_L2CAP=3)` 拒绝、`setL2capPsm(0x1001)` 拒绝、`TYPE_LE + PSM 129 + build()` 成功。它不读取候选身份或耳机。
2. 如需把旧 v0.1.2 聚合 catch 对齐到 v0.1.3，候选 1/2 与 2/2 可各重跑一次；预期两行分别独立，且都停在 `settings-build / setSocketType(TYPE_L2CAP=3)`、`IllegalArgumentException / INVALID_ARGUMENT`。看到此结果即停止公开 API 路线，不再用另一副耳机／固件追求成功。
3. 只有异常发生在 `createUsingSocketSettings` 或 `connect` 阶段，才继续分析 ACL、候选设备与 ROM；只有在 socket 已建立之后，才涉及握手回应、`0x04/0x06/0x09 0D` 与 InitExt。当前 Honor 记录不支持这些后段结论。
4. Honor ROM 的隐藏经典 L2CAP 兼容性是单独问题：若业务接受，使用 GPL CAPod 独立应用或获批的专用 hidden 研究包测试；不得把隐藏 API、反射或 root 加进 Lilt MIT corelab/main。
5. 同一轮另记 Honor 型号／MagicOS build、Android SDK、安全补丁、AirPods 型号和固件原文。公开仓库只保留匿名别名和安全阶段结果，不保留 MAC、序列号或任何密钥。
