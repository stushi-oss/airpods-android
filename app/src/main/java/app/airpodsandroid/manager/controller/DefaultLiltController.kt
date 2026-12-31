package app.airpodsandroid.manager.controller

import android.app.Activity
import app.airpodsandroid.manager.model.AudioRoutesUi
import app.airpodsandroid.manager.model.BluetoothUiState
import app.airpodsandroid.manager.model.LiltUiState
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.model.MediaCopy
import app.airpodsandroid.manager.model.MediaFeedback
import app.airpodsandroid.manager.model.PermissionStatus
import app.airpodsandroid.manager.model.selectedDeviceId
import app.airpodsandroid.manager.system.AudioRouteDataSource
import app.airpodsandroid.manager.system.BluetoothDataSource
import app.airpodsandroid.manager.system.MediaController
import app.airpodsandroid.manager.system.PermissionAccess
import app.airpodsandroid.manager.system.SettingsNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DefaultLiltController(
    private val permissionAccess: PermissionAccess,
    private val bluetoothDataSource: BluetoothDataSource,
    private val audioRouteDataSource: AudioRouteDataSource,
    private val mediaController: MediaController,
    private val settingsNavigator: SettingsNavigator,
    private val clock: () -> Long = System::currentTimeMillis,
) : LiltController {
    private val _state = MutableStateFlow(LiltUiState())
    override val state: StateFlow<LiltUiState> = _state.asStateFlow()

    override val requiredPermission: String
        get() = permissionAccess.requiredPermission

    private var started = false
    private var destroyed = false
    private var permissionRequestAttempted = false
    private var selectionPinned = false

    override fun onStart() {
        if (started || destroyed) return
        started = true
        syncPermission(activity = null)
        bluetoothDataSource.start(::onBluetoothSnapshot)
        audioRouteDataSource.start(::onRoutesSnapshot)
        bluetoothDataSource.refresh()
        audioRouteDataSource.refresh()
    }

    override fun onResume(activity: Activity) {
        if (destroyed) return
        syncPermission(activity)
        if (permissionAccess.isGranted()) {
            bluetoothDataSource.refresh()
        }
        audioRouteDataSource.refresh()
    }

    override fun onPermissionResult(activity: Activity, granted: Boolean) {
        permissionRequestAttempted = true
        val snapshot = permissionAccess.snapshot(activity, requestedBefore = true)
        _state.update { current ->
            if (snapshot.status == PermissionStatus.GRANTED) {
                current.copy(permission = snapshot, actionMessage = null)
            } else {
                current.copy(
                    permission = snapshot,
                    bluetooth = BluetoothUiState(),
                    selectedDeviceId = null,
                )
            }
        }
        if (granted && snapshot.status == PermissionStatus.GRANTED) {
            bluetoothDataSource.refresh()
        } else {
            bluetoothDataSource.refresh()
        }
        audioRouteDataSource.refresh()
    }

    override fun onStop() {
        if (!started) return
        started = false
        bluetoothDataSource.stop()
        audioRouteDataSource.stop()
    }

    override fun onDestroy() {
        if (destroyed) return
        onStop()
        destroyed = true
    }

    override fun refresh() {
        if (destroyed) return
        syncPermission(activity = null)
        if (permissionAccess.isGranted()) bluetoothDataSource.refresh()
        audioRouteDataSource.refresh()
        _state.update { it.copy(actionMessage = null) }
    }

    override fun selectDevice(deviceId: String) {
        val exists = _state.value.bluetooth.devices.any { it.id == deviceId }
        if (!exists) return
        selectionPinned = true
        _state.update { it.copy(selectedDeviceId = deviceId) }
    }

    override fun restoreSelection(deviceId: String?, pinned: Boolean) {
        if (deviceId == null) return
        selectionPinned = pinned
        _state.update { current ->
            current.copy(selectedDeviceId = deviceId)
        }
    }

    override fun dispatchMedia(command: MediaCommand) {
        val result = mediaController.dispatch(command)
        val feedback = MediaFeedback(
            successful = result.successful,
            message = MediaCopy.message(command, result.successful, result.upFailed),
            sentAtMillis = clock(),
        )
        _state.update { it.copy(mediaFeedback = feedback) }
    }

    override fun openBluetoothSettings() {
        val opened = settingsNavigator.openBluetoothSettings()
        _state.update {
            it.copy(actionMessage = if (opened) null else "无法打开系统蓝牙设置，请从系统设置中手动进入蓝牙。")
        }
    }

    override fun openAppSettings() {
        val opened = settingsNavigator.openAppSettings()
        _state.update {
            it.copy(actionMessage = if (opened) null else "无法打开应用设置，请从系统设置中手动选择本应用。")
        }
    }

    private fun syncPermission(activity: Activity?) {
        val snapshot = permissionAccess.snapshot(activity, permissionRequestAttempted)
        _state.update { current ->
            if (snapshot.status == PermissionStatus.GRANTED) {
                current.copy(permission = snapshot)
            } else {
                current.copy(
                    permission = snapshot,
                    bluetooth = BluetoothUiState(),
                    selectedDeviceId = null,
                )
            }
        }
    }

    private fun onBluetoothSnapshot(snapshot: BluetoothUiState) {
        if (!started) return
        val current = _state.value
        val selection = selectedDeviceId(current.selectedDeviceId, selectionPinned, snapshot.devices)
        selectionPinned = selection.second && snapshot.devices.any { it.id == selection.first }
        _state.update {
            it.copy(
                bluetooth = snapshot,
                selectedDeviceId = selection.first,
            )
        }
    }

    private fun onRoutesSnapshot(snapshot: AudioRoutesUi) {
        if (!started) return
        _state.update { it.copy(routes = snapshot) }
    }
}
