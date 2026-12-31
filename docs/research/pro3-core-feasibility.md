# AirPods Pro 3 × Android 17：核心可行性复核

研究及链接访问日期：**2026-12-31**。目标环境是普通安装、无 root、未加载 Xposed 的 Android 17 APK，耳机为 AirPods Pro 3。本文只回答电量、入耳、听音模式读取及后续写入是否值得做，不把 `:probe` 的 AVD 或外部报告算成本项目在 Pro 3 真机上的 E 级实证。

## 结论先行

**结论更正（2026-12-31，owner Honor Android 17 真机之后）：公开 API 37 不能创建 AACP 所需的经典 BR/EDR L2CAP PSM `0x1001`。** API 37 确实公开了 `BluetoothSocketSettings`、`TYPE_L2CAP` 常量、`setL2capPsm(int)` 与 `createUsingSocketSettings(...)` 的名字，但 AOSP `android-17.0.0_r2` 实现把不同契约拆开了：`setSocketType` 只接受 `TYPE_RFCOMM(1)` 或 `TYPE_LE(4)`，公开 `setL2capPsm` 只接受 128–255 且只用于 LE socket，`createUsingSocketSettings` 也只初始化 RFCOMM／LE。经典 PSM `0x1001` 的 `createL2capSocket/createInsecureL2capSocket` 仍是 `@Hide`。因此旧的“API 37 公开入口可直接做 AACP”判断错误，不能再把该入口列为 MIT 主 APK 的可行路线。

owner 的 Honor Android 17 真机分别尝试候选 1/2 与 2/2，两次都在 `:corelab` v0.1.2 的聚合 IAE catch 显示“公开 L2CAP 参数被拒绝”。AOSP 参考实现决定性地拒绝在 settings 链的**第一个** `Builder.setSocketType(TYPE_L2CAP=3)`，发生在 `setL2capPsm(0x1001)`、`createUsingSocketSettings`、`connect` 和任何候选设备参与之前。因而两次相同 IAE 与选哪副耳机、型号、固件、ACL、耳机身份或 Honor 蓝牙栈能否建立隐藏经典 L2CAP 无关；它只证明公开 settings 契约在创建设备 socket 前已经拒绝，不能据此判定 Honor ROM 的经典 L2CAP 能力或该 Pro 3 身份。v0.1.3 的 API 37 AVD 无设备探测和真机阶段输出用于固定这条边界。

**2026-12-31 的 owner 手机 BLE 截图仍是负样本。** 共见 212 条 Apple payload，但最强的 A1 是 `07 11 06 ...` 非公开状态变体，固定 CAPod／OpenPods／LibrePods 都不会把它解成型号或电量；其他 type `0x10/0x12` 也不被这三套状态解码器接受。RSSI 最强不能代替型号识别。结合两次公开 settings 拒绝，不能把缺少 AACP 输出解释成“候选选错”或“耳机没有回应”。

BLE 电量另有一条较弱的路径：CAPod 固定提交的 Pro 3 公开测试样本、Live BLE 日志和 OpenPods/LibrePods 的旧 27 字节算法都支持**无密钥粗读**是一个可复现候选。它通常只有 10% 档，不能可靠关联轮换地址；若使用 AACP 下发的 IRK 验证地址、ENC_KEY 解最后 16 字节，可得到更强的归属和细粒度电量，但两者不是公开蓝牙配对 API 会交给第三方应用的材料。第一轮不收集密钥。

## 本轮固定的审阅版本

| 来源 | 固定版本 | 本轮用途 | 许可 |
| --- | --- | --- | --- |
| Android SDK stub | 本机 `android-37.0`、`android-37.1` 的 `android.jar` | 检查 API 37 公开类型、方法和常量 | Android SDK／Android 开源项目 |
| CAPod | `60e560366443eb527559e85c80b90653d71e7bcc`，2026-12-30 | 最新的公开 API 优先路径、Pro 3 模型、真实 AACP 测试和 Android 17 ROM 报告 | GPL-3.0；只审阅、引用事实，不复制进 MIT 源码 |
| LibrePods | main／v1.0.4 `89356c08cea3db0b6b54792d9329d09a87cc85fa`，2026-10-16 | Android 17 修复说明、反射路径、协议字段、广播密钥假设 | GPL-3.0；只审阅、引用事实 |
| OpenPods | master／1.11 `9cd800875f594fa6eb7325dd33d9216c476a5782` | 旧 27 字节算法、Pro 3 型号 `0x2720` 和公开问题 | GPL-3.0；只审阅、引用事实 |
| Apple | Pro 3 官方规格和支持页 | 产品能力真值，不证明第三方安卓可控制 | Apple 文档 |

相较 2026-12-30 的能力矩阵，本轮有三项必须更新：API 37 已有公开经典 L2CAP socket 入口；CAPod 已在无密钥条件下解析 Pro 3 的公开广播前缀，IRK/ENC_KEY 是归属和精确值的增强而不再是读取全部粗状态的前提；旧 27 字节内部入耳位映射并非各来源完全一致，本次工具不强行统一。

## 1. BLE 厂商广播 `0x004C`

### 字段结构、模型和算法

Android 公开 BLE 扫描会返回 `ScanResult`、RSSI、时间和厂商数据；这是普通无 root 应用可见的链路。Apple 公司 ID 是 `0x004C`，线上 AD 的公司 ID 两字节按小端为 `4c 00`。`:probe` 的 `appleManufacturerDataHex` 包含 `4c00`，去掉公司 ID 后才是厂商 payload；原始 AD 结构还带长度字节和类型 `0xFF`。CAPod 当前把 Apple manufacturer data 再解释成 `[type, length, data...]` 的 Continuity 记录：配对广播是 `type 0x07`、`length 0x19`（25 字节 data），整个厂商 payload 共 27 字节，data 第一字节为 `0x01`。

固定源码中，OpenPods `PodsStatus.java` 和 CAPod `AirPodsPro3.kt` 都把 `0x2720` 识别为 Pro 3。Pro 3 公开样本的公共部分为 `07 19 01 27 20 ...`。下文是来源一致的**候选布局**，不是 Apple 公布的规范：

| payload 字节 | 含义 | 来源与边界 |
| --- | --- | --- |
| `[0..1]` | Continuity `0x07`、长度 `0x19` | CAPod `ProximityPairing`；OpenPods/LibrePods 扫描过滤只看前两字节 |
| `[2]` | 公开配对布局前缀 `0x01` | CAPod；其他 `0x07` 帧（例如连接后地址身份帧）不能套用 |
| `[3..4]` | 大端型号 `0x2720` | CAPod 与 OpenPods 一致；Pro 2 的 `1420/2420` 不能代入 |
| `[5]` 的 bit 5 | 左耳为当前主麦时为 1，否则左右数据高低半字节互换 | CAPod、LibrePods、OpenPods 一致 |
| `[5]` 的 bit 6 | 当前广播耳塞在盒内 | CAPod、LibrePods；影响现代入耳位与盒盖可信度，OpenPods 旧算法没有完整使用 |
| `[6]` 高低半字节 | 左右耳电平；按翻转位分配给左右 | 0–9 映射到约 0%–90%，`0xF` 是无值／断开；`0xA` 为 100%；`0xB..0xE` 在来源间有分歧 |
| `[7]` 低半字节 | 盒电量，规则同上；仅当盒参与广播时有意义 | CAPod、LibrePods、OpenPods |
| `[7]` 高半字节 bit 0/1/2 | 左充电、右充电、盒充电；左右顺序随主麦翻转 | CAPod、LibrePods、OpenPods 一致 |
| `[8]` bit 3 | 盒盖状态位 | 只能信当前广播耳塞在盒或两耳都在盒的帧；盒外耳塞可能广播旧值，CAPod #598 在 Pro 3 实际日志中复现 |
| 末 16 字节 | AACP 取得 ENC_KEY 后可作 AES/ECB/NoPadding 解密的私有数据 | LibrePods、CAPod；本工具不尝试，不保存或输出任何密钥 |

OpenPods `Pod.parseStatus()` 只把 `0xA` 当作 100%，`0xB..0xE` 不显示；LibrePods 与 CAPod 当前代码把 `10` 以上的合法 nibble 压到 100%。因此 0–9 与 `0xF` 可以给保守候选，`0xB..0xE` 必须保留“100% 或无效”的分歧。OpenPods 旧入耳位只看主麦翻转；LibrePods/CAPod 现代实现还异或 bit 6。本仓库脚本和 `:corelab` 都同时显示现代两来源候选与 OpenPods 旧式候选，不把冲突值写成事实。

### IRK、ENC_KEY 与普通 APK

- **不需要密钥能做什么：** CAPod 当前 `DualApplePods.kt` 在没有 `private` 解密数据时仍从公开 nibble 得到 10% 档电量、充电、现代入耳位和受上下文约束的盒盖。CAPod `AirPodsPro3Test` 有公开的 Pro 3 捕获样本，另有 Live BLE 日志（#598）。这是公开源码与日志支持的候选路径；本项目拿到的 AVD 文件仍是零 Apple 样本，未升级为自己的 E。
- **IRK 做什么：** 把轮换的 Resolvable Private Address 与一个已配对身份做强关联。普通 Android 系统配对并不把 AirPods 的 IRK 交给第三方应用；LibrePods 从私有 AACP `0x30/0x31` 取得，CAPod 也从 AACP 保存可选 profile key。没有它，最强 RSSI、短时地址缓存和型号过滤都只是启发式，旁边有另一副 AirPods 或地址轮换时可能错配。
- **ENC_KEY 做什么：** 解厂商 payload 最后 16 字节，得到 1% 粒度的私有电量等增强字段。CAPod/LibrePods 能在普通应用进程内做 AES 解密，root 不是数学运算的前提；前提是先从私有 AACP 得到密钥。该密钥交换本身是敏感采集，不是标准 Android 蓝牙 API。`:corelab` 明确不请求、不显示、不持久化 IRK/ENC_KEY。
- **对 LibrePods main 的特别说明：** 其 `BLEManager.processScanResult` 目前要求扫描过滤为 27 字节，先验证 IRK，无 IRK 就返回；之后有 ENC_KEY 才解私有尾段。它的型号表也没有 Pro 3 BLE 条目。因此它是“现代受限实现”的证据，不是无密钥 Pro 3 读数的正面证据。CAPod 当前公开解析链和真实样本更适合第一轮。

离线工具是 [analyze_probe_apple_adverts.py](../../scripts/analyze_probe_apple_adverts.py)。它验证 AD 长度／类型／公司 ID、导出字段相互一致性和 Continuity 记录长度；只对 `27` 字节、`07 19 01 27 20` 的候选输出字段，其他格式只保留结构观察与原始 hex。固定公开样本用于单测，自造边界样本覆盖翻转、盒内、冲突 nibble、截断 TLV 和截断 AD；owner 截图中的四种 payload 也逐字节固定成负样本，断言分类为 `unsupported_continuity_record_only`、`candidates=null`，即使 RSSI 为 -19 dBm 也不产生型号字段。不声称用未知 Pro 3 真数据验证成功。

### 2026-12-31 owner 手机的真实 BLE 负样本

证据保存在 [owner-probe-2026-12-31.md](../validation/owner-probe-2026-12-31.md) 及两张原截图。截图展示地址别名、RSSI、`type=1` 和 `:corelab` 已提取的 Apple manufacturer payload，但没有完整 `rawScanRecordHex`、厂商 AD 字节或原始 HCI；以下长度验证来自这些可见 payload 的 Continuity envelope，AD 结构在单测中另用合法厂商包装构造，不能冒充截图包含原始 AD。

| 截图别名／RSSI | 可见 payload | Continuity 结构 | 固定实现如何对待 | 结论 |
| --- | --- | --- | --- | --- |
| A1，约 -19 至 -22 dBm，多次完全相同 | `07 11 06 a0 96 87 23 1e ab 62 92 56 dd 2f d9 90 18 c1 13` | type `0x07`，data length `0x11`＝17，总长 19；data prefix `0x06` | CAPod 把 type `0x07` 交给 Proximity Pairing decoder，但只接受 data length `0x19`＝25、prefix `0x01`；因此丢弃。OpenPods 与 LibrePods 还要求 27 字节／`07 19`，更不会接受它 | **确认是上游不支持的 type `0x07` 变体；不能确认它是某一种命名连接广告，更不能读取型号、电量、入耳或充电。这些位是否加密、何种加密，现有固定来源未知** |
| A3，约 -46 至 -55 dBm | `10 07 3a 1f 4c b1 2e 8a 68` | type `0x10`，data length 7，总长 9 | CAPod Continuity 可拆出外层，但 Proximity Pairing decoder 只处理 type `0x07`；另两套只收 27 字节状态帧 | 仅保留合法 Continuity 外层与原始字节；无公开型号／电量解释 |
| A9，约 -34 dBm | `10 05 4f 1c 35 81 7b` | type `0x10`，data length 5，总长 7 | 同上 | 同上；不能因同是 `0x10` 就把它与 A3 当同一设备 |
| A6，-69 dBm | `12 02 00 02` | type `0x12`，data length 2，总长 4 | CAPod 外层类型不是 `0x07`；另两套长度／前缀不符 | 仅保留外层与原始字节；无型号／电量解释 |

CAPod 固定提交的 `ProximityPairing.kt` 与 `AirPodsGen4Test.kt` 还固定了一个近似前例：#603 中 AirPods Gen4 连接时从 identity address 发出 `07 19 07 ...`，模型位置的字节虽碰巧像型号，后续电量／颜色却不是明文。维护者没有把这帧当第二副耳机，修复方式是拒绝所有非 `0x01` prefix 的 type `0x07`。这证明“非 `01` 的 type `0x07` 会在连接期出现且不能按公开状态解”，**不证明本次 prefix `0x06` 与 #603 的 prefix `0x07` 是同一帧型**。OpenPods `PodsStatusScanCallback` 与 LibrePods 本地过滤器也只支持旧 `07 19 01` 27 字节布局，不能补上这个空缺。

因此该最强 BLE 地址不被写成 Pro 3。更强的 BLE 证据需要同一副目标耳机出现可由固定公开算法验证的 `07 19 01 27 20 ...`，或后续 AACP 基线成功先把耳机身份/回读建立起来；当前截图两者都没有。

## 2. 听音模式控制通道：公开 API、系统栈与权限

### API 37 公开契约：名字可见不等于支持经典 PSM

AOSP `android-17.0.0_r2` 的 `BluetoothSocketSettings.java` 是决定性来源：

- `BluetoothSocket.TYPE_L2CAP = 3` 是公开常量，但 `Builder.setSocketType(int)` 的校验只允许 `TYPE_RFCOMM = 1` 或 `TYPE_LE = 4`；传 3 立即抛 `IllegalArgumentException`。
- `Builder.setL2capPsm(int)` 的注解与检查均为 `128..255`，文档明确“仅用于 `TYPE_LE` socket”，这是 LE L2CAP/SPSM 小范围，不是经典 BR/EDR 的 16 位 PSM `0x1001`。
- `BluetoothDevice.createUsingSocketSettings` 的文档和分支只覆盖 RFCOMM UUID 或 `TYPE_LE + 128..255 PSM`，没有 `TYPE_L2CAP` 的合法 settings 来源。
- `BluetoothDevice.createL2capSocket(int)` 与 `createInsecureL2capSocket(int)` 保留 `@Hide`，其源码注释的 `1..2^16` 才是经典 PSM 范围；公开应用要走到这里需要隐藏 API exemption／反射或系统组件身份。

本机 lint 的 `setL2capPsm(0x1001)` `Range` 报错因此是正确契约提示；先前把它压成“lint 误判”并直接调用是实验室错误。v0.1.3 只把该无效调用作为带标注的诊断输入，分阶段证明它在哪里失败。

CAPod 固定 `L2capSocketFactory` 的注释称先走“API 37 public”，但它传的正是 `TYPE_L2CAP=3 + psm 0x1001`；源码 catch 甚至写了“does not support TYPE_L2CAP”，随后回退 `HiddenApiBypass` → `createInsecureL2capSocket`。所以 CAPod 在 Pixel/GrapheneOS 等上的 AACP 成功不能算公开 API 成功；实际连通来自非公开回退。LibrePods 更直接，只走隐藏构造器与 native exemption。`:corelab` 没有反射、JNI、hidden exemption、Xposed、Shizuku 或 root，因此其意义是证明公开阻挡，不是绕过它。

LibrePods 固定版本通过 `BluetoothSocket.declaredConstructors` 尝试多种 PSM 构造器，JNI 调 `VMRuntime.setHiddenApiExemptions`，并申请 `BLUETOOTH_PRIVILEGED` 等特权用于系统设置融合、断开或 VendorID 功能。VendorID／Apple 身份伪装仍需要 root/Xposed，但**隐藏 API 的基础 AACP 读写不必与 VendorID 功能捆绑**。其 README 与 #487 的维护者回复指出：旧 Fluoride／部分 ROM 的经典 L2CAP 通道模式问题已进 AOSP，Android 17 是修复基线；属于系统栈兼容性，不代表公开 Java API 新增了 BR/EDR socket。

CAPod #215 也早已记录：把 `0x1001` 交给公开 LE 方法会在 `L2CA_RegisterLECoc` 报 “Invalid BLE PSM”，之后只能反射隐藏 `createInsecureL2capSocket`；该贴指出非公开 BR/EDR raw L2CAP 长期不是第三方公开能力。新 API 37 的公开 settings 只增加了 RFCOMM／LE 配置方式，没有补上经典 Apple PSM 入口。

### 按手机范围的证据

| 范围 | Android 17／普通无 root 证据 | 能说明什么 |
| --- | --- | --- |
| Google Pixel | LibrePods #690：Pixel 10 Pro、A17、Pro 3 `A3065`、Play 非 root/no-Xposed；直接切换听音模式成功，物理长按另有重连竞态。#538：Pixel 10 Pro XL A17 QPR2 工作；GrapheneOS Pixel 8 Pro A17 + Pro 3 工作。CAPod 测试记录 Pixel 8、A17 Beta、A3064 的真实 AACP 捕获。 | 这些是**非公开 socket 回退 + 已修复系统栈**的成功，不是公开 `BluetoothSocketSettings` 允许 BR/EDR；仍不替代 owner 的具体 build。 |
| Samsung One UI 9 | #538：S25 Ultra／One UI 9.0／A17 工作并有重复确认；#1023：Z Fold 7／A17／Pro 3／非 root，左耳“听音模式”工作，失败项是数字助手。#860：CAPod 可在 S24 Ultra／A17 连接 Pro 3，LibrePods 当时因另一应用占用而不识别。 | 证明隐藏回退在相应系统栈可通；不改变公开 API 拒绝，也不能用来预测 Honor。 |
| 其他非 Google ROM | #538：vivo X Fold6／OriginOS 7／Pro 3 报告可直接切 ANC；Motorola Razr Ultra、Nothing Phone 4a Pro 的 A17 build 有工作报告。#700：Motorola Evolution X A17 + root/Xposed 的 VendorID hook 导致断连，去掉该 hook 后基础功能稳定。 | Android 17 修复不限于 Pixel；成功应用使用非公开回退。高版本号不等于 ROM 已合入修复，VendorID 是另一层风险。 |
| Honor／MagicOS Android 17 | owner 真机两次尝试候选 1/2、2/2，均在公开 settings 聚合 IAE；v0.1.3 的 AOSP API 37 无设备探测进一步定位到 `setSocketType(TYPE_L2CAP)`。CAPod/LibrePods 固定 issue 检索未找到 Honor／MagicOS 专属的公开 `BluetoothSocketSettings` 兼容报告，宣称的 Android 17 支持均指隐藏回退。 | 公开 settings 拒绝与 Honor ROM 的隐藏经典 L2CAP 连通性是两个问题。现无证据断言 Honor 隐藏路径成功或失败；不能把两次公开 IAE 归为耳机/候选错误。 |
| OPPO／OnePlus／realme | #947 仅报告 OPPO A17、Pro 3、v1.0.4 不识别，未给日志／占用情况；#538 的 vivo OriginOS 7 是成功。 | 不把 OPPO A17 一概判失败；先排除另一 AACP 应用、再取本机错误层。OEM 内置电池／入耳支持不等于开放 ANC。 |
| 模拟器／无真实配对 | 本轮 AVD API 37 可启动 `:corelab`，无已绑定经典设备、零 Apple payload；`:probe` AVD 同样零样本。 | 仅证明权限、启动和失败态可复现，不证明系统栈能对 Pro 3 建链。 |

因此要分开三件事：**协议层**的 AACP 握手、通知、`0x09` 控制包已被捕获；**系统栈**在带有 AOSP 修复的 Android 17 上可经隐藏经典 L2CAP socket 与 Apple 互通；**公开 SDK**没有给普通应用这个 BR/EDR socket 入口。即使不用 root/Xposed，像 CAPod 这样的独立研究 APK 仍通过 hidden API exemption／反射调用 `@Hide createInsecureL2capSocket`，这是与“只用公开 API”不同的合规与产品边界。Lilt MIT 路线不能把这层偷偷搬进 corelab/main。

## 3. Pro 3 的电量、入耳与听音模式

### AACP 握手和只读通知

CAPod `DefaultAapDeviceProfile.kt` 在当前 main 中发送会话握手 `00 00 04 00 01 00 02 00 00 00 00 00 00 00 00 00`，随后发通知订阅 `04 00 04 00 0f 00 ff ff ef ff` 与 `04 00 04 00 0f 00 ff ff ff ff`。LibrePods 也使用同一握手和 `0x000F` 全通知订阅。`0x001D` 信息包含名称、型号、固件、序列号等，`0x0030/0x0031` 含私有关联密钥；首轮不展示、请求或保存这两类包。

### `0x4D` InitExt 是否为基础读数所必需

**当前证据不足以断定电量、入耳、当前模式的首次通知或后续变化依赖 `0x4D`；也不足以排除这种依赖。** 固定来源能证明的内容如下：

- CAPod `AapConnection.connect()` 的顺序是 socket connect → 握手 → 两次通知订阅 → `encodeInitExt()` → 才启动读循环。包体是 `04 00 04 00 4d 00 d7 00 00 00 00 00 00 00`。因此它的真实 Pro 3 捕获证明了这些字段在“已经发过 InitExt”的会话中可解析，却没有提供同一固件、同一动作、省略 `0x4D` 的反事实对照。
- CAPod `AapDeviceProfile.encodeInitExt()` 的注释把 `0x4D` 描述为在 H2+ 设备上启用高级功能（Adaptive Transparency、播放中的 Conversational Awareness），旧型号静默忽略；它并未把它声明为电池、入耳或当前模式通知的前置条件。
- LibrePods `AAP Definitions` 把通知请求单独描述为接收电量、入耳和噪声控制通知所需；特殊功能包用来启用播放中的 Conversation Awareness 和 Adaptive Transparency。这支持“基础通知预期由 `0x0F` 开启”的设计解释，但 LibrePods 也常规先发该功能包，同样没有省略它的独立成功负对照或真实设备 A/B 记录。
- OpenPods 只走 BLE，不能为 AACP 初始化顺序提供反证。本轮没有 Pro 3 真机，更不能把“源码注释说是高级功能”升级成“基础字段已证明不依赖”。

所以 `:corelab` 把因果验证本身纳入实验，不把 `0x4D` 静默塞进基线。默认只发握手与两次订阅，并开始记录；只有在用户明确确认后，才可在**同一个已打开的 AACP socket** 手动补发一次 `0x4D`。这个步骤预期只初始化当前协议会话的高级能力，不是 `0x09/0x0D` 听音模式写入，不改变本实验的模式；它也不是密钥请求或权限提升。关闭 socket 后本应用不重放它，耳机端是否另有任何持久效果不作承诺。

| 观测 | 能得出的结论 | 不能得出的结论 |
| --- | --- | --- |
| 默认基线收到合法 `0x04/0x06/0x09 0x0D` | 本次会话、这些帧在未发 `0x4D` 时已出现；若之后物理改变入耳／模式仍收到新帧，也支持后续变化不依赖它 | 单一帧不能覆盖所有固件和所有生命周期；不能由此断言其他高级功能不依赖 |
| 默认基线已有 AACP 回应但无目标状态，补发 `0x4D` 后出现 | 建立了一个“无 `0x4D` 未见、补发后见”的时间关联，值得用 HCI 和重复试验追查 | 可能是消息延迟、订阅生效或固件时序，不能仅凭先后证明 `0x4D` 因果 |
| 默认基线有回应、补发后仍无目标状态 | AACP 通道和某种协议回应存在；`0x4D` 没有解决目标回读 | 不能把失败写成“没有通道”；还应查订阅覆盖、固件字段或包解析 |
| 默认基线无任何回应；补发后仍无回应 | 握手／协议通道未形成有效回应，不能归为“只是缺初始化” | 不能仅凭 `socket.isConnected` 声称 AACP 已连通 |

`AapReadOnlyParserTest` 固定默认三个出站包不含 `0x4D/0x09/0x30/0x31`；`AapReadOnlyObservationTest` 固定可选包只能一次、基线与补发后阶段分开，以及“有回应无目标”与“无回应”的不同结论。

| TLV／包 | 字段 | 候选解码 | Pro 3 状态 |
| --- | --- | --- | --- |
| AACP 消息 opcode `0x04` | 计数，然后每个组件 5 字节 `[component,01,level,status,01]` | 组件左 `0x04`、右 `0x02`、盒 `0x08`；level 为 0–100；status 1 充电、2 放电、4 断开、5 优化充电；0 未知 | CAPod `AirPodsPro3AapSessionTest` 固定了 A3064／Pixel 8／A17 Beta 捕获，包括充电和离盒两例；完整百分比，不依赖 BLE 密钥 |
| AACP 消息 opcode `0x06` | 两个 placement 字节 | `00` 在耳、`01` 离耳、`02` 在盒；主／副角色不是静态左右 | 同文件有 Pro 3 真实样本；`0xFF/0x03` 等扩展值在别的来源视为断开，本工具只认 0–2 |
| AACP 控制回读 opcode `0x09`、identifier `0x0D` | 单字节 mode | 1 Off、2 ANC、3 Transparency、4 Adaptive | Pro 3 固定捕获包含 `0D 02/03/04`，测试注释把透明／自适应切换标为已听感验证；不是从 Pro 2 外推 |

候选写入命令与回读是同一形态：`04 00 04 00 09 00 0D <mode> 00 00 00`。这只列协议字段，**`:corelab` 不发送含 `0x09`、`0x30` 或 `0x31` 的包**；默认路径也不含 `0x4D`，并有单测固定这些边界。

### 能力、配置位与差异

CAPod 当前 `PodModel.AIRPODS_PRO3` 和 LibrePods `AirPodsPro3` 都把耳塞型号列为 `A3063/A3064/A3065`，并把 Pro 3 映射到听音模式、自适应、入耳检测、降噪单耳等能力；这是两套第三方源码的型号表，不是 Apple 给安卓的注册表。AACP 中已观察到的是：

- `0x0D` 是当前模式可读写单字段；
- `0x1A` 是长按循环的启用模式 mask：bit 0 Off、bit 1 ANC、bit 2 Transparency、bit 3 Adaptive。它是配置掩码，不是“硬件一定支持这些模式”的通用 capability bitfield；
- `0x34` 是 Allow Off Option，wire bool `0x01` 开、`0x02` 关。LibrePods 明说新固件必须先启用它才能切 Off；这与模式写入是两个独立字段，首轮不得合并盲发；
- 双方公开代码没有给 Pro 3 一份可靠的“最低固件 → 每个功能”矩阵。固定证据至少覆盖 `A3064` 的早期 A17 Beta 捕获、`A3065` 的稳定 Pixel 报告，以及 #1023 中 `8454800` 的三星报告；这些不能推出所有固件一致。

已有真实风险和恢复边界：

1. CAPod #594 和 open PR #798 报告部分 Pro 3 固件对 Adaptive 写入实际切换后，会按正常延迟回显 `0D 01`（Off）；#798 只是待硬件确认的草稿。因此“回显 Off”不能自动触发重复写入；自动重试曾造成误报和潜在状态漂移。
2. LibrePods #690 中非 root Pixel 17 能直接切模式，但物理长按映射在重连／长时间连接后失效，需重启应用或接 Mac 恢复；这是独立初始化竞态，不是 L2CAP 无法连。
3. 旧 AACP 文档的 value 4 曾称 “Adaptive Transparency”，当前 CAPod/LibrePods 对 Pro 3 把它叫 Adaptive Audio；名称演化不能用来推测旧 Pro 2 固件等价。
4. VendorID 的透明模式定制、听障、单耳 ANC 等不是基础 `0x0D` 的控制范围。#700 显示在已修 A17 上再启用旧 hook 反而制造断连。首轮不碰。

## 能力矩阵

| 能力 | 可能机制 | Android／OEM／权限 | Pro 3 证据等级（本轮） | 当前结论 | 最小验证 |
| --- | --- | --- | --- | --- | --- |
| 广播电量 | 无密钥 27 字节公开 nibble；或 AACP 密钥后的加密增强 | 公开 BLE API；`BLUETOOTH_SCAN`；不声明 `neverForLocation` 时准备位置权限；适用于可携带 AOSP 17 修复或至少能接收 BLE 的 ROM，BLE 本身不等同 AACP 修复 | **B+C**：CAPod 固定公开 Pro 3 样本与 Live BLE 日志；OpenPods 公开 Pro3 问题与型号；本仓库 **D** 工具，AVD 无样本，无 E | **可行候选**：无 root 可粗读；完整百分比和地址归属需更多证据／密钥；不是稳定标准 API | `:corelab` 或 `:probe` 收至少 3 条 payload，覆盖已知模式／入耳变化，与 Apple 同时核对 |
| AACP 电量 | 隐藏经典 L2CAP `@Hide createInsecureL2capSocket` → PSM `0x1001` → 握手和通知订阅 → opcode `0x04`；公开 settings 不接受此组合 | 需 hidden API exemption／反射或系统组件；CAPod 可无 root 但非公开；MIT 公开 API 应用在 settings-build 即拒绝 | **A1+B+C+D**：AOSP 源码与 Android17 AVD 正负对照、CAPod 实际走隐藏回退的真实 Pro3 测试、owner 公开设置拒绝 | **协议与系统栈可经非公开路径做；MIT 公开路径不可行**。`0x4D` 依赖未知只在 socket 建立后才有意义 | v0.1.3 阶段诊断只证明公开阻挡；Honor 兼容性须另用 GPL CAPod/独立专用 lab，不在主 APK 加 hidden/root |
| 入耳 | AACP opcode `0x06`；BLE 广播 bit 5/6 与 bit 1/3 | AACP 同上的非公开传输阻挡；BLE 公开扫描只需 `BLUETOOTH_SCAN` | AACP 上游 **B+C**；BLE **B+C** 但映射有分歧；owner BLE 负样本 | **公开 AACP 读取不可达**；BLE 仅候选，现代／旧式同时保留 | 公开 BLE 继续候选实测；AACP 由独立隐藏 API 研究路线另评 |
| 当前模式读取 | AACP 控制回读 `0x09/0x0D`；BLE 不包含听音模式 | 同 AACP，公开 API 37 不能创建所需 socket | **A1+B+C+D**：Pro3 上游真实样本成立，但 owner/AVD 公开路径在创建前失败 | **上游隐藏路径可行；MIT 公开 APK 不可达** | 不用继续切换 corelab 候选来证明公开设置；若另批 hidden lab，再按基线取 raw 回读 |
| 模式切换 | 隐藏 AACP 上发 `0x09/0x0D {1,2,3,4}`；Off 另受 `0x34` 控制 | 同 AACP；非公开传输是前置门槛，VendorID 不是基础模式门槛 | **B+C**：Pro3 真实捕获及听感验证来自隐藏回退；公开 API 本仓库未发任何模式，owner 在 settings 层拒绝 | **协议层上游可做，公开 MIT 产品路线被 API 阻挡**；Off/Adaptive 回显风险仍在但非本轮原因 | 仅在获准独立 hidden 研究环境且只读成功后，一次单字段写入；当前 corelab 不写 |

## 最小可复现实验

### 本轮已落地的只读 APK

隔离模块 [`:corelab`](../../corelab/README.md) 使用 `minSdk=37`、`targetSdk=37`，包名 `app.airpodsandroid.corelab`，不参与 `:app` 产品界面、发布或依赖。它在同一屏提供：

1. 无厂商过滤的公开 BLE 扫描；只显示 Apple payload 的匿名别名、RSSI、时间、payload hex、保守候选；不显示本地名或地址。
2. v0.1.3 增加无设备公开 API 探测：在内存中分别试 `setSocketType(TYPE_L2CAP=3)`、`setL2capPsm(0x1001)`，再用 `TYPE_LE + PSM 129 + build()` 正对照；它不取权限、不选耳机、不创建 socket。连接实验则逐项标记 settings-build 的五个方法，之后才进入 `createUsingSocketSettings`、`connect` 和连接后的只读收发；只显示阶段、方法、异常类型和稳定分类码，不显示原始异常文本。
3. 若未来使用获准的独立 hidden API 实验环境且 socket 真的建立，既有默认只读约束仍保留：只发 1 个握手和 2 个通知订阅；`0x4D` 默认禁用，仅用户确认后当前会话最多一次，事件按之前／之后标注。不请求 `0x30/0x31`，不写 `0x09`。当前公开 corelab 预期在 settings-build 结束，不会触达这些包。
4. 只解码安全白名单：`0x04` 电量、`0x06` 入耳、`0x09/0x0D` 当前模式、握手回应；其他包（可能含 MAC、序列号、密钥）只显示 opcode 和长度，包体不进入 UI 状态或内存缓冲。单独的纯状态机把基线目标、补发后目标、AACP 有回应无目标、无任何回应分开。
5. 无 INTERNET、文件、导出、备份、麦克风或特权权限；状态只在进程内存，退出即丢。
6. 与 `:probe` 一样使用 edge-to-edge 根视图并消费 `statusBars/displayCutout/navigationBars/IME` insets；外层与滚动容器都裁剪到安全视口，标题、按钮和滚动内容不会进入系统栏。v0.1.1 在同一 API 37 AVD 中把标题 bounds 从 `[52,63][1028,143]` 移到 `[52,195][1028,275]`，记录了修复前后差异；这仍只是 D。

构建与检查：

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon :corelab:testDebugUnitTest :corelab:lintDebug :corelab:assembleDebug
```

产物是 `corelab/build/outputs/apk/debug/lilt-corelab-debug.apk`。本轮 API 37 AVD 安装冷启动成功，UI 显示权限已授予、无已绑定设备；授予权限后启动扫描、等待后停止，显示“共见 0 条 Apple payload”，没有伪造样本。v0.1.3 在无候选设备、无权限请求、无 socket connect 的 AVD 探测中实际得到：`setSocketType(TYPE_L2CAP=3)` → `IllegalArgumentException / INVALID_ARGUMENT`；`setL2capPsm(0x1001)` → `IllegalArgumentException / INVALID_ARGUMENT`；`TYPE_LE + PSM 129 + build()` → `ACCEPTED`。截图见 [公开 API 探测](../validation/corelab-v1/aosp17-public-l2cap-probe.png)，记录见 [corelab-v1.md](../validation/corelab-v1.md)。这是 D 级 Android17 参考实现契约证据，不是 Honor 或 Pro 3 真机互操作。

### owner 手机上最少要采集什么

1. **Honor 环境与最小阶段证据：** 记录 Honor 型号、MagicOS/ROM build、Android release/SDK、安全补丁、未 root/无 Xposed。安装 v0.1.3 后先按无设备“公开 API 能力探测”；预期两项非法参数都 `REJECTED`、LE 正对照 `ACCEPTED`。候选 1/2 与 2/2 已各自触发同一聚合 IAE，不必为了公开 API 再切换耳机；若重跑以留 v0.1.3 证据，每行应明确 `settings-build / setSocketType(TYPE_L2CAP=3)`，即可停止，不能归为候选或耳机身份问题。只有输出真的出现 `createUsingSocketSettings` 或 `connect` 阶段，才进入下一层分析。
2. **Honor 隐藏栈兼容性另测：** 若业务要判断 MagicOS 17 的系统栈能否走经典 PSM `0x1001`，必须用明确接受 GPL/hidden API 的独立 CAPod 或获批专用 hidden 研究包；Lilt MIT corelab 不切换过去。该类实验要看 socket 是否建立、握手回应、`0x04/0x06/0x09 0D`，与公开 settings 拒绝是两个独立结论；目前本研究没有 Honor hidden 路径成功或失败证据。
3. **BLE 真值与证据：** 继续使用公开 BLE。Apple 端记下左右／盒电量、充电、是否在耳、盒盖与模式；匿名 payload 只有在出现公开 `07 19 01 27 20 ...` 且与 Apple 真值一致时才是 Pro3 候选证据。当前 `07 11 06 ...` 与 `0x10/0x12` 负样本保持未知。
4. **若未来获准 hidden 只读实验室：** 仍先测默认握手／订阅，不发 `0x4D`；出现合法数据后映射到四个安全包 `ConnectResponse(01 00...)`、`0x04`、`0x06`、`0x09 00 0D`。原始 MAC、密钥和序列号留在仓库外；补发 InitExt 与物理变化只在独立阶段观察。

### 只有只读成功后，才设计写试验

这一节只适用于未来获批、明确接受隐藏 API／GPL 边界的独立研究环境；当前公开 corelab 到不了这一步，也不得为到达它而加反射或 root。停止条件很具体：收到合法电量、入耳和当前模式回读；用户已在耳机上选中一个可恢复的非 Off 模式；Apple 或物理按键能切回来。下一版仍应是隔离 lab，只增加一个字段：先选 ANC／通透中与当前不同的一项，发送一次 `0D 02` 或 `0D 03`，不自动重试，不与 `0x34` 或其他字段并发。若本轮刚手动补发过 `0x4D`，先断开重开一个默认基线会话并重新确认回读，避免把会话初始化、写入和恢复混在同一次观察中。等 3–5 秒，读控制回显、听感、Apple 后续显示和物理按键；无变化、断链、重复 Off 回显都停止并物理长按／Apple 恢复。Off 需单列先读 `0x34`、备份并一次只改该开关；Adaptive 的假 Off 回显未定案，不进入首个写入。

## 许可证与分发边界

LibrePods、OpenPods、CAPod 都是 GPL-3.0，CAPod 中基于 LSPosed HiddenApiBypass 的局部又带 Apache-2.0 来源；不能把这些 Android 源码、native 或测试实现直接复制／链接进 MIT 的 `:app`、`:probe` 或 `:corelab`。本轮只独立实现了公开 API 调用、失败诊断和白名单协议事实；测试里的 27 字节公开广播是可归属的捕获数据，不含 MAC、密钥或序列号，也不是抄录一段 GPL 实现。若 owner 想快速判断 Honor 的隐藏 L2CAP 兼容性，可直接安装上游 CAPod／LibrePods 这类独立运行的 GPL 应用，和 Lilt 主 APK 分开；MIT 主产品的 AACP 路径目前被公开 API 阻挡，能继续产品化的是公开 BLE，而不是把 hidden bypass 搬进 corelab。

## 来源

### Android 官方／本机 SDK

- [BluetoothSocketSettings](https://developer.android.com/reference/android/bluetooth/BluetoothSocketSettings) 与 [Builder.setL2capPsm](https://developer.android.com/reference/android/bluetooth/BluetoothSocketSettings.Builder#setL2capPsm(int))；本轮另以本机 API 37.0／37.1 `android.jar` 的 `javap -public` 核对。
- [BluetoothDevice.createUsingSocketSettings](https://developer.android.com/reference/android/bluetooth/BluetoothDevice#createUsingSocketSettings(android.bluetooth.BluetoothSocketSettings))、[BluetoothSocket.TYPE_L2CAP](https://developer.android.com/reference/android/bluetooth/BluetoothSocket#TYPE_L2CAP)。
- AOSP `android-17.0.0_r2` 实现：[BluetoothSocketSettings](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/framework/java/android/bluetooth/BluetoothSocketSettings.java)、[BluetoothDevice.createUsingSocketSettings／隐藏经典 socket 工厂](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/framework/java/android/bluetooth/BluetoothDevice.java)。实际校验是 `setSocketType` 仅 RFCOMM／LE、LE PSM 128..255，`@Hide createInsecureL2capSocket` 才接受经典 16 位 PSM。
- [Android 蓝牙权限](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)、[BLE 扫描](https://developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices)。
- [Google Issue Tracker 371713238](https://issuetracker.google.com/issues/371713238)，由 LibrePods #487 维护者回复和 CAPod #538 指向 AOSP 经典 L2CAP 修复。

### CAPod（固定 main `60e5603`）

- [L2capSocketFactory](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/common/bluetooth/l2cap/L2capSocketFactory.kt#L13-L102)：注释称公开 API 37 优先，但它传入不被 Builder 接受的 `TYPE_L2CAP=3 + 0x1001`，catch IAE 后实际回退 `HiddenApiBypass` → `@Hide createInsecureL2capSocket`；这解释了为何 Pixel 报告可与“公开入口拒绝”同时成立。[AapConnection](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/aap/engine/AapConnection.kt#L75-L125) 是 socket 建立后的 PSM `0x1001` 握手、通知订阅、InitExt 与会话状态机入口；[AapDeviceProfile.encodeInitExt](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/aap/protocol/AapDeviceProfile.kt#L48-L58) 写的是 H2+ 高级功能范围。
- [DefaultAapDeviceProfile](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/aap/protocol/DefaultAapDeviceProfile.kt)：握手、订阅、控制字段；[AapControlId](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/aap/protocol/AapControlId.kt) 的 `0x0D/0x1A/0x34`。
- [AirPodsPro3AapSessionTest](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/test/java/eu/darken/capod/pods/core/apple/aap/devices/airpods/AirPodsPro3AapSessionTest.kt)：标明真实 A3064／Pixel 8／A17 Beta 捕获，含电量、`0x06` 入耳、`0x0D` 模式与听感切换；其中也含不应扩散的敏感字段，本项目未摘录它们。
- [ProximityPairing](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/ble/protocol/ProximityPairing.kt)、[ApplePods](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/ble/devices/ApplePods.kt)、[DualApplePods](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/ble/devices/DualApplePods.kt)、[AirPodsPro3](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/ble/devices/airpods/AirPodsPro3.kt) 和 [public fixed fixture](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/test/java/eu/darken/capod/pods/core/apple/ble/devices/airpods/AirPodsPro3Test.kt)。[PodModel.AIRPODS_PRO3](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/main/java/eu/darken/capod/pods/core/apple/PodModel.kt#L307-L339) 列型号与功能表。
- [AirPodsGen4Test 的 #603 回归帧](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/app/src/test/java/eu/darken/capod/pods/core/apple/ble/devices/airpods/AirPodsGen4Test.kt#L45-L57) 与 [CAPod #603](https://github.com/d4rken-org/capod/issues/603)：连接期 type `0x07`、非 `0x01` prefix 的邻接反例；它只支持“疑似连接期非明文变体”的上下文，不是本次 `0x06` prefix 的身份证明。
- [ROM compatibility #538](https://github.com/d4rken-org/capod/issues/538)：AOSP 17 修复范围、Pixel／GrapheneOS／Samsung／vivo／Motorola／Nothing 报告及单持有者限制；[#598](https://github.com/d4rken-org/capod/issues/598) 的 Pro 3 Live BLE 盒盖日志；[#594](https://github.com/d4rken-org/capod/issues/594) 与 [open PR #798](https://github.com/d4rken-org/capod/pull/798) 的 Adaptive→Off 假回显风险。
- [CAPod #215](https://github.com/d4rken-org/capod/issues/215)：公开 LE L2CAP channel 对 `0x1001` 报 “Invalid BLE PSM”，随后只能尝试隐藏 `createInsecureL2capSocket`；评论记录 Android 长期没有给普通应用 BR/EDR raw L2CAP 的公开入口。
- [CAPod LICENSE](https://github.com/d4rken-org/capod/blob/60e560366443eb527559e85c80b90653d71e7bcc/LICENSE)，GPL-3.0。

### LibrePods（固定 `89356c0`）

- [Android README](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/README.md)：旧系统 root/Xposed、Pixel A16 QPR3 和 Android 17 修复说明。
- [BluetoothConnectionManager](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/BluetoothConnectionManager.kt)／[native exemption](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/cpp/bluetooth_socket.cpp)；[RootlessSupport](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/utils/RootlessSupport.kt)。
- [AACPManager](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/AACPManager.kt)、[BLEManager](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/BLEManager.kt)、[AirPods 型号／Capability](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/data/AirPods.kt)。
- [AAP Definitions](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/docs/AAP%20Definitions.md)（明基样本是 Pro 2 USB-C 7A305）、[control_commands](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/docs/control_commands.md)；[#487](https://github.com/librepods-org/librepods/issues/487)、[#690](https://github.com/librepods-org/librepods/issues/690)、[#700](https://github.com/librepods-org/librepods/issues/700)、[#826](https://github.com/librepods-org/librepods/issues/826)、[#860](https://github.com/librepods-org/librepods/issues/860)、[#947](https://github.com/librepods-org/librepods/issues/947)、[#1023](https://github.com/librepods-org/librepods/issues/1023)。
- [LibrePods LICENSE](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/LICENSE)，GPL-3.0。

### OpenPods、Apple 与研究记录

- [OpenPods PodsStatus](https://github.com/adolfintel/OpenPods/blob/9cd800875f594fa6eb7325dd33d9216c476a5782/app/src/main/java/com/dosse/airpods/pods/PodsStatus.java)、[PodsStatusScanCallback](https://github.com/adolfintel/OpenPods/blob/9cd800875f594fa6eb7325dd33d9216c476a5782/app/src/main/java/com/dosse/airpods/pods/PodsStatusScanCallback.java)、[Pro 3 型号问题 #182](https://github.com/adolfintel/OpenPods/issues/182)、[支持 PR #183](https://github.com/adolfintel/OpenPods/pull/183)；GPL-3.0。
- Apple：[AirPods Pro 3 技术规格](https://www.apple.com/airpods-pro/specs/)、[在 AirPods 上切换听音模式](https://support.apple.com/guide/airpods/switch-between-listening-modes-dev9812f5cc3/web)、[AirPods 与 Android 等非 Apple 设备配对](https://support.apple.com/guide/airpods/pair-airpods-with-a-non-apple-device-dev499c9718b/web)。
- 本仓库：[旧能力矩阵](android-airpods-capability-matrix.md)、[真机验证手册](validation-playbook.md)、[离线探针工具](../../scripts/analyze_probe_apple_adverts.py)、[隔离只读实验室](../../corelab/README.md)、[本轮 AVD 记录](../validation/corelab-v1.md)、[owner 2026-12-31 截图负样本](../validation/owner-probe-2026-12-31.md)。
