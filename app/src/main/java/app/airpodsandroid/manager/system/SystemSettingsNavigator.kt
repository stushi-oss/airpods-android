package app.airpodsandroid.manager.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

class SystemSettingsNavigator(context: Context) : SettingsNavigator {
    private val appContext = context.applicationContext

    override fun openBluetoothSettings(): Boolean =
        launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) || launch(Intent(Settings.ACTION_SETTINGS))

    override fun openAppSettings(): Boolean = launch(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", appContext.packageName, null),
        ),
    )

    private fun launch(intent: Intent): Boolean = runCatching {
        appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
