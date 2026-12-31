package app.airpodsandroid.manager.model

import androidx.compose.runtime.Immutable

enum class MainDestination(val label: String) {
    DEVICE("设备"),
    ROUTES("音频"),
    MEDIA("媒体"),
}

enum class PermissionStatus {
    CHECKING,
    GRANTED,
    NEEDS_REQUEST,
    DENIED_CAN_ASK,
    DENIED_DONT_ASK,
}

@Immutable
data class PermissionUiState(
    val status: PermissionStatus = PermissionStatus.CHECKING,
    val usesRuntimePermission: Boolean = true,
)

enum class AdapterAvailability {
    LOADING,
    PRESENT,
    ABSENT,
}

enum class AdapterPowerState {
    UNKNOWN,
    OFF,
    TURNING_ON,
    ON,
    TURNING_OFF,
}

@Immutable
data class AdapterUiState(
    val availability: AdapterAvailability = AdapterAvailability.LOADING,
    val power: AdapterPowerState = AdapterPowerState.UNKNOWN,
)

enum class BondStatus {
    NONE,
    BONDING,
    BONDED,
    UNKNOWN,
}

enum class ProfileStatus {
    PENDING,
    UNAVAILABLE,
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    UNKNOWN,
}

enum class HfpAudioStatus {
    PENDING,
    UNAVAILABLE,
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    UNKNOWN,
}

@Immutable
data class BondedAudioDeviceUi(
    val id: String,
    val name: String,
    val bond: BondStatus,
    val a2dp: ProfileStatus,
    val hfp: ProfileStatus,
    val hfpAudio: HfpAudioStatus,
)

@Immutable
data class BluetoothUiState(
    val adapter: AdapterUiState = AdapterUiState(),
    val devices: List<BondedAudioDeviceUi> = emptyList(),
    val updatedAtMillis: Long? = null,
    val readError: Boolean = false,
)

enum class RouteQueryMode {
    LOADING,
    EXACT,
    CANDIDATES_ONLY,
    UNAVAILABLE,
}

@Immutable
data class AudioEndpointUi(
    val typeCode: Int,
    val typeLabel: String,
    val name: String? = null,
)

@Immutable
data class AudioRoutesUi(
    val mediaMode: RouteQueryMode = RouteQueryMode.LOADING,
    val mediaEndpoints: List<AudioEndpointUi> = emptyList(),
    val communicationMode: RouteQueryMode = RouteQueryMode.LOADING,
    val communicationEndpoints: List<AudioEndpointUi> = emptyList(),
    val updatedAtMillis: Long? = null,
)

enum class MediaCommand(val keyCode: Int, val actionLabel: String) {
    PLAY_PAUSE(85, "播放/暂停键"),
    NEXT(87, "下一首键"),
    PREVIOUS(88, "上一首键"),
}

@Immutable
data class MediaDispatchResult(
    val command: MediaCommand,
    val successful: Boolean,
    val upFailed: Boolean = false,
)

@Immutable
data class MediaFeedback(
    val successful: Boolean,
    val message: String,
    val sentAtMillis: Long?,
)

@Immutable
data class LiltUiState(
    val permission: PermissionUiState = PermissionUiState(),
    val bluetooth: BluetoothUiState = BluetoothUiState(),
    val routes: AudioRoutesUi = AudioRoutesUi(),
    val selectedDeviceId: String? = null,
    val mediaFeedback: MediaFeedback? = null,
    val actionMessage: String? = null,
) {
    val selectedDevice: BondedAudioDeviceUi?
        get() = bluetooth.devices.firstOrNull { it.id == selectedDeviceId }

    val bluetoothReady: Boolean
        get() = permission.status == PermissionStatus.GRANTED &&
            bluetooth.adapter.availability == AdapterAvailability.PRESENT &&
            bluetooth.adapter.power == AdapterPowerState.ON
}

@Immutable
data class HingeBoundsPx(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

@Immutable
data class FoldSnapshot(
    val isSeparating: Boolean,
    val isHalfOpened: Boolean,
    val isHorizontal: Boolean,
    val bounds: HingeBoundsPx,
)

sealed interface RealPosture {
    data object Flat : RealPosture
    data class Tabletop(val hinge: HingeBoundsPx) : RealPosture
}

fun classifyFold(snapshot: FoldSnapshot?): RealPosture {
    if (
        snapshot != null &&
        snapshot.isSeparating &&
        snapshot.isHalfOpened &&
        snapshot.isHorizontal
    ) {
        return RealPosture.Tabletop(snapshot.bounds)
    }
    return RealPosture.Flat
}

enum class LayoutMode { COMPACT, EXPANDED, TABLETOP }

@Immutable
data class LayoutSpec(
    val mode: LayoutMode,
    val label: String,
    val isManual: Boolean,
    val hinge: HingeBoundsPx? = null,
)

// This override exists only for deterministic layout tests and debug screenshot
// capture. It is not exposed as a control in the product interface.
enum class LayoutOverride(val key: String, val label: String) {
    AUTO("auto", "自动布局"),
    COMPACT("compact", "窄屏"),
    EXPANDED("expanded", "展开内屏"),
    TABLETOP("tabletop", "桌面形态"),
    ;

    companion object {
        fun fromKey(key: String?): LayoutOverride =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

fun resolveLayout(
    override: LayoutOverride,
    posture: RealPosture,
    widthDp: Int,
): LayoutSpec = when (override) {
    LayoutOverride.COMPACT -> LayoutSpec(LayoutMode.COMPACT, "窄屏", true)
    LayoutOverride.EXPANDED -> LayoutSpec(LayoutMode.EXPANDED, "展开内屏", true)
    LayoutOverride.TABLETOP -> LayoutSpec(LayoutMode.TABLETOP, "桌面形态", true)
    LayoutOverride.AUTO -> when (posture) {
        is RealPosture.Tabletop -> LayoutSpec(
            mode = LayoutMode.TABLETOP,
            label = "桌面形态",
            isManual = false,
            hinge = posture.hinge,
        )
        RealPosture.Flat -> if (widthDp >= 720) {
            LayoutSpec(LayoutMode.EXPANDED, "展开内屏", false)
        } else {
            LayoutSpec(LayoutMode.COMPACT, "窄屏", false)
        }
    }
}
