package app.airpodsandroid.probe.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BluetoothLogicTest {
    @Test
    fun permissionSetMatchesTheUnfilteredContract() {
        assertEquals(
            listOf(
                "android.permission.BLUETOOTH_SCAN",
                "android.permission.BLUETOOTH_CONNECT",
                "android.permission.ACCESS_COARSE_LOCATION",
                "android.permission.ACCESS_FINE_LOCATION",
            ),
            PermissionPolicy.required,
        )
        assertFalse(PermissionPolicy.required.any { it.contains("neverForLocation") })
    }

    @Test
    fun frameworkStateNumbersMapToHonestLabels() {
        assertEquals("已开启", BluetoothLogic.adapterState(BluetoothLogic.STATE_ON))
        assertEquals("关闭", BluetoothLogic.adapterState(BluetoothLogic.STATE_OFF))
        assertEquals("已绑定", BluetoothLogic.bondState(BluetoothLogic.BOND_BONDED))
        assertEquals("绑定中", BluetoothLogic.bondState(BluetoothLogic.BOND_BONDING))
        assertEquals("已连接", BluetoothLogic.profileState(BluetoothLogic.PROFILE_CONNECTED))
        assertEquals("断开中", BluetoothLogic.profileState(BluetoothLogic.PROFILE_DISCONNECTING))
        assertEquals("SCO 音频已连接", BluetoothLogic.hfpAudioState(BluetoothLogic.HFP_AUDIO_CONNECTED))
    }

    @Test
    fun scanErrorsAndAddressTypesRemainExplicit() {
        assertEquals("扫描过于频繁", BluetoothLogic.scanFailure(BluetoothLogic.SCAN_FAILED_SCANNING_TOO_FREQUENTLY))
        assertEquals("random", BluetoothLogic.addressType(1))
        assertEquals("unknown", BluetoothLogic.addressType(65535))
        assertEquals("unavailable", BluetoothLogic.addressType(null))
    }

    @Test
    fun mediaKeyNamesAndActionsPreserveRealDownUpDistinction() {
        assertEquals("HEADSETHOOK", BluetoothLogic.mediaKeyName(79))
        assertEquals("MEDIA_PLAY_PAUSE", BluetoothLogic.mediaKeyName(85))
        assertEquals("MEDIA_STOP", BluetoothLogic.mediaKeyName(86))
        assertEquals("MEDIA_NEXT", BluetoothLogic.mediaKeyName(87))
        assertEquals("MEDIA_PREVIOUS", BluetoothLogic.mediaKeyName(88))
        assertEquals("DOWN", BluetoothLogic.keyAction(0))
        assertEquals("UP", BluetoothLogic.keyAction(1))
    }

    @Test
    fun bluetoothAudioTypesAreNotConflatedWithBuiltInSpeaker() {
        assertEquals("BLUETOOTH_A2DP", BluetoothLogic.audioDeviceType(8))
        assertEquals("BLUETOOTH_SCO", BluetoothLogic.audioDeviceType(7))
        assertEquals("BUILTIN_SPEAKER", BluetoothLogic.audioDeviceType(2))
        assertEquals("BLE_HEADSET", BluetoothLogic.audioDeviceType(26))
    }
}
