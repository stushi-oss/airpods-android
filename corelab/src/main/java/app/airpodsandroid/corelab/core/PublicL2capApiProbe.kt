package app.airpodsandroid.corelab.core

import android.annotation.SuppressLint
import android.bluetooth.BluetoothSocket
import android.bluetooth.BluetoothSocketSettings

/** Read-only, device-free observations of Android 17's public settings contract. */
object PublicL2capApiProbe {
    @SuppressLint("Range") // Deliberately probe the invalid BR/EDR PSM against the public LE-only API.
    fun run(): List<PublicApiProbeResult> = listOf(
        attempt("setSocketType(TYPE_L2CAP=3)") {
            BluetoothSocketSettings.Builder().setSocketType(BluetoothSocket.TYPE_L2CAP)
        },
        attempt("setL2capPsm(0x1001)") {
            BluetoothSocketSettings.Builder().setL2capPsm(0x1001)
        },
        attempt("TYPE_LE + PSM 129 + build()") {
            BluetoothSocketSettings.Builder()
                .setSocketType(BluetoothSocket.TYPE_LE)
                .setL2capPsm(129)
                .setAuthenticationRequired(false)
                .setEncryptionRequired(false)
                .build()
        },
    )

    private fun attempt(label: String, block: () -> Unit): PublicApiProbeResult = try {
        block()
        PublicApiProbeRenderer.accepted(label)
    } catch (error: Exception) {
        PublicApiProbeRenderer.rejected(label, error)
    }
}
