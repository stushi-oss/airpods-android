package app.airpodsandroid.probe.core

object PermissionPolicy {
    const val BLUETOOTH_SCAN = "android.permission.BLUETOOTH_SCAN"
    const val BLUETOOTH_CONNECT = "android.permission.BLUETOOTH_CONNECT"
    const val ACCESS_COARSE_LOCATION = "android.permission.ACCESS_COARSE_LOCATION"
    const val ACCESS_FINE_LOCATION = "android.permission.ACCESS_FINE_LOCATION"

    // No neverForLocation flag exists on BLUETOOTH_SCAN. Fine location is part of the
    // unfiltered Android 12+ permission contract for this scan, not a location feature.
    val required = listOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT, ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)

    fun displayName(permission: String): String = when (permission) {
        BLUETOOTH_SCAN -> "附近设备（BLE 扫描）"
        BLUETOOTH_CONNECT -> "附近设备（连接状态）"
        ACCESS_COARSE_LOCATION -> "粗略位置（精确位置系统请求所必需，不读取位置）"
        ACCESS_FINE_LOCATION -> "精确位置（仅用于未过滤 BLE 扫描，不读取位置）"
        else -> permission
    }
}

object BluetoothLogic {
    const val STATE_OFF = 10
    const val STATE_TURNING_ON = 11
    const val STATE_ON = 12
    const val STATE_TURNING_OFF = 13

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

    const val SCAN_FAILED_ALREADY_STARTED = 1
    const val SCAN_FAILED_APPLICATION_REGISTRATION_FAILED = 2
    const val SCAN_FAILED_INTERNAL_ERROR = 3
    const val SCAN_FAILED_FEATURE_UNSUPPORTED = 4
    const val SCAN_FAILED_SCANNING_TOO_FREQUENTLY = 5
    const val SCAN_FAILED_OUT_OF_HARDWARE_RESOURCES = 6

    fun adapterState(state: Int): String = when (state) {
        STATE_OFF -> "关闭"
        STATE_TURNING_ON -> "正在打开"
        STATE_ON -> "已开启"
        STATE_TURNING_OFF -> "正在关闭"
        else -> "未知（$state）"
    }

    fun bondState(state: Int): String = when (state) {
        BOND_NONE -> "未绑定"
        BOND_BONDING -> "绑定中"
        BOND_BONDED -> "已绑定"
        else -> "未知（$state）"
    }

    fun profileState(state: Int): String = when (state) {
        PROFILE_DISCONNECTED -> "断开"
        PROFILE_CONNECTING -> "连接中"
        PROFILE_CONNECTED -> "已连接"
        PROFILE_DISCONNECTING -> "断开中"
        else -> "未知（$state）"
    }

    fun hfpAudioState(state: Int): String = when (state) {
        HFP_AUDIO_DISCONNECTED -> "SCO 音频未连接"
        HFP_AUDIO_CONNECTING -> "SCO 音频连接中"
        HFP_AUDIO_CONNECTED -> "SCO 音频已连接"
        else -> "SCO 音频未知（$state）"
    }

    fun scanFailure(code: Int): String = when (code) {
        SCAN_FAILED_ALREADY_STARTED -> "已有扫描正在运行"
        SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "应用注册扫描失败"
        SCAN_FAILED_INTERNAL_ERROR -> "蓝牙栈内部错误"
        SCAN_FAILED_FEATURE_UNSUPPORTED -> "扫描功能不受支持"
        SCAN_FAILED_SCANNING_TOO_FREQUENTLY -> "扫描过于频繁"
        SCAN_FAILED_OUT_OF_HARDWARE_RESOURCES -> "扫描硬件资源不可用"
        else -> "未知扫描错误（$code）"
    }

    fun addressType(type: Int?): String = when (type) {
        0 -> "public"
        1 -> "random"
        255 -> "anonymous"
        65535 -> "unknown"
        null -> "unavailable"
        else -> "other_$type"
    }

    fun mediaKeyName(keyCode: Int): String = when (keyCode) {
        79 -> "HEADSETHOOK"
        85 -> "MEDIA_PLAY_PAUSE"
        86 -> "MEDIA_STOP"
        87 -> "MEDIA_NEXT"
        88 -> "MEDIA_PREVIOUS"
        89 -> "MEDIA_REWIND"
        90 -> "MEDIA_FAST_FORWARD"
        126 -> "MEDIA_PLAY"
        127 -> "MEDIA_PAUSE"
        else -> "KEYCODE_$keyCode"
    }

    fun keyAction(action: Int): String = when (action) {
        0 -> "DOWN"
        1 -> "UP"
        2 -> "MULTIPLE"
        else -> "ACTION_$action"
    }

    fun audioDeviceType(type: Int): String = when (type) {
        1 -> "BUILTIN_EARPIECE"
        2 -> "BUILTIN_SPEAKER"
        3 -> "WIRED_HEADSET"
        4 -> "WIRED_HEADPHONES"
        5 -> "LINE_ANALOG"
        6 -> "LINE_DIGITAL"
        7 -> "BLUETOOTH_SCO"
        8 -> "BLUETOOTH_A2DP"
        9 -> "HDMI"
        10 -> "HDMI_ARC"
        11 -> "USB_DEVICE"
        12 -> "USB_ACCESSORY"
        13 -> "DOCK"
        14 -> "FM"
        15 -> "BUILTIN_MIC"
        16 -> "FM_TUNER"
        17 -> "TV_TUNER"
        18 -> "TELEPHONY"
        19 -> "AUX_LINE"
        20 -> "IP"
        21 -> "BUS"
        22 -> "USB_HEADSET"
        23 -> "HEARING_AID"
        24 -> "BUILTIN_SPEAKER_SAFE"
        25 -> "REMOTE_SUBMIX"
        26 -> "BLE_HEADSET"
        27 -> "BLE_SPEAKER"
        29 -> "HDMI_EARC"
        30 -> "BLE_BROADCAST"
        31 -> "DOCK_ANALOG"
        32 -> "MULTICHANNEL_GROUP"
        33 -> "BLE_HEARING_AID"
        34 -> "BLE_CENTRAL"
        35 -> "BLE_CENTRAL_BROADCAST"
        else -> "AUDIO_TYPE_$type"
    }
}
