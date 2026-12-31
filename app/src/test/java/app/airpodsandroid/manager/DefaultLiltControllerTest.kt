package app.airpodsandroid.manager

import android.app.Activity
import app.airpodsandroid.manager.controller.DefaultLiltController
import app.airpodsandroid.manager.model.AdapterAvailability
import app.airpodsandroid.manager.model.AdapterPowerState
import app.airpodsandroid.manager.model.AdapterUiState
import app.airpodsandroid.manager.model.AudioRoutesUi
import app.airpodsandroid.manager.model.BluetoothUiState
import app.airpodsandroid.manager.model.BondStatus
import app.airpodsandroid.manager.model.BondedAudioDeviceUi
import app.airpodsandroid.manager.model.HfpAudioStatus
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.model.MediaDispatchResult
import app.airpodsandroid.manager.model.PermissionStatus
import app.airpodsandroid.manager.model.PermissionUiState
import app.airpodsandroid.manager.model.ProfileStatus
import app.airpodsandroid.manager.system.AudioRouteDataSource
import app.airpodsandroid.manager.system.BluetoothDataSource
import app.airpodsandroid.manager.system.MediaController
import app.airpodsandroid.manager.system.PermissionAccess
import app.airpodsandroid.manager.system.SettingsNavigator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultLiltControllerTest {
    private val permission = FakePermission()
    private val bluetooth = FakeBluetoothSource()
    private val routes = FakeAudioRouteSource()
    private val media = FakeMediaController()
    private val settings = FakeSettingsNavigator()
    private val controller = DefaultLiltController(
        permissionAccess = permission,
        bluetoothDataSource = bluetooth,
        audioRouteDataSource = routes,
        mediaController = media,
        settingsNavigator = settings,
        clock = { 1_000L },
    )

    @Test
    fun startRefreshesBothSourcesAndStopReleasesBoth() {
        controller.onStart()

        assertTrue(bluetooth.started)
        assertTrue(routes.started)
        assertEquals(1, bluetooth.refreshCount)
        assertEquals(1, routes.refreshCount)
        assertEquals(PermissionStatus.GRANTED, controller.state.value.permission.status)

        controller.onStop()

        assertFalse(bluetooth.started)
        assertFalse(routes.started)
        assertEquals(1, bluetooth.stopCount)
        assertEquals(1, routes.stopCount)

        // A configuration change retains the ViewModel but stops and restarts
        // the Activity-scoped system observers.
        controller.onStart()
        assertTrue(bluetooth.started)
        assertTrue(routes.started)
        assertEquals(2, bluetooth.refreshCount)
        assertEquals(2, routes.refreshCount)
    }

    @Test
    fun permissionAndAdapterSnapshotsProduceExplicitUiStates() {
        permission.granted = false
        controller.onStart()
        assertEquals(PermissionStatus.NEEDS_REQUEST, controller.state.value.permission.status)
        assertFalse(controller.state.value.bluetoothReady)

        permission.granted = true
        controller.onStart()
        controller.refresh()
        bluetooth.emit(BluetoothUiState(AdapterUiState(AdapterAvailability.ABSENT)))
        assertEquals(AdapterAvailability.ABSENT, controller.state.value.bluetooth.adapter.availability)
        assertFalse(controller.state.value.bluetoothReady)

        bluetooth.emit(
            BluetoothUiState(
                adapter = AdapterUiState(AdapterAvailability.PRESENT, AdapterPowerState.OFF),
            ),
        )
        assertFalse(controller.state.value.bluetoothReady)

        bluetooth.emit(
            BluetoothUiState(
                adapter = AdapterUiState(AdapterAvailability.PRESENT, AdapterPowerState.ON),
            ),
        )
        assertTrue(controller.state.value.bluetoothReady)
    }

    @Test
    fun automaticSelectionTracksPreferredDeviceWhileManualChoiceRemains() {
        permission.granted = true
        controller.onStart()
        val phone = device("phone", "Phone", ProfileStatus.CONNECTED)
        val renamed = device("renamed", "Desk Buds", ProfileStatus.DISCONNECTED)
        bluetooth.emit(snapshot(phone, renamed))
        assertEquals("phone", controller.state.value.selectedDeviceId)

        val airPods = device("airpods", "My AirPods", ProfileStatus.CONNECTED)
        bluetooth.emit(snapshot(phone, renamed, airPods))
        assertEquals("airpods", controller.state.value.selectedDeviceId)

        controller.selectDevice("renamed")
        assertEquals("renamed", controller.state.value.selectedDeviceId)
        bluetooth.emit(snapshot(phone, renamed, airPods))
        assertEquals("renamed", controller.state.value.selectedDeviceId)
    }

    @Test
    fun mediaFeedbackIsTheControllerResultAndDoesNotInventPlaybackState() {
        controller.onStart()
        controller.dispatchMedia(MediaCommand.NEXT)

        assertEquals(listOf(MediaCommand.NEXT), media.commands)
        val feedback = controller.state.value.mediaFeedback
        assertEquals(true, feedback?.successful)
        assertTrue(feedback?.message?.startsWith("已向当前系统媒体会话发送下一首键") == true)
    }

    @Test
    fun settingsFailureIsReportedInsteadOfSilentlyIgnored() {
        settings.bluetoothResult = false
        controller.onStart()
        controller.openBluetoothSettings()
        assertTrue(controller.state.value.actionMessage?.contains("无法打开系统蓝牙设置") == true)
    }

    private fun snapshot(vararg devices: BondedAudioDeviceUi) = BluetoothUiState(
        adapter = AdapterUiState(AdapterAvailability.PRESENT, AdapterPowerState.ON),
        devices = devices.toList(),
        updatedAtMillis = 900L,
    )

    private fun device(id: String, name: String, a2dp: ProfileStatus) = BondedAudioDeviceUi(
        id = id,
        name = name,
        bond = BondStatus.BONDED,
        a2dp = a2dp,
        hfp = ProfileStatus.DISCONNECTED,
        hfpAudio = HfpAudioStatus.DISCONNECTED,
    )

    private class FakePermission(var granted: Boolean = true) : PermissionAccess {
        override val requiredPermission = "test.CONNECT"
        override val usesRuntimePermission = true
        override fun isGranted(): Boolean = granted
        override fun snapshot(activity: Activity?, requestedBefore: Boolean) = PermissionUiState(
            status = if (granted) PermissionStatus.GRANTED else PermissionStatus.NEEDS_REQUEST,
            usesRuntimePermission = true,
        )
    }

    private class FakeBluetoothSource : BluetoothDataSource {
        var started = false
        var refreshCount = 0
        var stopCount = 0
        private var listener: ((BluetoothUiState) -> Unit)? = null

        override fun start(onSnapshot: (BluetoothUiState) -> Unit) {
            started = true
            listener = onSnapshot
        }

        override fun refresh() {
            refreshCount += 1
        }

        override fun stop() {
            started = false
            stopCount += 1
        }

        fun emit(snapshot: BluetoothUiState) {
            if (started) listener?.invoke(snapshot)
        }
    }

    private class FakeAudioRouteSource : AudioRouteDataSource {
        var started = false
        var refreshCount = 0
        var stopCount = 0
        private var listener: ((AudioRoutesUi) -> Unit)? = null

        override fun start(onSnapshot: (AudioRoutesUi) -> Unit) {
            started = true
            listener = onSnapshot
        }

        override fun refresh() {
            refreshCount += 1
        }

        override fun stop() {
            started = false
            stopCount += 1
        }
    }

    private class FakeMediaController : MediaController {
        val commands = mutableListOf<MediaCommand>()
        override fun dispatch(command: MediaCommand): MediaDispatchResult {
            commands += command
            return MediaDispatchResult(command, successful = true)
        }
    }

    private class FakeSettingsNavigator : SettingsNavigator {
        var bluetoothResult = true
        var appResult = true
        override fun openBluetoothSettings(): Boolean = bluetoothResult
        override fun openAppSettings(): Boolean = appResult
    }
}
