package app.airpodsandroid.probe.system

data class PermissionUi(
    val name: String,
    val label: String,
    val granted: Boolean,
    val permanentlyDenied: Boolean,
)

data class EnvironmentUi(
    val manufacturer: String,
    val model: String,
    val release: String,
    val sdk: Int,
    val versionName: String,
    val versionCode: Long,
    val bluetoothAvailable: Boolean,
    val bluetoothEnabled: Boolean,
    val adapterStateLabel: String,
    val systemLocationSwitchEnabled: Boolean,
    val permissions: List<PermissionUi>,
)

data class BondedDeviceUi(
    val alias: String,
    val nameHint: String?,
    val bondLabel: String,
    val a2dpLabel: String,
    val hfpLabel: String,
    val hfpAudioLabel: String,
)

data class AudioRouteUi(
    val mediaCandidates: List<String>,
    val voiceCandidates: List<String>,
    val communicationDevice: String,
)

data class AppleBroadcastUi(
    val alias: String,
    val observedUtc: String,
    val rssiDbm: Int,
    val manufacturerDataHex: String,
    val rawLength: Int,
    val payloadLength: Int,
)

data class ScanUi(
    val active: Boolean,
    val status: String,
    val locationSwitchWarning: Boolean,
    val resultCount: Int,
    val appleCount: Int,
    val aliasCount: Int,
    val resultCap: Int,
    val capReached: Boolean,
    val recentApple: List<AppleBroadcastUi>,
)

data class MediaUi(
    val captureActive: Boolean,
    val dispatchPairCount: Int,
    val callbackEventCount: Int,
    val tonePlaying: Boolean,
    val latestCallback: String?,
)

data class ExportUi(
    val running: Boolean,
    val lastFilePath: String?,
    val lastFileName: String?,
    val lastError: String?,
)
