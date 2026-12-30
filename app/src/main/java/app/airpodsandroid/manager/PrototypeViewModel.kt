package app.airpodsandroid.manager

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import app.airpodsandroid.manager.model.DemoNotice
import app.airpodsandroid.manager.model.MainDestination
import app.airpodsandroid.manager.model.PreviewOverride
import app.airpodsandroid.manager.model.PrototypeAction
import app.airpodsandroid.manager.model.PrototypeReducer
import app.airpodsandroid.manager.model.PrototypeUiState
import app.airpodsandroid.manager.model.SoundMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PrototypeViewModel(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val _uiState = MutableStateFlow(loadState())
    val uiState: StateFlow<PrototypeUiState> = _uiState.asStateFlow()

    private val _destination = MutableStateFlow(
        runCatching { MainDestination.valueOf(savedStateHandle[KEY_DESTINATION] ?: MainDestination.DEVICE.name) }
            .getOrDefault(MainDestination.DEVICE),
    )
    val destination: StateFlow<MainDestination> = _destination.asStateFlow()

    private val _preview = MutableStateFlow(PreviewOverride.fromKey(savedStateHandle[KEY_PREVIEW]))
    val preview: StateFlow<PreviewOverride> = _preview.asStateFlow()

    fun dispatch(action: PrototypeAction) {
        val next = PrototypeReducer.reduce(_uiState.value, action)
        _uiState.value = next
        saveState(next)
    }

    fun navigate(destination: MainDestination) {
        _destination.value = destination
        savedStateHandle[KEY_DESTINATION] = destination.name
    }

    fun setPreview(preview: PreviewOverride) {
        _preview.value = preview
        savedStateHandle[KEY_PREVIEW] = preview.key
    }

    private fun loadState(): PrototypeUiState {
        val track = (savedStateHandle.get<Int>(KEY_TRACK) ?: 0).coerceIn(0, 2)
        val duration = app.airpodsandroid.manager.model.demoTracks[track].durationSeconds
        return PrototypeUiState(
            isPlaying = savedStateHandle[KEY_PLAYING] ?: true,
            trackIndex = track,
            positionSeconds = (savedStateHandle.get<Int>(KEY_POSITION) ?: 72).coerceIn(0, duration),
            soundMode = runCatching {
                SoundMode.valueOf(savedStateHandle[KEY_MODE] ?: SoundMode.ADAPTIVE.name)
            }.getOrDefault(SoundMode.ADAPTIVE),
            inEarAutoPause = savedStateHandle[KEY_AUTO_PAUSE] ?: true,
            isWorn = savedStateHandle[KEY_WORN] ?: true,
            notice = runCatching {
                DemoNotice.valueOf(savedStateHandle[KEY_NOTICE] ?: DemoNotice.NONE.name)
            }.getOrDefault(DemoNotice.NONE),
        )
    }

    private fun saveState(state: PrototypeUiState) {
        savedStateHandle[KEY_PLAYING] = state.isPlaying
        savedStateHandle[KEY_TRACK] = state.trackIndex
        savedStateHandle[KEY_POSITION] = state.positionSeconds
        savedStateHandle[KEY_MODE] = state.soundMode.name
        savedStateHandle[KEY_AUTO_PAUSE] = state.inEarAutoPause
        savedStateHandle[KEY_WORN] = state.isWorn
        savedStateHandle[KEY_NOTICE] = state.notice.name
    }

    companion object {
        const val KEY_PLAYING = "prototype_is_playing"
        const val KEY_TRACK = "prototype_track"
        const val KEY_POSITION = "prototype_position"
        const val KEY_MODE = "prototype_sound_mode"
        const val KEY_AUTO_PAUSE = "prototype_auto_pause"
        const val KEY_WORN = "prototype_worn"
        const val KEY_NOTICE = "prototype_notice"
        const val KEY_DESTINATION = "prototype_destination"
        const val KEY_PREVIEW = "prototype_preview"
    }
}
