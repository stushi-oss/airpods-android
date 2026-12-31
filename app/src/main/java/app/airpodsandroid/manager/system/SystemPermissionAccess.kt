package app.airpodsandroid.manager.system

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import app.airpodsandroid.manager.model.PermissionPolicy
import app.airpodsandroid.manager.model.PermissionStatus
import app.airpodsandroid.manager.model.PermissionUiState

class SystemPermissionAccess(
    context: Context,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
) : PermissionAccess {
    private val appContext = context.applicationContext

    override val requiredPermission: String = PermissionPolicy.requiredPermission(sdkInt)
    override val usesRuntimePermission: Boolean = sdkInt >= Build.VERSION_CODES.S

    override fun isGranted(): Boolean =
        appContext.checkSelfPermission(requiredPermission) == PackageManager.PERMISSION_GRANTED

    override fun snapshot(activity: Activity?, requestedBefore: Boolean): PermissionUiState {
        val granted = isGranted()
        val rationale = if (!granted && requestedBefore && activity != null && usesRuntimePermission) {
            runCatching { activity.shouldShowRequestPermissionRationale(requiredPermission) }
                .getOrDefault(false)
        } else {
            false
        }
        return PermissionUiState(
            status = PermissionPolicy.status(granted, requestedBefore, rationale),
            usesRuntimePermission = usesRuntimePermission,
        )
    }
}
