package app.airpodsandroid.manager

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import app.airpodsandroid.manager.controller.DefaultLiltController
import app.airpodsandroid.manager.controller.LiltController
import app.airpodsandroid.manager.model.LayoutOverride
import app.airpodsandroid.manager.model.LiltUiState
import app.airpodsandroid.manager.model.MainDestination
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.system.AudioManagerMediaKeyTransport
import app.airpodsandroid.manager.system.MediaKeyController
import app.airpodsandroid.manager.system.SystemAudioRouteDataSource
import app.airpodsandroid.manager.system.SystemBluetoothDataSource
import app.airpodsandroid.manager.system.SystemPermissionAccess
import app.airpodsandroid.manager.system.SystemSettingsNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LiltViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val permissionAccess = SystemPermissionAccess(application)
    private val controller: LiltController = DefaultLiltController(
        permissionAccess = permissionAccess,
        bluetoothDataSource = SystemBluetoothDataSource(application, permissionAccess),
        audioRouteDataSource = SystemAudioRouteDataSource(application),
        mediaController = MediaKeyController(AudioManagerMediaKeyTransport(application)),
        settingsNavigator = SystemSettingsNavigator(application),
    )

    val uiState: StateFlow<LiltUiState> = controller.state
    val requiredPermission: String get() = controller.requiredPermission

    private val _destination = MutableStateFlow(MainDestination.DEVICE)
    val destination: StateFlow<MainDestination> = _destination.asStateFlow()

    private val _layoutOverride = MutableStateFlow(LayoutOverride.AUTO)
    val layoutOverride: StateFlow<LayoutOverride> = _layoutOverride.asStateFlow()

    fun onStart() = controller.onStart()
    fun onResume(activity: Activity) = controller.onResume(activity)
    fun onStop() = controller.onStop()
    fun onPermissionResult(activity: Activity, granted: Boolean) =
        controller.onPermissionResult(activity, granted)

    fun refresh() = controller.refresh()
    fun selectDevice(deviceId: String) = controller.selectDevice(deviceId)
    fun dispatchMedia(command: MediaCommand) = controller.dispatchMedia(command)
    fun openBluetoothSettings() = controller.openBluetoothSettings()
    fun openAppSettings() = controller.openAppSettings()

    fun navigate(destination: MainDestination) {
        _destination.value = destination
    }

    fun setLayoutOverride(override: LayoutOverride) {
        _layoutOverride.value = override
    }

    override fun onCleared() {
        controller.onDestroy()
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(LiltViewModel::class.java))
            @Suppress("UNCHECKED_CAST")
            return LiltViewModel(application) as T
        }
    }
}
