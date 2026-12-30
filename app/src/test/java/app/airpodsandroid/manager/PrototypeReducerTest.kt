package app.airpodsandroid.manager

import app.airpodsandroid.manager.model.DemoNotice
import app.airpodsandroid.manager.model.PrototypeAction
import app.airpodsandroid.manager.model.PrototypeReducer
import app.airpodsandroid.manager.model.PrototypeUiState
import app.airpodsandroid.manager.model.SoundMode
import app.airpodsandroid.manager.model.demoTracks
import app.airpodsandroid.manager.model.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrototypeReducerTest {
    @Test
    fun playbackAndTrackControlsUseStableSemantics() {
        val initial = PrototypeUiState()
        val paused = PrototypeReducer.reduce(initial, PrototypeAction.TogglePlayback)
        assertFalse(paused.isPlaying)

        val next = PrototypeReducer.reduce(paused, PrototypeAction.NextTrack)
        assertEquals(1, next.trackIndex)
        assertTrue(next.isPlaying)
        assertEquals(0, next.positionSeconds)

        val wrapped = PrototypeReducer.reduce(
            next.copy(trackIndex = demoTracks.lastIndex),
            PrototypeAction.NextTrack,
        )
        assertEquals(0, wrapped.trackIndex)
    }

    @Test
    fun seekIsClampedToCurrentTrack() {
        val initial = PrototypeUiState()
        assertEquals(0, PrototypeReducer.reduce(initial, PrototypeAction.Seek(-50)).positionSeconds)
        assertEquals(
            initial.durationSeconds,
            PrototypeReducer.reduce(initial, PrototypeAction.Seek(9000)).positionSeconds,
        )
    }

    @Test
    fun removingAnEarAutoPausesOnlyWhenEnabledAndPlaying() {
        val initial = PrototypeUiState(isPlaying = true, inEarAutoPause = true)
        val removed = PrototypeReducer.reduce(initial, PrototypeAction.ToggleWorn)
        assertFalse(removed.isWorn)
        assertFalse(removed.isPlaying)
        assertEquals(DemoNotice.EAR_REMOVED_AUTO_PAUSED, removed.notice)

        val manual = initial.copy(inEarAutoPause = false)
        val manualRemoved = PrototypeReducer.reduce(manual, PrototypeAction.ToggleWorn)
        assertTrue(manualRemoved.isPlaying)
        assertEquals(DemoNotice.EAR_REMOVED_STILL_PLAYING, manualRemoved.notice)
    }

    @Test
    fun rewearingDoesNotSilentlyResumePlayback() {
        val removedAndPaused = PrototypeUiState(isPlaying = false, isWorn = false)
        val reworn = PrototypeReducer.reduce(removedAndPaused, PrototypeAction.ToggleWorn)
        assertTrue(reworn.isWorn)
        assertFalse(reworn.isPlaying)
        assertEquals(DemoNotice.EAR_REWEARED, reworn.notice)
    }

    @Test
    fun enablingAutoPauseWhileRemovedPausesCurrentDemo() {
        val state = PrototypeUiState(isPlaying = true, isWorn = false, inEarAutoPause = false)
        val updated = PrototypeReducer.reduce(state, PrototypeAction.ToggleInEarAutoPause)
        assertTrue(updated.inEarAutoPause)
        assertFalse(updated.isPlaying)
        assertEquals(DemoNotice.EAR_REMOVED_AUTO_PAUSED, updated.notice)
    }

    @Test
    fun soundModesAndTimeFormattingArePure() {
        val state = PrototypeReducer.reduce(
            PrototypeUiState(),
            PrototypeAction.SelectSoundMode(SoundMode.TRANSPARENCY),
        )
        assertEquals(SoundMode.TRANSPARENCY, state.soundMode)
        assertEquals("0:00", formatDuration(0))
        assertEquals("3:58", formatDuration(238))
    }
}
