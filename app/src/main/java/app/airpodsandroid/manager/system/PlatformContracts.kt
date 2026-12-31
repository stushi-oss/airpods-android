package app.airpodsandroid.manager.system

import android.app.Activity
import app.airpodsandroid.manager.model.AudioRoutesUi
import app.airpodsandroid.manager.model.BluetoothUiState
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.model.MediaDispatchResult
import app.airpodsandroid.manager.model.PermissionUiState

interface PermissionAccess {
    val requiredPermission: String
    val usesRuntimePermission: Boolean
    fun isGranted(): Boolean
    fun snapshot(activity: Activity?, requestedBefore: Boolean): PermissionUiState
}

interface BluetoothDataSource {
    fun start(onSnapshot: (BluetoothUiState) -> Unit)
    fun refresh()
    fun stop()
}

interface AudioRouteDataSource {
    fun start(onSnapshot: (AudioRoutesUi) -> Unit)
    fun refresh()
    fun stop()
}

interface MediaController {
    fun dispatch(command: MediaCommand): MediaDispatchResult
}

interface SettingsNavigator {
    fun openBluetoothSettings(): Boolean
    fun openAppSettings(): Boolean
}
