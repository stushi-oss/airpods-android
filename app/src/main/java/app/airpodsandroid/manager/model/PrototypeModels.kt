package app.airpodsandroid.manager.model

import androidx.compose.runtime.Immutable

@Immutable
data class DemoTrack(
    val title: String,
    val artist: String,
    val durationSeconds: Int,
)

val demoTracks = listOf(
    DemoTrack("纸月亮", "北纬电台 · 演示曲目", 238),
    DemoTrack("夜行地图", "灰蓝频道 · 演示曲目", 221),
    DemoTrack("雨后站台", "留白合奏 · 演示曲目", 256),
)

enum class SoundMode(val label: String) {
    NOISE_CANCELLING("降噪 ANC"),
    TRANSPARENCY("通透"),
    ADAPTIVE("自适应"),
}

enum class MainDestination(val label: String) {
    DEVICE("设备"),
    LAB("实验"),
    BOUNDARY("边界"),
}

enum class DemoNotice {
    NONE,
    EAR_REMOVED_AUTO_PAUSED,
    EAR_REMOVED_STILL_PLAYING,
    EAR_REWEARED,
    AUTO_PAUSE_UPDATED,
}

@Immutable
data class PrototypeUiState(
    val isPlaying: Boolean = true,
    val trackIndex: Int = 0,
    val positionSeconds: Int = 72,
    val soundMode: SoundMode = SoundMode.ADAPTIVE,
    val inEarAutoPause: Boolean = true,
    val isWorn: Boolean = true,
    val notice: DemoNotice = DemoNotice.NONE,
) {
    val currentTrack: DemoTrack get() = demoTracks[trackIndex]
    val durationSeconds: Int get() = currentTrack.durationSeconds
}

sealed interface PrototypeAction {
    data object TogglePlayback : PrototypeAction
    data object NextTrack : PrototypeAction
    data object PreviousTrack : PrototypeAction
    data class Seek(val seconds: Int) : PrototypeAction
    data class SelectSoundMode(val mode: SoundMode) : PrototypeAction
    data object ToggleInEarAutoPause : PrototypeAction
    data object ToggleWorn : PrototypeAction
}

object PrototypeReducer {
    fun reduce(state: PrototypeUiState, action: PrototypeAction): PrototypeUiState = when (action) {
        PrototypeAction.TogglePlayback -> state.copy(isPlaying = !state.isPlaying)
        PrototypeAction.NextTrack -> state.copy(
            isPlaying = true,
            trackIndex = (state.trackIndex + 1) % demoTracks.size,
            positionSeconds = 0,
        )
        PrototypeAction.PreviousTrack -> state.copy(
            isPlaying = true,
            trackIndex = (state.trackIndex + demoTracks.lastIndex) % demoTracks.size,
            positionSeconds = 0,
        )
        is PrototypeAction.Seek -> state.copy(
            positionSeconds = action.seconds.coerceIn(0, state.durationSeconds),
        )
        is PrototypeAction.SelectSoundMode -> state.copy(soundMode = action.mode)
        PrototypeAction.ToggleInEarAutoPause -> {
            val enabled = !state.inEarAutoPause
            if (enabled && !state.isWorn && state.isPlaying) {
                state.copy(
                    inEarAutoPause = true,
                    isPlaying = false,
                    notice = DemoNotice.EAR_REMOVED_AUTO_PAUSED,
                )
            } else {
                state.copy(
                    inEarAutoPause = enabled,
                    notice = DemoNotice.AUTO_PAUSE_UPDATED,
                )
            }
        }
        PrototypeAction.ToggleWorn -> if (state.isWorn) {
            val shouldPause = state.inEarAutoPause && state.isPlaying
            state.copy(
                isWorn = false,
                isPlaying = if (shouldPause) false else state.isPlaying,
                notice = if (shouldPause) {
                    DemoNotice.EAR_REMOVED_AUTO_PAUSED
                } else {
                    DemoNotice.EAR_REMOVED_STILL_PLAYING
                },
            )
        } else {
            state.copy(isWorn = true, notice = DemoNotice.EAR_REWEARED)
        }
    }
}

enum class PreviewOverride(val key: String, val label: String) {
    AUTO("auto", "自动布局"),
    COMPACT("compact", "窄直板预览"),
    EXPANDED("expanded", "展开内屏预览"),
    TABLETOP("tabletop", "桌面形态预览"),
    ;

    companion object {
        fun fromKey(key: String?): PreviewOverride =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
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
    val isPreview: Boolean,
    val hinge: HingeBoundsPx? = null,
)

fun resolveLayout(
    preview: PreviewOverride,
    posture: RealPosture,
    widthDp: Int,
): LayoutSpec = when (preview) {
    PreviewOverride.COMPACT -> LayoutSpec(
        mode = LayoutMode.COMPACT,
        label = "窄直板预览 · 手动",
        isPreview = true,
    )
    PreviewOverride.EXPANDED -> LayoutSpec(
        mode = LayoutMode.EXPANDED,
        label = "展开内屏预览 · 手动",
        isPreview = true,
    )
    PreviewOverride.TABLETOP -> LayoutSpec(
        mode = LayoutMode.TABLETOP,
        label = "桌面预览 · 非真实转轴",
        isPreview = true,
    )
    PreviewOverride.AUTO -> when (posture) {
        is RealPosture.Tabletop -> LayoutSpec(
            mode = LayoutMode.TABLETOP,
            label = "真实姿态 · HALF_OPENED",
            isPreview = false,
            hinge = posture.hinge,
        )
        RealPosture.Flat -> if (widthDp >= 720) {
            LayoutSpec(
                mode = LayoutMode.EXPANDED,
                label = "自适应 · 展开内屏",
                isPreview = false,
            )
        } else {
            LayoutSpec(
                mode = LayoutMode.COMPACT,
                label = "自适应 · 窄直板",
                isPreview = false,
            )
        }
    }
}

fun formatDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(safe / 60, safe % 60)
}
