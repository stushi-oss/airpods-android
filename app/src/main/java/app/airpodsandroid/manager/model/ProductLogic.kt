package app.airpodsandroid.manager.model

import androidx.compose.runtime.Immutable

object PermissionPolicy {
    const val BLUETOOTH_CONNECT = "android.permission.BLUETOOTH_CONNECT"
    const val BLUETOOTH = "android.permission.BLUETOOTH"

    fun requiredPermission(sdkInt: Int): String =
        if (sdkInt >= 31) BLUETOOTH_CONNECT else BLUETOOTH

    fun status(granted: Boolean, requestedBefore: Boolean, shouldShowRationale: Boolean): PermissionStatus = when {
        granted -> PermissionStatus.GRANTED
        !requestedBefore -> PermissionStatus.NEEDS_REQUEST
        shouldShowRationale -> PermissionStatus.DENIED_CAN_ASK
        else -> PermissionStatus.DENIED_DONT_ASK
    }
}

object BluetoothStateCopy {
    const val ADAPTER_OFF = 10
    const val ADAPTER_TURNING_ON = 11
    const val ADAPTER_ON = 12
    const val ADAPTER_TURNING_OFF = 13

    const val BOND_NONE = 10
    const val BOND_BONDING = 11
    const val BOND_BONDED = 12

    const val PROFILE_DISCONNECTED = 0
    const val PROFILE_CONNECTING = 1
    const val PROFILE_CONNECTED = 2
    const val PROFILE_DISCONNECTING = 3

    const val HFP_AUDIO_DISCONNECTED = 10
    const val HFP_AUDIO_CONNECTING = 11
    const val HFP_AUDIO_CONNECTED = 12

    fun powerState(code: Int): AdapterPowerState = when (code) {
        ADAPTER_OFF -> AdapterPowerState.OFF
        ADAPTER_TURNING_ON -> AdapterPowerState.TURNING_ON
        ADAPTER_ON -> AdapterPowerState.ON
        ADAPTER_TURNING_OFF -> AdapterPowerState.TURNING_OFF
        else -> AdapterPowerState.UNKNOWN
    }

    fun bondStatus(code: Int): BondStatus = when (code) {
        BOND_NONE -> BondStatus.NONE
        BOND_BONDING -> BondStatus.BONDING
        BOND_BONDED -> BondStatus.BONDED
        else -> BondStatus.UNKNOWN
    }

    fun profileStatus(code: Int, proxyReady: Boolean): ProfileStatus {
        if (!proxyReady) return ProfileStatus.PENDING
        return when (code) {
            PROFILE_DISCONNECTED -> ProfileStatus.DISCONNECTED
            PROFILE_CONNECTING -> ProfileStatus.CONNECTING
            PROFILE_CONNECTED -> ProfileStatus.CONNECTED
            PROFILE_DISCONNECTING -> ProfileStatus.DISCONNECTING
            else -> ProfileStatus.UNKNOWN
        }
    }

    fun hfpAudioStatus(code: Int, proxyReady: Boolean): HfpAudioStatus {
        if (!proxyReady) return HfpAudioStatus.PENDING
        return when (code) {
            HFP_AUDIO_DISCONNECTED -> HfpAudioStatus.DISCONNECTED
            HFP_AUDIO_CONNECTING -> HfpAudioStatus.CONNECTING
            HFP_AUDIO_CONNECTED -> HfpAudioStatus.CONNECTED
            else -> HfpAudioStatus.UNKNOWN
        }
    }

    fun adapterLabel(state: AdapterUiState): String = when (state.availability) {
        AdapterAvailability.LOADING -> "正在读取"
        AdapterAvailability.ABSENT -> "无蓝牙适配器"
        AdapterAvailability.PRESENT -> when (state.power) {
            AdapterPowerState.ON -> "已开启"
            AdapterPowerState.OFF -> "已关闭"
            AdapterPowerState.TURNING_ON -> "正在打开"
            AdapterPowerState.TURNING_OFF -> "正在关闭"
            AdapterPowerState.UNKNOWN -> "状态未知"
        }
    }

    fun bondLabel(status: BondStatus): String = when (status) {
        BondStatus.NONE -> "未绑定"
        BondStatus.BONDING -> "绑定中"
        BondStatus.BONDED -> "已绑定"
        BondStatus.UNKNOWN -> "未知"
    }

    fun profileLabel(status: ProfileStatus): String = when (status) {
        ProfileStatus.PENDING -> "正在读取…"
        ProfileStatus.UNAVAILABLE -> "暂不可读"
        ProfileStatus.DISCONNECTED -> "未连接"
        ProfileStatus.CONNECTING -> "连接中"
        ProfileStatus.CONNECTED -> "已连接"
        ProfileStatus.DISCONNECTING -> "断开中"
        ProfileStatus.UNKNOWN -> "状态未知"
    }

    fun hfpAudioLabel(status: HfpAudioStatus): String = when (status) {
        HfpAudioStatus.PENDING -> "正在读取…"
        HfpAudioStatus.UNAVAILABLE -> "暂不可读"
        HfpAudioStatus.DISCONNECTED -> "未连接"
        HfpAudioStatus.CONNECTING -> "连接中"
        HfpAudioStatus.CONNECTED -> "已连接"
        HfpAudioStatus.UNKNOWN -> "状态未知"
    }
}

@Immutable
data class BluetoothDeviceCandidate(
    val name: String?,
    val majorDeviceClass: Int?,
    val a2dp: ProfileStatus,
    val hfp: ProfileStatus,
)

fun isAudioDeviceCandidate(candidate: BluetoothDeviceCandidate): Boolean {
    val audioClass = candidate.majorDeviceClass == 0x0400 // BluetoothClass.Device.Major.AUDIO_VIDEO
    val activeProfile = listOf(candidate.a2dp, candidate.hfp).any {
        it == ProfileStatus.CONNECTED || it == ProfileStatus.CONNECTING
    }
    val airPodsName = candidate.name?.contains("airpods", ignoreCase = true) == true
    return audioClass || activeProfile || airPodsName
}

fun isAirPodsName(name: String?): Boolean =
    name?.contains("airpods", ignoreCase = true) == true

fun isConnectedProfile(device: BondedAudioDeviceUi): Boolean =
    device.a2dp == ProfileStatus.CONNECTED || device.hfp == ProfileStatus.CONNECTED

fun preferredDeviceId(devices: List<BondedAudioDeviceUi>): String? =
    devices.firstOrNull { isConnectedProfile(it) && isAirPodsName(it.name) }?.id
        ?: devices.firstOrNull(::isConnectedProfile)?.id
        ?: devices.firstOrNull { isAirPodsName(it.name) }?.id
        ?: devices.firstOrNull()?.id

fun selectedDeviceId(
    previousId: String?,
    selectionPinned: Boolean,
    devices: List<BondedAudioDeviceUi>,
): Pair<String?, Boolean> {
    if (selectionPinned && devices.any { it.id == previousId }) {
        return previousId to true
    }
    return preferredDeviceId(devices) to false
}

object AudioCopy {
    const val TYPE_IN_BUILTIN_EARPIECE = 1
    const val TYPE_IN_BUILTIN_SPEAKER = 2
    const val TYPE_IN_WIRED_HEADSET = 3
    const val TYPE_IN_WIRED_HEADPHONES = 4
    const val TYPE_IN_LINE_ANALOG = 5
    const val TYPE_IN_LINE_DIGITAL = 6
    const val TYPE_IN_BLUETOOTH_SCO = 7
    const val TYPE_IN_BLUETOOTH_A2DP = 8
    const val TYPE_IN_HDMI = 9
    const val TYPE_IN_HDMI_ARC = 10
    const val TYPE_IN_USB_DEVICE = 11
    const val TYPE_IN_USB_ACCESSORY = 12
    const val TYPE_IN_DOCK = 13
    const val TYPE_IN_FM = 14
    const val TYPE_IN_FM_TUNER = 16
    const val TYPE_IN_TV_TUNER = 17
    const val TYPE_IN_TELEPHONY = 18
    const val TYPE_IN_AUX_LINE = 19
    const val TYPE_IN_IP = 20
    const val TYPE_IN_BUS = 21
    const val TYPE_IN_USB_HEADSET = 22
    const val TYPE_IN_HEARING_AID = 23
    const val TYPE_IN_BUILTIN_SPEAKER_SAFE = 24
    const val TYPE_IN_REMOTE_SUBMIX = 25
    const val TYPE_IN_BLE_HEADSET = 26
    const val TYPE_IN_BLE_SPEAKER = 27
    const val TYPE_IN_HDMI_EARC = 29
    const val TYPE_IN_BLE_BROADCAST = 30
    const val TYPE_IN_DOCK_ANALOG = 31
    const val TYPE_IN_MULTICHANNEL_GROUP = 32
    const val TYPE_IN_BLE_HEARING_AID = 33

    fun deviceTypeLabel(type: Int): String = when (type) {
        TYPE_IN_BUILTIN_EARPIECE -> "内置听筒"
        TYPE_IN_BUILTIN_SPEAKER, TYPE_IN_BUILTIN_SPEAKER_SAFE -> "内置扬声器"
        TYPE_IN_WIRED_HEADSET -> "有线耳麦"
        TYPE_IN_WIRED_HEADPHONES -> "有线耳机"
        TYPE_IN_LINE_ANALOG, TYPE_IN_LINE_DIGITAL -> "线路输出"
        TYPE_IN_BLUETOOTH_SCO -> "蓝牙通话音频（SCO）"
        TYPE_IN_BLUETOOTH_A2DP -> "蓝牙媒体音频（A2DP）"
        TYPE_IN_HDMI, TYPE_IN_HDMI_ARC, TYPE_IN_HDMI_EARC -> "HDMI 输出"
        TYPE_IN_USB_DEVICE, TYPE_IN_USB_ACCESSORY, TYPE_IN_USB_HEADSET -> "USB 音频设备"
        TYPE_IN_DOCK, TYPE_IN_DOCK_ANALOG -> "底座音频"
        TYPE_IN_FM, TYPE_IN_FM_TUNER -> "FM 音频"
        TYPE_IN_TV_TUNER -> "电视音频"
        TYPE_IN_TELEPHONY -> "电话音频"
        TYPE_IN_AUX_LINE -> "AUX 线路输出"
        TYPE_IN_IP, TYPE_IN_BUS -> "网络/总线音频"
        TYPE_IN_HEARING_AID -> "助听器"
        TYPE_IN_REMOTE_SUBMIX -> "远程混音输出"
        TYPE_IN_BLE_HEADSET -> "蓝牙 LE 耳机"
        TYPE_IN_BLE_SPEAKER -> "蓝牙 LE 扬声器"
        TYPE_IN_BLE_BROADCAST -> "蓝牙 LE 广播音频"
        TYPE_IN_MULTICHANNEL_GROUP -> "多声道音频设备"
        TYPE_IN_BLE_HEARING_AID -> "蓝牙 LE 助听器"
        else -> "其他音频设备（类型 $type）"
    }

    fun isBluetoothAudio(type: Int): Boolean = type in setOf(
        TYPE_IN_BLUETOOTH_SCO,
        TYPE_IN_BLUETOOTH_A2DP,
        TYPE_IN_BLE_HEADSET,
        TYPE_IN_BLE_SPEAKER,
        TYPE_IN_BLE_BROADCAST,
        TYPE_IN_BLE_HEARING_AID,
    )

    fun mediaQueryLabel(mode: RouteQueryMode): String = when (mode) {
        RouteQueryMode.LOADING -> "正在读取系统媒体路由…"
        RouteQueryMode.EXACT -> "系统按媒体属性返回的当前输出"
        RouteQueryMode.CANDIDATES_ONLY -> "当前可用输出（旧版 Android 无法确认系统选中项）"
        RouteQueryMode.UNAVAILABLE -> "系统未能提供媒体路由"
    }

    fun communicationQueryLabel(mode: RouteQueryMode): String = when (mode) {
        RouteQueryMode.LOADING -> "正在读取通信路由…"
        RouteQueryMode.EXACT -> "系统当前通信设备"
        RouteQueryMode.CANDIDATES_ONLY -> "输出设备候选（不代表当前通信路由）"
        RouteQueryMode.UNAVAILABLE -> "当前 Android 版本没有公开的通信路由查询"
    }
}

object MediaCopy {
    fun message(command: MediaCommand, successful: Boolean, upFailed: Boolean = false): String = if (successful) {
        "已向当前系统媒体会话发送${command.actionLabel}。是否响应取决于正在播放的应用。"
    } else if (upFailed) {
        "已发送按下事件，但${command.actionLabel}的抬起事件发送失败；系统会话可能没有完成操作。"
    } else {
        "未能发送${command.actionLabel}；系统媒体服务暂时不可用。"
    }
}
