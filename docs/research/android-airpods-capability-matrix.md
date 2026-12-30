# 安卓手机读取与控制 AirPods 的能力边界

研究日期与网页访问日期：**2026-12-30**。适用目标是普通安卓手机上、以普通 APK 发布的第三方应用；不把 root、Xposed、系统签名、Apple 账户或另一个 Apple 设备算作安卓公开能力。

## 先读结论

1. **可以围绕标准蓝牙做可靠产品。** 经典蓝牙发现、系统配对、A2DP 音乐播放、HFP 通话/麦克风，以及用 MediaSession 接收耳机媒体键，都有安卓官方 API 和 Apple 对非 Apple 设备的基本蓝牙耳机支持作依据。这些结论仍须在真实安卓机与真实 AirPods 上复验；本次没有这样的硬件，不能标为“真机实证”。
2. **电量与精细状态不是安卓标准 HFP/A2DP 数据。** 厂商广播可被 BLE 扫描 API 看见，但其 Apple 厂商数据格式、左右耳翻转规则、加密与周期由逆向源码说明。较老的 OpenPods 靠广播显示粗粒度电量；较新的 LibrePods 还需经私有 AACP 取得 IRK/AES 密钥，验证随机地址并解密。没有这些密钥时，广播路径只能列为有条件、需逐型号实测的实验。
3. **降噪、通透、自适应模式、入耳检测、对话感知等只有逆向证据。** 已有可审阅实现通过经典 L2CAP 上的 Apple Accessory Protocol（文档常称 AAP/AACP，PSM 0x1001）收发控制命令和通知。它不是安卓公开的 GATT 配置文件。LibrePods 在多数系统上还要反射调用非公开 BluetoothSocket 构造器，并使用 root/Xposed 绕过蓝牙栈限制；只有特定厂商/系统版本被其源码列为非 root 可用。
4. **查找到与固件更新不应进入首版承诺。** Apple Find My 依赖 Apple 账户与 Apple 配对设备；LibrePods 把若干查找功能列为“计划、仍需逆向、可能需 root”。固件版本在部分型号可随私有设备信息包读取，但本次没有发现可交付的安卓第三方安全升级路径。
5. **首版 APK 与折叠屏原型的诚实边界是：** 系统引导配对、连接/音频路由状态、播放/暂停与通话入口、标准媒体控制；另设明确的实验区做广播层电量/入耳粗读。降噪开关等私有能力仅在隔离的实验室功能中验证，不能成为无 root 主流程的依赖。

这里的“能、不能”首先描述**是否存在可发布的安卓公开路径**，不是声称硬件绝对做不到。root 实验已经证明部分私有能力在物理上存在；它不改变普通 APK 的产品结论。

## 证据等级与本次环境

| 标记 | 含义 | 能证明什么 | 不能证明什么 |
| --- | --- | --- | --- |
| A1 官方 API/规范 | Android API 文档、AOSP 源码；Bluetooth SIG 配置文件的用途可结合 Android 实现理解 | 类型、权限、状态和标准配置边界 | AirPods 是否暴露某个私有字段，或某厂商 ROM 一定照标准执行 |
| A2 官方产品声明 | Apple 用户指南、型号比较、技术规格 | Apple 生态中型号具备的功能、系统前提与官方配对方式 | 第三方安卓应用能读写对应功能 |
| B 可审阅实现源码 | 固定提交的 LibrePods、OpenPods、Apple Wireshark 解析器 | 作者实际调用了什么、怎样解析、依赖何种临时绕过 | 所有型号/固件都成功；作者 README 的勾选不是本次实验 |
| C 公开日志或 issue | 带手机、系统、型号或日志的用户报告 | 某环境出现过成功线索或客观失败方式 | 整个型号族稳定；报告者没有提供的固件不得补写 |
| D 本次可复现实验 | 本机 SDK、模拟器和命令结果 | SDK 暴露了何种签名；软件栈能满足到哪一步 | Android 模拟器或 Mac 的蓝牙日志等于安卓真机与 AirPods 的互操作证据 |
| E 真机实证 | 本次在已登记的真机组合上保留原始日志、Apple 对照与重复结果 | 该组合可重复读取/控制或失败 | 未测型号、固件、ROM 自动相同 |

**本次最高只有 D；没有任何 E。** 本机清点见[环境记录](evidence/environment-2026-12-30.md)：有 Android SDK Platforms 36、37.0、37.1，Build-tools 36.0.0、36.1.0、37.0.0，ADB 37.0.3、Emulator 和 ncm/ncm37 两个 AVD。开始时有一个 Android 16（API 36）的 sdk_gphone64_arm64 模拟器在线，蓝牙服务为 ON；随后它退出，`adb devices` 为空。它是虚拟安卓，不是带蓝牙射频的配对真机。本机有 Apple 芯片 macOS、tcpdump 4.99.1；未发现 tshark、Wireshark、btmon、BlueZ 工具或外部 BLE 嗅探器。macOS 蓝牙清单没有已连接的 Apple 耳机，不能把它当作安卓观察设备。

没有启动或写入 AirPods、没有改手机/模拟器设置、没有抓取或上传任何邻近设备流量。以下引用均于 2026-12-30 访问；移动网页的功能文案可能变化，因此源码引用固定到提交。

## 安卓能看到的是几条不同的链路

| 链路 | 官方公开能力 | AirPods 场景及边界 | 依据 |
| --- | --- | --- | --- |
| 经典蓝牙 BR/EDR | BluetoothAdapter.startDiscovery、getBondedDevices、BluetoothDevice.createBond；绑定状态经系统广播返回 | 用于传统耳机发现、系统配对、音频/通话。扫描并不自动配对，配对也不自动让任意应用控制音频配置文件 | [Android 蓝牙权限][D1]、[BluetoothAdapter][D2]、[BluetoothDevice][D3]；[Apple 非 Apple 配对步骤][A2] |
| A2DP/AVRCP | BluetoothA2dp 的公开连接状态与播放状态常量；AVRCP 控制器由系统音频栈持有 | 立体声音乐是 A2DP。耳机媒体键由系统接收并派发给当前 MediaSession；普通应用不持有原始 AVRCP 控制器 | [BluetoothA2dp][D5]、[MediaSession.Callback][D8] |
| HFP | BluetoothHeadset 文件定义 SCO 音频与连接状态；AudioManager 管理通信设备 | 通话与麦克风走 HFP/SCO；音频质量、绝对音量和 SCO 路由由系统/厂商策略决定。文件定义不等于每个实现都支持全部可选命令 | [BluetoothHeadset][D6]、[AudioManager][D7] |
| BLE 广播 | BluetoothLeScanner 返回 ScanResult、地址、RSSI 和 manufacturer-specific data | AirPods 可广播厂商数据；Apple company ID 为 0x004c（十进制 76）。这是读广播，不要求通用 GATT 已连接 | [Android BLE 指南][D9]；[OpenPods 扫描器][B10]、[LibrePods BLEManager][B8] |
| BLE/ATT GATT | connectGatt、discoverServices、readCharacteristic、writeCharacteristic、descriptor/CCCD | API 能对暴露的 GATT 表操作；属性、权限、加密与对端接受必须在每条 characteristic 上成立。错误可来自未连接、无读/写属性、权限、认证/加密、忙或超时 | [BluetoothGatt][D4]；AOSP 的 [读重试][D10]、[写检查][D11] |
| AirPods 私有 AACP | 没有公开安卓 API 契约 | 逆向实现通过经典 L2CAP PSM 0x1001/4097 连接，先握手、设功能位、请求通知，再收发 opcode。部分功能还使用 0x001F/31 的原始 ATT 通道 | [LibrePods AAP 定义][B7]、[连接代码][B3]、[AACPManager][B4]；[Apple 解析器][B12] |

### 双连接、配对缓存与后台限制

- **经典音频链路与 BLE 广播不是同一个连接判据。** A2DP/HFP 已断开，BLE 广播仍可能因开盖、耳机电量或配对状态被扫描到；反之耳机正在播放也不保证广播持续。界面必须分别显示“音频已连接”“附近广播”“私有控制已连接”。
- **安卓绑定只说明系统保存了绑定关系。** 应用可读 bonded devices 与各 profile 的连接状态，却不能从公开 API 取得可复用的 AirPods 链路密钥或私有关联密钥。LibrePods 的现代广播校验使用 AACP 下发的 IRK，解密使用 ENC_KEY；源码把两者放进 SharedPreferences，这只是研究实现的存储，不是应复制的安全设计。[B4][B8]
- **系统策略改变可达性。** Android 12 起，扫描/广播与连接使用 BLUETOOTH_SCAN、BLUETOOTH_ADVERTISE、BLUETOOTH_CONNECT 运行时权限，旧系统还有定位权限差异；“neverForLocation”等声明可能过滤信标。后台扫描、前台服务和省电策略因 ROM 而异。[Android 蓝牙权限][D1]
- **权限名称不等于可用。** 例如 BLUETOOTH_PRIVILEGED、MODIFY_PHONE_STATE、LOCAL_MAC_ADDRESS 等受保护权限在 LibrePods 清单中出现，普通安装不会获得。反射私有构造器还受隐藏 API 限制；源码 README 明说多数机型依赖 root/Xposed，且不能保证生效。[B2][B3]

## 逐代/型号：Apple 端有什么，不推断安卓端自动有什么

下表的“Apple 端”是截至访问日 Apple 官方指南/比较页的型号边界；它是 A2。Apple 对非 Apple 设备明确给出的基本承诺只有把 AirPods 当作蓝牙耳机“可以听和说”；Siri 在该页被明确排除。[A2][A3][A4][A5][A6]

| 型号代际 | Apple 端可确认的相关边界 | 对安卓实现的含义 |
| --- | --- | --- |
| AirPods 1（2017） | 基本听/说；敲击播放暂停/Siri；自动入耳检测类产品能力；无 ANC/通透模式 | 标准音频、通话、媒体键可评估；精细状态若做只能走逆向。LibrePods 模型表没有给它 ANC、Adaptive Audio 等 Capability |
| AirPods 2（2019，有线/无线盒） | 与 1 相同的基本通话/播放和双击，支持“Hey Siri”等 Apple 设备体验；官方 Spatial Audio 型号列表不含它 | 与第一代同属标准耳机路径；不要展示降噪/空间音频控制 |
| AirPods 3（2021） | 力传感器；Spatial Audio/头部追踪；无 ANC/通透模式；有耳内传感器 | 标准播放/通话与媒体键；空间音频是 Apple 端功能。逆向源码列头部姿势实验，但没有证明安卓 HRTF 闭环 |
| AirPods 4（2024，非 ANC 盒） | 力传感器、入耳传感器、Personalized Volume、Spatial Audio；没有 ANC/通透/Adaptive Audio，Apple 指南未列 Conversation Awareness | 可做通用音频；电量/入耳需实验；不要把 ANC 能力开放给此型号 |
| AirPods 4 with ANC（2024） | ANC、通透、Adaptive Audio、Conversation Awareness、Personalized Volume、Spatial Audio/头追踪；盒有扬声器供查找 | 功能最完整的私有控制试验对象，但仍受系统与固件门控；公开 GATT 不因此自动获得 ANC |
| AirPods 5（2026，USB-C 盒） | ANC、通透、Adaptive Audio、Conversation Awareness、Personalized Volume、Spatial Audio；力传感器，盒无音量滑动 | 新代际，逆向源码已有模型/Capability 表但公开 issue 更少；先作为未知/复验对象 |
| AirPods 5 with Wireless Charging Case（2026） | 上述能力加带音量滑动的力传感器、带扬声器的盒 | 与普通 AirPods 5 分开测；滑动音量不一定走标准绝对音量路径 |
| AirPods Pro 1（2019） | ANC、通透、Spatial Audio/头追踪；力传感器；不列 Adaptive Audio、Conversation Awareness、Personalized Volume | LibrePods 源码支持听音模式与入耳，但已有重连后无声报告；不能用一个“Pro”名称推定所有代际等价 |
| AirPods Pro 2（2022/USB-C 2023） | ANC、通透、Adaptive Audio、Conversation Awareness、Personalized Volume、Spatial Audio；听力健康功能依地区、固件与 Apple OS 条件 | 逆向实现覆盖较多，仍主要依赖私有 AACP；听力健康不是本次安卓 APK 建议范围 |
| AirPods Pro 3（2025） | Pro 2 相关模式与空间音频，更新通透体验；可测运动心率；当前为 Android 17 公开 issue 中最活跃的新型号之一 | 可选实验室对象；任务成功率、Android 版本、源码分支稳定性都要单独统计 |
| AirPods Max 第一代（Lightning / 后来 USB-C） | ANC、通透、Spatial Audio/头追踪、Digital Crown；不是入耳式；Adaptive Audio/Conversation Awareness 等在新指南中归 Max 2 | 只有单个耳机电池；OpenPods 广播解码已有 Max 显示错误 issue，LibrePods Android 模型表未列 Max，因此不能把耳塞路径复制给 Max |
| AirPods Max 2（2026） | ANC、通透、Adaptive Audio、Conversation Awareness、Personalized Volume、Spatial Audio；H2；USB-C 有线无损/低延迟是独立有线路径 | Apple 端能力最新，不代表安卓私有协议已覆盖；列为未知，先验证标准耳机部分 |

固件版本是另一个维度：Apple 比较页脚注把若干模式、听力健康和功能绑定到最新耳机固件及兼容 Apple OS 组合。公开 issue 的 Pro 1、Pro 3 等固件值见 [C1]–[C5]；源码能力表没有给出每个功能的最低固件矩阵，所以本报告不编造“某功能从某固件开始”。

## 能力矩阵

状态含一个方向：**能**表示存在可发布公开路径；**可能能但有条件**表示实现、权限、型号或固件依赖已出现；**不能**表示公开标准路径不支持或 Apple 明确只在自己的服务内提供；**未知**表示现有证据不足。所有“能”均未达到 E。

### 发现、配对、连接与标准音频

| 能力 | 结论 | 公开路径与证据 | 失败方式、型号与限制 |
| --- | --- | --- | --- |
| 经典蓝牙发现 AirPods | **能** | BluetoothAdapter.startDiscovery、ACTION_FOUND；Apple 指南要求让耳机进入配对状态并选择列表中的设备 [D1][D2][A2] | 权限、定位、已连接耳机不广播发现、厂商扫描策略。发现的经典地址与 BLE 随机地址不要混为一个标识 |
| 系统配对/绑定 | **能** | createBond() 启动系统配对，ACTION_BOND_STATE_CHANGED 返回结果；不绕过系统 UI [D2][D3][A2] | 用户取消、超时、已绑定、旧设备残留。第三方 App 应引导到系统设置，不模拟 Apple 一键配对 |
| 查询已绑定设备 | **能** | getBondedDevices()，需连接权限 [D2][D3] | 只反映本机绑定；换机/重置丢失。型号名称可能被本地 alias 覆盖 |
| 判断 A2DP/HFP 各自状态 | **能** | getProfileProxy + BluetoothA2dp/BluetoothHeadset.getConnectionState；监听 profile 状态广播 [D5][D6] | A2DP 已连不代表 HFP/SCO 已连；连接中/断开中是过渡态。需结合 AudioDeviceInfo/dumpsys 验证实际路由 |
| 应用强制连接或断开指定音频 profile | **可能能但有条件** | 普通公开基线由系统决定；LibrePods 只有在取得 BLUETOOTH_PRIVILEGED 时直接断开 profile，否则提示用户去设置 [B5] | 普通 APK 无保证；私有 API、OEM 扩展与新版系统方法须单独验证。AACP 保持 ACL 时“设置里断开”不一定释放耳机，见 [C1] |
| A2DP 音乐播放 | **能** | 标准经典蓝牙音频输出；Apple 明说 AirPods 可作为非 Apple 设备的蓝牙耳机听/说 [A2]；Android 音频路由 API [D5][D7] | 编解码器协商、音质、延迟和厂商蓝牙实现差异；第三方应用不能借标准 API 调 AirPods 编解码器或固件 |
| HFP 通话/麦克风录音 | **能** | 系统 BluetoothHeadset/SCO 与 AudioManager 通信设备；可用系统录音源选耳机麦克风 [D6][D7][A2] | 录音会进入通话音频路径，音质与 A2DP 不同；普通应用不应假定可独占麦克风、切换高级 AAC-ELD 上行或始终录音。本机未验证来电/录音 |
| 自动多设备切换、两台主机无缝音频 | **不能**（公开应用 API） | Apple Automatic Switching 面向其生态设备；LibrePods AACP 源码有 Audio Source/Smart Routing 实验 [A3][B4] | 已有公开 issue 显示 AACP 会保持 ACL，造成断开后又被耳机拉回，见 [C1]；不存在稳定可发布的通用多主机 API |

### 媒体按键与音频控制

| 能力 | 结论 | 路径与证据 | 客观边界 |
| --- | --- | --- | --- |
| AirPods 播放/暂停/切歌按键控制本机媒体 | **能**（标准媒体键） | 系统蓝牙栈接收控制键并交给活动 MediaSession.Callback；默认回调识别 HEADSETHOOK、PLAY_PAUSE、NEXT、PREVIOUS 等 [D8] | 需要本机有正确活动会话；后台启动、媒体焦点、厂商播放器可能改变派发。耳机按键不是自定义 GATT 通知 |
| 应用向当前媒体会话发送播放/暂停/切歌 | **能** | AudioManager.dispatchMediaKeyEvent 发送模拟 DOWN/UP 媒体键到当前消费者 [D7] | 它控制当前媒体会话，不保证给耳机发送同一条专有命令，也不是向任意后台播放器下命令的授权接口 |
| 应用读原始 AVRCP 命令/直接发厂商绝对音量命令 | **不能**（公开 API） | 普通应用使用 MediaSession/AudioManager；BluetoothAvrcpController 不是通用公开控制器入口 | 系统可按能力选择绝对音量或按键式音量。AirPods 5 无线盒的滑动音量要实测是媒体键、HID 还是其他路径 |
| 调整媒体/通话音量 | **能**（系统音频路径） | AudioManager 调整流/通信设备 [D7]；AVRCP 能力由系统协商 | 不能把“系统音量动了”当作“AirPods 专属音量设置成功”。通话与媒体流分开，OEM UI 可能再处理 |

### BLE 广播、GATT 与加密

| 能力 | 结论 | 路径与证据 | 失败方式与限制 |
| --- | --- | --- | --- |
| 扫描并保存 Apple 厂商广播原始字节、RSSI、时间 | **能** | BluetoothLeScanner 回调的 ScanResult/manufacturerData，company ID 76/0x004c [D9][B10] | 扫描权限、屏幕/省电状态、重复地址、设备靠近程度都会影响采样；只保存字节不解释成功能 |
| 从广播估算左右耳/盒电量与入耳位 | **可能能但有条件** | OpenPods 以 27 字节、每 10 秒最强信号、RSSI ≥ -60 dB 解码；电平是 10% 粒度并把 15 解释为不可用 [B10][B11]。LibrePods 另读 model、充电、盒盖、入耳位 [B8] | 广播可能不出现或过期；左右顺序有翻转位；旧实现警告未知情况、盒电量可能沿用旧值；Max 被解成左右/盒已见 [C6]。新 AirPods 5/Max 2 无充分公开数据 |
| 不用私有关联密钥，可靠认出“这是已配对的我的耳机” | **可能能但有条件** | BLE 随机私有地址会轮换；LibrePods 在解析前用 AACP 取得 IRK 验证 RPA，无 IRK 直接丢弃 [B4][B8] | 旧 OpenPods 用最强 RSSI/短时间缓存属启发式；多副相近 AirPods 或换机时可错配。普通 Android 绑定不向第三方提供可用 IRK |
| 只靠公开 GATT 找 AirPods 标准 Battery Service 或 ANC Service | **不能**（现有证据） | 两者不是公开 Android/Bluetooth SIG 耳机接口；已审阅 LibrePods 不通过标准 GATT 控制 ANC。它走私有 AACP，附加原始 ATT 还依赖 Xposed VendorID [B3][B4][B6] | “能连接并枚举出某 UUID”不能推出该特性可读、可写或控制生效。本报告未找到可核对的多型号标准 GATT 注册表 |
| 用通用 connectGatt/read/write 操作任意发现的 AirPods 厂商 characteristic | **未知** | 公共 API 确实先检查读/写属性、服务绑定、busy，并可收到认证/加密错误 [D4][D10][D11]；没有可靠公开型号矩阵证明哪条可用于何功能 | 可能超时、GATT 错误 0x05/0x0f、无读写属性、连接被音频占用、写完无状态变化。不要把 handle 0x18/0x1b/0x2a 当 UUID 或跨固件稳定接口 |
| 广播解密、RPA 关联与密钥获取 | **不能**（公开 API） | 蓝牙 IRK 可用于标准隐私解析，但 AirPods 还在厂商数据末段使用私有的 ENC_KEY/AES 方案；LibrePods 从 AACP 0x30/0x31 请求并保存密钥 [B4][B8] | 系统保存的蓝牙绑定密钥不等于应用可读的厂商密钥。密钥、serial、MAC 属敏感资产，不进入公开日志或仓库 |

### 电量、入耳检测与主动控制

| 能力 | 结论 | 私有路径与证据 | 适用与失败方式 |
| --- | --- | --- | --- |
| 左右耳、盒的百分比与充电状态 | **可能能但有条件** | AACP 通知 opcode 0x04 的 packet 带组件类型、百分比、充电/放电/断开；LibrePods 解析 left/right/case [B4][B5][B7] | 依赖成功建立 AACP 并收到通知；不是标准 API。Max 只有单个耳机，盒/耳机命名不能照搬。以 Apple 显示作真值；充电满值、离盒、休眠、固件变化均须测 |
| 主/副耳当前佩戴状态 | **可能能但有条件** | 广播状态位或 AACP opcode 0x06（主、副状态） [B7][B8] | 状态是快照；开盖广播与佩戴广播的覆盖不同。盒内/耳内/离盒三态要区分 |
| 读取/设置自动入耳检测开关 | **可能能但有条件** | AACP control opcode 0x09、identifier 0x0A，源码/文档把 1/2 用于开关 [B4][B7] | 写入返回只是 socket flush 不等于耳机接受。已有 Pro 1 自动检测后重连无声，以及 AirPods 4 ANC/YouTube Music 爆音后静音报告 [C2][C3] |
| 切换 ANC / 通透 / Off / Adaptive Audio | **可能能但有条件** | control 0x09、identifier 0x0D；Pro 2 USB-C 固件 7A305 文档列出数值 1/2/3/4 [B7]，源码监听并映射同名模式 [B4] | 只对 Apple 已支持的型号有意义；Off 在 Pro 2/3 要先启用，较新固件行为变化 [A4][B2]。长按耳机/Apple 设备可作对照和恢复；socket 写入成功不是控制成功 |
| 改通透定制、自适应强度、响度保护等 | **可能能但有条件** | LibrePods 在模型能力表标相关项，并用原始 ATT handle/CCCD；部分功能被 README 标“需 VendorID spoof/root” [B1][B6][B9] | 最依赖固件与身份伪装；不是标准 GATT；写入可能成功但无效果/断链。只允许在可恢复的实验室设备上试验 |
| 设置左右耳分别长按动作 | **可能能但有条件** | control identifier 0x16 等、Stem Config 0x39，源码按型号开放 [B4][B9] | AirPods 1/2 是双击而非全套力传感器设置；不同代际、固件与单/双耳不通用。Siri 动作不能推出安卓助手可用 |

### 空间音频、头部姿势与智能模式

| 能力 | 结论 | 证据与 Android 限制 | 验收难点 |
| --- | --- | --- | --- |
| 启用 Apple Spatial Audio / 个性化空间音频 HRTF | **未知**（私有可交付性）；公开应用 **不能** | Apple 称内容/应用兼容、个性化需 TrueDepth iPhone 创建并主要在 Apple 设备同步 [A3][A6]。LibrePods README 明说没有把头部追踪交给 Android 做 HRTF，探索不完整且可能需 root [B1] | 需要证明音频成像和追踪闭环，不是收到几个 IMU 数值。Android OEM 的空间音频是另一产品，不等价 |
| 从 AirPods 获得可用于自研声场的头动数据 | **可能能但有条件**（仅源码实验） | AACP 有 HEADTRACKING opcode 0x17，源码发送开始/停止并解析 pitch/yaw、加速度 [B4]；HeadTracking.processPacket 未做完整姿态融合或 HRTF | 代码实验、AI 生成部分和未知固件行为使其仅属 B；采样率、漂移、坐标系、佩戴稳定性、与音频时间戳同步均未知 |
| 点头/摇头手势（Head Gestures） | **可能能但有条件** | LibrePods README 标 Android 已实现，模型表给 3/4/5/Pro 2/3 等 Capability；它把头部运动分类为接听/拒绝电话 [B1][B9][B5] | 不是无线耳机标准功能；容易受走路、转头影响，需不同头型/动作验证。是否等同于空间音频头追踪数据尚未证明 |
| Conversation Awareness | **可能能但有条件** | AirPods 4 ANC、AirPods 5、Pro 2/3、Max 2 等 Apple 型号支持；AACP notification 0x4B，control identifier 0x28，源码请求功能位并解析状态 [A4][B1][B4] | 需播放中说话与背景噪声场景；旧固件、非 ANC 型号与 Max 未覆盖。用户报告不是全部固件均可用 |
| Personalized/Adaptive Volume | **可能能但有条件** | Apple 称为 Personalized Volume；AACP control identifier 0x26、通知状态，LibrePods 给部分非 Pro 型号 ADAPTIVE_VOLUME [A5][B4][B9] | “自适应音量”易与 Adaptive Audio、Adaptive EQ 混淆。应在安静/嘈杂环境及多段音量偏好下和 Apple 对照，单次音量变化不足以证明 |

### 提示音、语音、查找、固件与名称

| 能力 | 结论 | 路径与证据 | 边界 |
| --- | --- | --- | --- |
| 普通提示音或 TTS 通过耳机播放 | **能**（通用媒体/通知音频） | 应用播放短音频/TTS，由系统路由到 A2DP；媒体键和音频重点由 Android 管 [D5][D7] | 这是“手机发出普通声音”，不是 AirPods 原生通知播报、空间定位提示音或系统级语音广播 |
| 原生模式切换提示音、盒内提示音配置 | **未知**；配置为私有 | Apple 指南称长按后会有提示音 [A4]。AACP 文档表列 Chime Volume、In Case Tone 等字段，但无端到端多型号验证 [B4] | 能听到默认 chime 不代表应用可开关/换语音。不要把它宣传为自定义提示音 API |
| Siri / AirPods 原生消息语音播报 | **不能**（官方非 Apple 路径） | Apple 非 Apple 配对页明确“不能用 Siri，但可听和说” [A2] | Apple 语音播报属 Apple 设备生态；向安卓媒体流播放 TTS 是替代体验 |
| 在安卓触发 Google 助手或其他语音助手 | **未知**；通用媒体键可用但安卓助手接受性有条件 | LibrePods 可把长按映射为助手指令/派发 VOICE_COMMAND；公开 Android 17/Pro 3 报告选择 Google 无反应，报告者用 Tasker 改派 HEADSETHOOK 长按才成功 [C4] | 该解决法是用户报告，未由本项目复验；Google app 版本、默认助手、锁屏/前台与 ROM 影响大 |
| Apple Find My、离身提醒、精确/离线查找 | **不能**（Apple 服务） | 官方说明 Find My 要先用 Apple 配对设备开启，离线和提醒依 Apple 账户/Find My 网络 [A7] | 用 BLE RSSI 做“附近很响”的扫描器不具定位、离线众包或遗失模式，不能沿用 Find My 承诺 |
| 用安卓直接让耳机或充电盒播放查找声 | **未知** | Apple 官方列出哪些扬声器盒可播放查找声 [A7]；LibrePods README 把播放盒声、离身通知、盒提示音开关列为计划，仍需逆向且可能需 root [B1] | 未找到可审阅安卓端成功实现和独立复验；还可能受 Apple 账户/加密约束 |
| 读取型号、固件、序列号等设备信息 | **可能能但有条件**（固件字符串） | Apple 设备在设置显示这些信息 [A8]；AACP opcode 0x1D 的信息包由耳机连接时主动发来，不能主动请求，含名称、型号、固件/版本、左右序列号等，LibrePods 解析显示 [B4][B5][B7] | 字段含义/版本位置部分仍标问号；不是所有字段都有稳定语义。普通安卓 API 只能可靠取得蓝牙名称/类别/alias，不能保证固件版本 |
| 升级 AirPods 固件 | **不能**（公开安卓 API）；**未知**（私有） | 逆向解析器把 UARP/证书列为协议内容，AACPManager 常量有自定义 EQ而非更新流程；未找到安卓端端到端更新实现 [B12][B4] | 很可能有认证/签名，但本次没有足够证据把它列作“已验证加密限制”。产品不得下载或发送固件包；先用 Apple 设备更新作对照 |
| 修改本机显示别名 | **可能能但有条件** | BluetoothDevice.setAlias() 可设置本地 alias；AOSP 要求 BLUETOOTH_CONNECT，并有 BLUETOOTH_PRIVILEGED 或 Companion Device Manager 关联的条件 [D3][D12] | 仅改此手机系统保存的别名，不写耳机。普通应用如无相应关联资格，调用仍会失败 |
| 把新名称写入 AirPods 本体 | **可能能但有条件**（私有） | LibrePods 发送 AACP rename，同时设置本地 alias；README 要求重新配对才能让安卓 cached name 更新 [B2][B5] | 其协议文档列重命名为 0x1E，而实现常量是 0x1A，内部不一致，需抓包定案。公开 issue 记录逐字发送导致页面跳回 [C5]，未复验 |
| 读取/改写其他设置、EQ、充电优化等 | **可能能但有条件** | 控制表、ATT 和模型 Capability 中还有很多名字与 opcode，如 EQ、单耳 ANC、通话控制、充电等 [B1][B4][B6][B9] | “代码有字段/页面”只达到 B；缺最低固件、逐型号实测和失败恢复。尤其不要写充电/听力健康设置到用户设备 |

### 限制究竟来自哪里

| 限制 | 本报告能下的结论 |
| --- | --- |
| Apple 私有协议 | **已确认。** AACP opcode、握手、通知注册与原始 ATT handle 都不是公开安卓契约，且不同型号/固件已有字段变化 [B4][B7]。 |
| 安卓蓝牙栈/厂商策略 | **已确认。** 大多数机型上，LibrePods 用反射私有构造器；README 说其他设备需 root/Xposed，仅 Pixel 16 QPR3、ColorOS/OxygenOS 16、realme UI 7 等特定组合无需 root，Android 17 原生支持被描述为修复方向。是否每台设备成立必须实测 [B2][B3]。 |
| 加密与密钥 | **部分已确认。** 现代追踪广播需要 IRK 校验地址及 ENC_KEY 解厂商数据；私有关联密钥来自 AACP。未证明 AACP 全部命令都需 MFi 密码学认证，反而存在被逆向及特定原生栈直连的证据 [B4][B8]。 |
| Apple 账户、Apple OS 与机器学习数据 | **已确认的生态条件。** Find My、iPhone TrueDepth 创建个性化空间音频、Apple 设备间自动切换、Apple 端语音体验不能由普通安卓 API 代理 [A3][A6][A7]。 |
| MFi 认证或固件签名 | **未充分取证。** 没有找到面向本任务的 Apple 官方 API 文档说明第三方安卓可获何种证书，也未完成固件包签名验证。把它写成所有控制失败的原因会是过度推断；应先测试协议/蓝牙栈/身份门控，再研究签名边界。 |

## 给后续 APK 与折叠屏原型的工程决定

- **产品必需层：** 系统配对引导、权限检查、A2DP/HFP 实际路由、媒体键接收与本机播放控制、清晰的不可用/未知状态。折叠屏只改变呈现空间：展开时并排显示“手机”“耳机状态”“实验观察”，折叠时保留音频与连接状态，不把私有开关放在主屏。
- **可选观察层：** BLE 原广播查看与有来源标注的型号/电量/入耳粗读。字段缺失显示“本次广播未提供”，不沿用旧值冒充当前值。非目标 Apple 厂商广播先最小化内存展示，再考虑过滤。
- **实验室层：** AACP 电池、模式、入耳、信息等按“目标机型 + 固件 + Android build + 是否 root”开关；默认关闭、每次会话明确警告，原始密钥和地址不入日志。首版不依赖该层。
- **暂不建设：** Find My 替代品、HRTF/空间音频渲染、固件升级、听力健康、多设备接管、自动切音频所有者为产品承诺。

下一次硬件工作的优先级、逐步触发方法、字段、失败信号与证据归档见[验证手册](validation-playbook.md)。

## 原始来源

下列网页、仓库与 issue 均于 **2026-12-30** 访问。源码链接固定在本次审阅提交；Apple 页面是动态文档，正文以访问日为准。

### Google / Android（官方）

- [D1 Android Developers：蓝牙权限](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)
- [D2 BluetoothAdapter API](https://developer.android.com/reference/android/bluetooth/BluetoothAdapter)
- [D3 BluetoothDevice API](https://developer.android.com/reference/android/bluetooth/BluetoothDevice)
- [D4 BluetoothGatt API](https://developer.android.com/reference/android/bluetooth/BluetoothGatt)
- [D5 BluetoothA2dp API](https://developer.android.com/reference/android/bluetooth/BluetoothA2dp)
- [D6 BluetoothHeadset API](https://developer.android.com/reference/android/bluetooth/BluetoothHeadset)
- [D7 AudioManager.dispatchMediaKeyEvent](https://developer.android.com/reference/android/media/AudioManager#dispatchMediaKeyEvent(android.view.KeyEvent)) 与 [AudioManager.setCommunicationDevice](https://developer.android.com/reference/android/media/AudioManager#setCommunicationDevice(android.media.AudioDeviceInfo))
- [D8 MediaSession.Callback.onMediaButtonEvent](https://developer.android.com/reference/android/media/session/MediaSession.Callback#onMediaButtonEvent(android.content.Intent)) 与 [AOSP Android 16 MediaSession 默认键映射](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-16.0.0_r1/media/java/android/media/session/MediaSession.java#927)
- [D9 Android BLE 设备发现指南](https://developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices)
- [D10 AOSP BluetoothGatt 认证/加密错误及读重试](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/745ee92b87ed62b5a8a1bac47d5df8cad623bf59/framework/java/android/bluetooth/BluetoothGatt.java#500)
- [D11 AOSP BluetoothGatt 属性/写入检查](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/745ee92b87ed62b5a8a1bac47d5df8cad623bf59/framework/java/android/bluetooth/BluetoothGatt.java#1620)
- [D12 AOSP BluetoothDevice.setAlias/getAlias/createBond](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/745ee92b87ed62b5a8a1bac47d5df8cad623bf59/framework/java/android/bluetooth/BluetoothDevice.java#1804)

### Apple（官方产品与支持声明）

- [A1 AirPods User Guide 首页](https://support.apple.com/guide/airpods/welcome/web)
- [A2 Pair AirPods with a non-Apple device](https://support.apple.com/guide/airpods/pair-airpods-with-a-non-apple-device-dev499c9718b/web)
- [A3 Compare AirPods models](https://www.apple.com/airpods/compare/)
- [A4 Switch between listening modes on AirPods](https://support.apple.com/guide/airpods/switch-between-listening-modes-dev9812f5cc3/web)
- [A5 Adjust listening mode settings on AirPods](https://support.apple.com/guide/airpods/adjust-listening-mode-settings-dev6d977ff21/web)
- [A6 Control Spatial Audio and head tracking on AirPods](https://support.apple.com/guide/airpods/control-spatial-audio-and-head-tracking-dev00eb7e0a3/web)
- [A7 Find your AirPods](https://support.apple.com/guide/airpods/find-your-airpods-dev8e8b93d71/web)
- [A8 Get information about your AirPods](https://support.apple.com/guide/airpods/get-information-about-your-airpods-dev8e2bab236/web)
- [A9 Rename your AirPods](https://support.apple.com/guide/airpods/rename-your-airpods-deva392f031a/web)、[A10 Which AirPods do I have?](https://support.apple.com/guide/airpods/which-airpods-do-i-have-dev1ffaae000/web)、[A11 AirPods Pro 3 技术规格](https://www.apple.com/airpods-pro/specs/)、[A12 AirPods Max 2 技术规格](https://www.apple.com/airpods-max/specs/)

### 可审阅源码（固定提交）

- [B1 LibrePods 功能表、Find My/Spatial Audio 研究状态与 Android 根限制摘要，提交 89356c0](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/README.md#L30-L80)
- [B2 LibrePods Android 安装与 root/VendorID 要求，提交 89356c0](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/README.md#L1-L67)
- [B3 BluetoothConnectionManager：反射私有 BluetoothSocket 构造器，提交 89356c0](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/BluetoothConnectionManager.kt#L27-L75)
- [B4 AACPManager：opcode/控制标识](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/AACPManager.kt#L37-L176)、[通知分发](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/AACPManager.kt#L390-L485)、[握手/功能位/开始停止头追踪/重命名](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/AACPManager.kt#L618-L799)、[控制发送](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/AACPManager.kt#L1124-L1175)，提交 89356c0
- [B5 AirPodsService：PSM 4097 与原始 ATT](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/services/AirPodsService.kt#L2633-L2673)、[握手/密钥请求](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/services/AirPodsService.kt#L2738-L2761)、[特权断开](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/services/AirPodsService.kt#L2956-L2964)、[重命名](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/services/AirPodsService.kt#L3090-L3097)，提交 89356c0
- [B6 ATTManager：原始 ATT handle/CCCD，提交 89356c0](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/ATTManager.kt#L29-L39)
- [B7 LibrePods AAP Definitions：L2CAP PSM、握手、PacketLogger 样本与字段，提交 89356c0](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/docs/AAP%20Definitions.md#L1-L113)、[opcode 表](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/docs/opcodes.md#L1-L32)、[控制字段](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/docs/control_commands.md#L1-L165)、[设备信息](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/docs/device-info.md#L1-L25)
- [B8 LibrePods BLEManager：RPA/ENC_KEY、广播解密/解析](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/BLEManager.kt#L246-L389)、[无密钥广播解析](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/bluetooth/BLEManager.kt#L419-L490)，提交 89356c0
- [B9 LibrePods 型号与 Capability 表，提交 89356c0](https://github.com/librepods-org/librepods/blob/89356c08cea3db0b6b54792d9329d09a87cc85fa/android/app/src/main/java/me/kavishdevar/librepods/data/AirPods.kt#L35-L230)
- [B10 OpenPods PodsStatusScanCallback，提交 9cd8008](https://github.com/adolfintel/OpenPods/blob/9cd800875f594fa6eb7325dd33d9216c476a5782/app/src/main/java/com/dosse/airpods/pods/PodsStatusScanCallback.java#L20-L127)
- [B11 OpenPods PodsStatus 解码规则，提交 9cd8008](https://github.com/adolfintel/OpenPods/blob/9cd800875f594fa6eb7325dd33d9216c476a5782/app/src/main/java/com/dosse/airpods/pods/PodsStatus.java#L19-L109)
- [B12 pabloaul/apple-wireshark：AACP 解析器与 PSM 注册，提交 2e98222](https://github.com/pabloaul/apple-wireshark/tree/2e9822247195fad2f79c729010308c33a29546ea/plugins/aacp)

### 公开日志与 issue

- [C1 LibrePods #921：Android 设置断开只关 A2DP/HFP，AACP 保活 ACL 的日志与复现，2026-11-14](https://github.com/librepods-org/librepods/issues/921)。公开报告，未由本项目独立复现。
- [C2 LibrePods #902：Pro 1 开启入耳检测后重连恢复播放却无声；列出三星机型、Android 17、固件 6619472，2026-11-06](https://github.com/librepods-org/librepods/issues/902)
- [C3 LibrePods #1071：AirPods 4 ANC 在三星 Android 上自动入耳检测与 YouTube Music 恢复播放异常，2026-12-30](https://github.com/librepods-org/librepods/issues/1071)
- [C4 LibrePods #1023：Pro 3、Android 17 的长按数字助手失败及 Tasker 工作法，2026-12-25](https://github.com/librepods-org/librepods/issues/1023)。其中 Google app 原因是报告者推断，没有日志。
- [C5 LibrePods #989：重命名逐键发送 packet 致页面跳回，2026-12-16](https://github.com/librepods-org/librepods/issues/989)
- [C6 OpenPods #181：AirPods Max USB-C 被显示为 100%/5%/5%，2024-12-22](https://github.com/adolfintel/OpenPods/issues/181)
