package app.airpodsandroid.manager.controller

import android.app.Activity
import app.airpodsandroid.manager.model.LiltUiState
import app.airpodsandroid.manager.model.MediaCommand
import kotlinx.coroutines.flow.StateFlow

interface LiltController {
    val state: StateFlow<LiltUiState>
    val requiredPermission: String

    fun onStart()
    fun onResume(activity: Activity)
    fun onStop()
    fun onDestroy()
    fun onPermissionResult(activity: Activity, granted: Boolean)
    fun refresh()
    fun selectDevice(deviceId: String)
    fun restoreSelection(deviceId: String?, pinned: Boolean)
    fun dispatchMedia(command: MediaCommand)
    fun openBluetoothSettings()
    fun openAppSettings()
}
