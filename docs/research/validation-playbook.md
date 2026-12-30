# AirPods × 安卓真机验证手册

版本：2026-12-30。配套[能力矩阵](android-airpods-capability-matrix.md)。当前仓库没有真机实证；本手册是可执行的下一次实验规程，不是已经完成的测试记录。

## 先定实验要回答什么

第一轮优先回答三个问题：普通安卓 APK 能否在 Android 17 上把 AirPods 当作稳定的标准蓝牙耳机；不用 root 时公开蓝牙栈能否打开 AACP L2CAP 通道；现代广播里的电量、佩戴与外设状态需要多少私有密钥和启发式。AirPods Pro 2 USB-C 更适合当第一台实验仪器，因为 LibrePods 的字段文档明确给出该型号与固件样本，源码支持历史较长。Pro 3、AirPods 4 ANC、旧款 Pro 1 与 Max 用作不同代际的复核，不能互相代替。

### 等级怎样升级

- 一次完整、原始证据齐全的成功或失败记为 **E1：单机实证**；失败本身也是有价值的结论。
- 在至少两个不同厂商 ROM 或两个相隔有意义的固件版本重复，才记为 **E2：可复现边界**。一个用户 issue 或一次成功视频都不能替代本规程的原文日志。
- 写进公开总结时保留：耳机型号与部件号、左右/盒固件、安卓 release/API/build fingerprint、ROM 版本、是标准绑定还是 root/Xposed、应用版本与提交、扫描权限、Apple 对照组、时间与时区。
- A2 官方声明、逆向源码或社区日志永远不能单独升级为 E。只有附件、原始记录和复现步骤齐全才升级。

## 设备、软件与现场

### 最低配置

1. **一台专用安卓实验机。** 首选能升级 Android 17 的 Google 设备，另备一台非 Google ROM；不要先在用户日常机或唯一手机开 root。标准组必须是无 root、未加载 Xposed/Vector/LSPosed 的正常安装。实验机可恢复出厂或在做任何写测试前完成用户数据备份。
2. **真实 AirPods。** 首选 AirPods Pro 2 USB-C（两只耳塞、盒、已知固件）；第二批 Pro 3、AirPods 4 ANC、Pro 1、AirPods Max USB-C；非 ANC AirPods 3 或 AirPods 2 作“不应有 ANC”的阴性对照。充电到 30%–90%，耳朵与发际不遮挡皮肤传感器，环境安静且无其他人同时配对 AirPods。
3. **Apple 对照设备。** 一台系统与 Apple 用户指南兼容的 iPhone 或 Apple silicon Mac，登录实验用 Apple 账户，蓝牙、音频与 Find My 状态可见。只在第一次配对、读取固件和逐项确认苹果端功能时使用它。记录 Apple OS；不把 Apple 页面上的营销结果当作本次观察。
4. **电脑与线。** 可传数据的 USB 线；macOS/Linux 主机有 ADB、平台工具、Wireshark。当前这台上 macOS 已有 ADB、SDK、Emulator 和 tcpdump，但没有 Wireshark/tshark、btmon 或嗅探头；需在实验前安装/接入，不能拿没有射频嗅探器的模拟器代替。
5. **无线旁路观察。** 若要核对重传、BLE 广播条件和配对流，准备能捕获 BLE 及经典蓝牙的 nRF52840 类嗅探器、Frontline/Ellisys 或等价硬件。只抓 HCI 足以看主机向控制器提交的 ATT/L2CAP PDU；它可能看不到空中重传、控制器内部决定和另一主机的流量。用 nRF Connect 等工具时只作射频旁路，不让第二个中央设备抢占实验连接。
6. **隔离的数据目录。** 原始文件有真实 MAC、serial、配对材料或私有关联密钥时只保存在主机受控目录并加密备份；Git 仓库仅收脱敏导出和观察表。

### 版本清点（每轮都重做）

~~~sh
adb version
adb devices -l
adb -s SERIAL shell getprop ro.product.manufacturer
adb -s SERIAL shell getprop ro.product.model
adb -s SERIAL shell getprop ro.build.version.release
adb -s SERIAL shell getprop ro.build.version.sdk
adb -s SERIAL shell getprop ro.build.fingerprint
adb -s SERIAL shell getprop ro.build.display.id
adb -s SERIAL shell dumpsys package android | grep -E 'versionName|versionCode' | head
~~~

把 SERIAL 换成实际设备标识。另记 ROM 名称/版本、安全补丁、Google Play 系统更新日期、是否 root、Magic Mount/Xposed 状态、安装来源和 APK SHA-256。设备序列号在公开版写“已脱敏”，不要原样发布。

### 固件与 Apple 真值

先在 Apple 设置中查看每只耳机、盒的版本并记录。Apple 说明信息可在兼容的 iPhone/iPad/Mac 设置里查看，AirPods 用户指南还有各型号技术规格 [A8][A11][A12]。若 Apple 与安卓私有信息包对固件字符串解释不同，先保存两边原文，不能强行拼成同一个版本号。实验期间关闭实验用 Apple 设备自动切换或至少保持其远离/断开控制，避免两主机同时写设置；把这项配置及是否改动写入记录。只改变一个变量。

## 原始证据先保存，再解释

建议每轮在仓库外或明确排除的 artifacts 目录建立：

~~~text
artifacts/2026-12-30_PRO2_USBC_Pixel17_standard/
  manifest.yaml
  devices/android-properties.txt
  devices/apk-sha256.txt
  hci/original.btsnoop（限制访问）
  hci/air-sniff.pcapng（如有）
  logs/logcat-all.txt（仅限本地；发布前脱敏）
  logs/dumpsys-bluetooth.txt
  logs/dumpsys-audio.txt
  logs/dumpsys-media-session.txt
  logs/app-research-events.jsonl
  observations/run-sheet.md
  exports/redacted.pcapng
  SHA256SUMS
~~~

采集主机侧：

~~~sh
adb -s SERIAL shell dumpsys bluetooth_manager > logs/dumpsys-bluetooth.txt
adb -s SERIAL shell dumpsys audio > logs/dumpsys-audio.txt
adb -s SERIAL shell dumpsys media_session > logs/dumpsys-media-session.txt
adb -s SERIAL bugreport artifacts/2026-12-30_PRO2_USBC_Pixel17_standard/bugreport.zip
shasum -a 256 hci/original.btsnoop exports/redacted.pcapng > SHA256SUMS
~~~

在安卓“开发者选项”按本机说明开启“蓝牙 HCI snoop log”，执行配对、播放、断开等场景后取 bugreport。文件在 bugreport 中的位置和抓取条件因 Android/ROM 而异；旧设备可能在 /sdcard/btsnoop_hci.log。先保存原始 zip 及完整日志，再用 Wireshark 打开 btsnoop，不要只保存二次截图。实验机若支持实时 btsnoop 更好；主机 Linux 可用 BlueZ btmon -w 记录。btsnoop 中控制命令可能可见而密钥/管理事件被厂商省略，不能用“抓不到明文”直接证明耳机拒绝。

旁路嗅探器保存 PCAPNG；Wireshark 记录版本和加密状态。用 btl2cap.psm、bta2dp、btavctp/btavrcp、bthfp、btatt、btsmp 及 BLE 广播字段定位；Apple 厂商广播可先按 company ID 0x004c 与原始 payload 标记。经典链路加密时是否可解取决于控制器/嗅探器是否提供密钥；无法解时仍保留方向和密文长度。需要解析 AAP 时，用固定提交 2e98222 的 pabloaul/apple-wireshark 插件，并附 Wireshark 版本、Lua 错误与原始字节；插件注释中的猜测不等于定论 [B12]。

研究 APK 最好输出只含脱敏事件的 JSONL：monotonic timestamp、场景 ID、设备角色别名、transport、状态、权限结果、scan RSSI/广播原始十六进制（脱敏后）、解析结果与原始字段长度、MediaKey code/action、GATT status。不要输出 IRK、ENC_KEY、L2CAP key、serial、完整 MAC、用户通知内容或通话音频。原始密钥只在隔离原始层保留。

## V00：基线与配对隔离

1. 清点并散列 APK、固件、Android build、Apple OS 和嗅探工具。核对三台设备时间。
2. 在实验机移除旧绑定，AirPods 按官方方式进入配对：旧款按盒背按钮到白灯；AirPods 4/5/Pro 3 的盒操作不同；Max 按听音模式按钮到白灯 [A2]。
3. 不用私人 Apple 账户或用户日常耳机；记录实验用 Apple 设备是否曾经配对、是否自动切换、AirPods 是否处于多主机状态。
4. 分别保存：仅耳机附近未配对；经典已配对未播放；A2DP 播放；HFP 通话；断开；盒合上。给每段写 UTC/本地开始结束时间，便于与 HCI 对齐。
5. 阴性：在隔开 10 米或关闭实验机蓝牙时不应被记成附近广播；关蓝牙后旧状态必须过期。

配对观察字段：ACTION_FOUND 的设备、address type、bond state、type；ACTION_BOND_STATE_CHANGED 的 BOND_NONE/BONDING/BONDED 与原因；A2DP/HFP 连接状态；实际 AudioDeviceInfo 路由。把系统配对成功、profile 连接、音乐出声视为三个独立信号。

## V01：A2DP、HFP 与媒体键

### 标准通路的触发

1. 手机系统配对并从音乐应用向 AirPods 播放 30 秒 440 Hz/正常曲目，记录 AudioManager 输出设备、A2DP 状态、SCO 是否关闭和是否真听到声音。只把系统状态显示连上但无声记为失败。
2. 在 AirPods 上依次单次、双次、三次、长按（按型号能力），观察活动 MediaSession 回调的 KEYCODE_HEADSETHOOK/PLAY_PAUSE/NEXT/PREVIOUS 等与播放器动作。Google 默认媒体回调映射可作对照 [D8]，但厂商播放器可能自行处理。
3. 从研究 APK 用 AudioManager.dispatchMediaKeyEvent 对 DOWN/UP 成对发送播放暂停、下一首；记录活动会话、旧/新播放状态。再停掉本应用，验证它没有获得控制其他应用的常驻特权。
4. 在两个应用分别拥有媒体焦点时重复，记录前台活跃与会话优先级；不要把控制“当前会话”写成直接控制耳机固件。
5. 发起真实来电或隔离的实验通话，接听/结束，分别记录 HFP 连接、SCO/通信设备、麦克风源和实际双向音频。用音频环回识别录到的是耳机还是手机麦。不要在未告知的真人通话中录音；用测试账号/实验号码。
6. 在系统设置执行断开/重连，与 A2DP、HFP、ACL、AACP 各自状态对齐。若打开私有 AACP 实验层，专门复测断开后 AirPods 是否又被拉回，记录 3、10、40 秒等窗口；这是 [C1] 的独立复现机会。

客观成功：A2DP 时扬声器/手机不外放且耳机可闻；dumpsys 与回调相符。HFP 时必须同时有录音源/播放路由与可懂的双向音频；只看 profile 数字不够。失败包括权限拒绝、绑定失败、显示播放而无声、音频仍走手机、录音来自手机麦、SCO 卡在 connecting、断开后自动回连。

## V02：BLE 广播的字段与稳定性

### 场景组

对每个固件/型号分别做：仅合盒；开盖双耳在盒充电；开盖双耳在盒不充电；一只离开盒；两只都入耳播放；取下一只；两只离盒不播放；AirPods 已连 Apple、已连安卓、全部断开。每场景至少静置 60 秒、重复 3 次、记录距离约 0.1/1/3 米。一次只取下一个变量。

研究 APP 仅用公开 BLE 扫描，记录 ScanResult 时间、地址、地址是否变化、RSSI、model/manufacturer TLV 原始字节和解析状态。Apple 公司 ID 是 0x004c；OpenPods 从 27 字节厂商数据读取 10% 档电量并曾在 10 秒内选最强、RSSI 至少 -60 dB 的样本 [B10][B11]。现代实现会用 AACP 下发的 IRK 验证轮换地址、用 ENC_KEY 解后段 [B8]；第一轮无 root 标准 APP 不请求任何密钥，因此应把地址关联与解密另列为失败/未覆盖。

### 每次保存的真值

同时人工记 Apple 显示的各部件电量、是否充电、在盒/在耳、盒盖与型号，并截图（序列号遮盖）。把安卓解析写为原始 nibble/byte 与解释两列：旧广播低半字节 0–9 映射 0–90%，A–E 被某源码映射为 100%，F 表示无值；新实现可得到更细的电量 [B8][B11]。如果两种代码对同一字节解释不同，保留分歧。

成功要求：样本重复且与 Apple 的档位/充电/在耳状态一致；拔下与戴回在合理预期窗内变化；过期后清除。分别统计可见率、延迟、翻转/盒值错误、旧值滞留、RSSI 跨模型重复。只有 OpenPods 成功报告而没有你的原始包，不算 E。Max 要单列，因为它没有左右耳塞/盒三组件，且 [C6] 已出现错误。

## V03：GATT 与原始 ATT 的边界实验

这一段先做被动枚举，禁止一开始写未知 handle。

1. 公开路径：仅在扫描结果对其 connectGatt 返回成功、服务枚举完成后，导出 service UUID、characteristic UUID、properties、permissions、descriptor/CCCD。记录 onConnectionStateChange、onServicesDiscovered 状态，读取只选明确声明可读的标准特征（例如对端确实暴露时）。
2. 对每个读尝试记录 GATT_SUCCESS、GATT_READ_NOT_PERMITTED、INSUFFICIENT_AUTHENTICATION、INSUFFICIENT_ENCRYPTION、REQUEST_NOT_SUPPORTED、超时或连接丢失。不要自动循环认证、配对或改系统安全设置。AOSP 会在某些认证/加密错误后自动重试，详见 [D10]。
3. 将标准 GATT 枚举与 LibrePods 原始 ATT 路径分开：其 ATTManager 直接向经典 L2CAP PSM 31/0x001F 发 PDU，并仅在 Xposed VendorID hook 条件下打开；handle 0x18、0x1B、0x2A 是其实现中的数字，不是标准 UUID，且 Loud Sound Reduction 的 CCCD 行被注释为“不工作” [B3][B6]。
4. 不经 Apple/安卓真机复现，不把这些 handle 直接发给其他型号。只有在基线、只读枚举、Apple 对照和恢复者都到位后，才在所有者批准的隔离耳机上尝试已固定源码中的单字段写。先读回通知，再写一个值，再读；每次只改一项。

判定：公开 GATT 能发现一个服务只证明服务存在。要标“可读/可控”须有对端 callback 成功、读回/通知变化、实际功能变化和 Apple/物理按键一致证据。写入 API 返回 true 或 socket flush 不是成功。

## V04：AACP 连通、电量、入耳和设备信息

### 连接办法与硬件分层

使用固定提交 89356c0 的 LibrePods 可审阅研究行为作为探针，不为最终 APK 引入其私有连接代码。A：先记录该型号在目标 Android 版本是否被项目根逻辑列为无需 root；B：普通安装、无 Xposed/root，观察是否能建立；C：才在一次性实验机加载所需 root/Xposed，范围只限蓝牙系统进程。每层使用完全相同的耳机、固件、Android build、操作和抓包。

代码背景：AACP 是经典 L2CAP，PSM 0x1001/4097；Android 实现反射构造器来创建该 socket，并在连接后发握手、设功能位、请求通知和私有关联密钥。多数普通机型会被隐藏 API/蓝牙栈挡住 [B2][B3][B5]。不要根据模拟器图标或 UI 显示连接判定成功：要同时看 socket 实际连接、HCI/旁路 L2CAP 数据、应用解析和耳机行为。

先保存连接失败/成功时间线与异常类型：ClassNotFoundException/NoSuchMethodException/Access/隐藏 API 异常、SecurityException、连接超时、socket 立即关闭、连接成功但无包、只收包不发控制。这样才能把失败归到安卓栈、权限、协议或固件。

### AACP 基线字段

- **握手：** 文档给出 0x1001 L2CAP、握手字节及功能位；握手后耳机才会响应部分请求 [B7]。原始字节以文档/固定源码为准，抓包确认长度和耳机回复，勿凭截短日志手写新序列。
- **通知订阅：** opcode 0x0F；源码请求掩码 0xFFFFFFFF，文档有 PacketLogger 样本 [B4][B7]。成功信号是随后收到预期 opcode；订阅写入无回复只能算已发出。
- **电量：** opcode 0x04；文档样本为 22 字节、组件 Case=08、Left=04、Right=02，每组件有百分比和充电/放电/断开状态 [B7]。例如样本可读为左 100%、右 99%、盒 17%。将每字段与 Apple 逐项同时刻对照；拔插/盒盖/充电变化时观察主动推送、延迟与休眠。盒值在广播路径可能沿用旧值，AACP 也须查是否缺报。
- **入耳：** opcode 0x06，8 字节 packet 内主/副状态 [B4][B7]。摘下/戴回每只耳、同时操作、单耳使用、耳机在盒、AirPods Max 光学/位置传感器分别测。记录到包到物理动作的延迟、漏包、主副切换。
- **型号/固件/序列：** opcode 0x1D，文档称连接时由耳机主动发，不能请求；字段含名称、型号、版本、左右序列号，但版本含义/后续字节仍有问号 [B7]。逐项与 Apple 设置和外壳印字对照；不把版本 1/2/3 或 updater identifier 猜成耳机固件。
- **功能位：** 0x4D 等对行为有影响，某些功能位与固件/Apple 身份有关；保持源码原值并记录，不要为了“让界面出现”批量乱发 [B4][B7]。

成功：同一时刻收到方向、opcode、长度可解释的包；字段随客观动作变化；与 Apple 真值吻合且重复。失败：无 L2CAP 连接、无通知、仅固定旧值、型号不符、断链、字段与 Apple 矛盾。

## V05：模式与设置的写入试验

仅在 V04 成功、耳机已备份设置且能用物理按键/Apple 设备恢复时进行。每次只写一个字段，每次写入前保存一个已知状态，写入后等 3–5 秒，记录通知/读回、耳机提示音、实际听感、Apple 设置页面和系统路由，再用物理按键或 Apple 恢复。不要并发写，不试验未识别 payload 长度，不写固件分区/更新命令。

| 目标 | 从哪个固定源码/字段发起 | 成功与失败信号 |
| --- | --- | --- |
| ANC、通透、Adaptive Audio、Off | AACP control 0x09，identifier 0x0D；旧文档在 Pro 2 USB-C 固件 7A305 把 1/2/3/4 列为 Off/ANC/Transparency/Adaptive Transparency [B4][B7]。较新源码直接称 4=ADAPTIVE [B4] | 写入前由 Apple 或耳朵按键设定已知模式；写后同时看到新的状态通知、耳机模式实际变化与 Apple 后续读取一致。只收到 socket 写成功或 UI 自更新不算。Off 不可选、值被忽略、断链、Apple 仍显示旧模式均为失败；有提示音但功能未变也应失败 |
| 自动入耳检测开关 | control 0x09、identifier 0x0A；源码布尔写 1/2 [B4] | 关后摘下/戴回不应再触发自动动作；开后恢复；并观察状态通知与 Apple 设置。重连无声/爆音即停止，记录恢复办法；这是 [C2][C3] 风险 |
| Conversation Awareness | identifier 0x28，值由源码 1/2 表示开关；通知 opcode 0x4B [B4] | 先确认 Apple 支持且开启；安卓写后说话，媒体音量/人声增强实际变化且通知/Apple 一致。安静房间自动音量波动不能当成功；不同固件可能需功能位 |
| Personalized Volume | identifier 0x26 的状态与配置 [B4]；Apple 端功能见 [A5] | 需要多轮环境与偏好数据，短时结果只记“推定/未定”。记录关闭时基线、开启后不同噪声场景的系统音量/用户音量变化及 Apple 状态；不能把 Adaptive Audio 或普通 Adaptive EQ 混入 |
| 通透自定义、响度保护、单耳 ANC | 原始 ATT 的既定 handle/值，或更后面的 AACP 专用标识；模型能力表决定是否开放 [B1][B6][B9] | 先验证 VendorID 身份门控开启前后的只读差异，再单字段写。属性/权限拒绝、超时、chime 但无变化、恢复后丢失均为失败。这是风险最高的一组，不进入首轮产品判断 |
| 两耳长按动作、按压速度/时长 | control 的 0x16、0x39 等及分侧数据；源码/Apple 设置可作对照 [B4][A5] | 改变一个物理长按后实际循环模式/呼出助手，检查另一耳未变、重连后持久。AirPods 1/2 双击、无 ANC 型号及不同力传感器不能共用通过标准 |

通话中的手势与助手另测：在实验来电/通话记录长按发出的动作与通话状态；数字助手须记 Google app 版本、默认助手、锁屏与前台。选择助手无反应是公开 [C4] 中的真实边界；Tasker 办法也只是待复验方案。

## V06：空间音频、头追踪与手势

先用 Apple 设备建立两个明确对照：Spatial Audio 固定与 Head Tracked，头缓慢左右转；记录能否感知声像跟随，并查看 Apple 端设定。蓝牙播放一个同时有固定讲话人/乐器的测试内容，避免所有内容自动变声。

用 LibrePods 探针记录 HEADTRACKING opcode 0x17 的开始/停止发出、返回包长度与原字段，应用校准后的 pitch/yaw、加速度时间序列；对比静止 60 秒、偏航、俯仰、点头、摇头和走路。源码只做帧解析与简单姿态换算，README 明说没有向 Android 输出可用于 HRTF 的完整闭环 [B1][B4]。

四类结论必须分开：A 是否收到稳定运动数据；B 姿态相对 Apple/物理转动是否合理；C 耳机本身在何种模式下产生数据；D 安卓音频引擎是否用这些数据改变空间声场。只完成 A/B 不能写“安卓支持空间音频”。若做自研 HRTF，另需时钟同步、采样率、丢包、延迟、校准和双耳渲染测试，不在本轮蓝牙边界内。Head Gesture 则打出独立 2×2 场景：静止、点头、摇头、走路转头，以接听/拒绝或应用认事件为结果，记录误报和漏报。

## V07：提示音、语音、查找和固件

- **提示音：** 分别区分默认模式 chime、低电提示、入盒/出盒提示、安卓通知/TTS 从耳机听到。安卓 TTS 成功只记通用音频；试图配置专用提示音时先读取，再改一个音量/开关，记录 Apple 和物理提示是否一致。未完整实现前“原生语音播报未知”。
- **Siri/助手：** Apple 非 Apple 配对只承诺听说 [A2]。记录能否由耳机处理“Hey Siri”（预期不能作为安卓承诺）；再用安卓助手测试长按。不要上传唤醒词或通话内容。
- **Find My：** 只检查普通安卓是否有官方入口；不绕过 Apple 账户。对有扬声器盒的型号记型号、Apple 端能否播放、安卓端是否有可审阅实现；不能听到查找声时区分“没有代码路径”与“协议拒绝”。LibrePods README 仅把这些写成计划 [B1]。不要用 BLE RSSI 冒称 Apple Find My。
- **固件：** 读取 AACP 0x1D 与 Apple 显示的版本并保存原值。不要向设备写更新包、发 UARP/证书命令或随意改 updater 字段。若未来研究签名，用离线副本、独立合法硬件和 Apple 公开安全资料，先证明静态认证与回滚边界；目前功能结论是“公开安卓不能承诺，私有更新未知”。

## V08：重命名、本地 alias 与设置持久性

1. 先在系统显示名与配对设备列表中记旧名。通过公开 BluetoothDevice.setAlias 研究其返回码、是否已通过 Companion Device Manager 关联以及权限；AOSP 要求 BLUETOOTH_CONNECT，并有特权或关联条件 [D12]。
2. 修改本地 alias 后，在目标手机系统列表、本应用、另一台从未见过的手机、Apple 设置分别看名称。只改第一项是本地别名，不是耳机改名。
3. 专用测试设备才尝试 AACP rename。源码文档/实现 opcode 不一致，先从固定源码发出短且唯一的无敏感名称，抓包确认 identifier；逐字发送行为见 [C5]，研究探针应只提交完整名称一次。Apple 设置、第二台手机重新配对、重启/合盒后的名称分别记录。
4. 按 LibrePods README 的已知限制，安卓可能仍显示旧缓存名并需移除后重配 [B2]。若需重配，这属于功能成本，不能藏在“改名成功”后面。
5. 对每个成功写入的设置做断连重连、蓝牙关闭开启、手机重启三档持久性测试；分别记录 Android profile、AACP socket、耳机状态与本地缓存。恢复默认并核对 Apple 设置。

## 如何用 Apple 设备做可信对照

| 能力 | Apple 侧只读对照 | 安卓侧响应 | 判定要点 |
| --- | --- | --- | --- |
| 型号/固件 | 兼容 iPhone/iPad/Mac 设置中的型号、固件、serial；印字与规格 [A8] | AACP 主动信息包 | 逐字段一致；版本字符串保留原文 |
| 左右/盒电量 | Apple 电池组件真实状态，同时截屏 | BLE 广播与 AACP 通知 | 同时刻/components 一致；缺值/旧值不得补零 |
| 入耳 | Apple 自动暂停行为或显示 | 广播位/AACP 0x06 | 单耳、在盒与离盒全组合，记录延迟 |
| ANC/通透/Adaptive | Apple 控制中心选择；耳机物理按键独立复现 | 写前/写后通知与听感 | Apple 后续状态、物理行为和安卓回读三方一致 |
| Conversation、Personal Volume | Apple 支持型号开关与真实场景触发 | AACP 字段与动作 | 功能模式开关/自适应响应分开，长时重复 |
| Spatial/头追踪 | Apple 的 Fixed/Head Tracked/Oﬀ 与转头听感 [A6] | 私有头动包/渲染 | 包存在只证明输入；需证明安卓端声场闭环 |
| 查找/固件更新 | Apple 端实际能力与账号限制 | 安卓是否仅有计划/未知路径 | 不把 Apple 通用能力复制成安卓结果 |

Apple 端改变耳机模式会发出自己的控制包，可能比安卓场景早出现。每段前先恢复，再清空观察窗；不要同时操作 Apple 与安卓控制器。Apple 可以作为恢复工具，不是安卓实验的控制器。

## 一轮结束时的记录与停止条件

每个能力至少写一行：结论状态、证据等级、适用型号/固件、Android/ROM、成功次数/尝试次数、客观信号、失败方式、原始文件 SHA、复现步骤、是否与 Apple 一致。示例：

~~~text
C-ANC | Pro 2 USB-C Axxxx / 固件原文 / Android 17 build | 标准无 root |
尝试 10，模式回读一致 9，实际模式改变 9，1 次 socket 关闭；Apple 对照一致 9。
证据：E1；原始 exports/run07... 脱敏包 SHA-256...；恢复用右耳长按。
结论只适用于这些版本。
~~~

遇到耳机反复断链、持续无声无法由物理按键恢复、异常发热/耗电、系统蓝牙崩溃、出现未知固件/更新状态，立刻停止写测试，断开实验主机，必要时用 Apple 设备恢复/重置专用耳机。不要把清除系统数据当作唯一恢复方法，也不要继续扩大调试日志中的密钥收集。

## 第一台硬件的推荐顺序

1. **先做 V00–V01：** 不装私有 hook，建立标准安卓音频与媒体键基线。若连标准路径都不稳定，先解决 ROM/权限/对照组，不进入逆向。
2. **再做 V02：** 用最便宜的公开 BLE 扫描得到真实广播分布，检验电量是否足以做首版“存在但在某些场景不可靠”的观察层。
3. **最关键的下一项是 V04 的无 root AACP 连通性。** 在同一台 Android 17 机器和已知 Pro 2 USB-C 上，将标准插件、受控 LibrePods 探针、HCI/旁路抓包对齐：记录是否无需反射/root 可建立 PSM 0x1001、收到哪些 opcode、电量/入耳能否和 Apple 同步。它比先扩展 UI 更能决定后续 APK 的主架构。
4. 只有无 root 结果与 HCI 证据清楚，才在一次性 root 机上隔开“安卓栈阻挡”和“耳机协议不答”；再按 V05 验证 ANC，然后测 Conversation Awareness、头动与提示音。
5. 最后换第二家 ROM、第二副耳机与固件重复。所有未测格保持“未知”，不要用类比填满。

## 引用

来源完整 URL、固定提交与访问日期见[主报告原始来源](android-airpods-capability-matrix.md#原始来源)。本文的 [A2]、[A5]、[A6]、[A8]、[A11]、[A12]、[B1]–[B12]、[C1]–[C6]、[D8]、[D10]、[D12] 均指向同一份来源清单。
