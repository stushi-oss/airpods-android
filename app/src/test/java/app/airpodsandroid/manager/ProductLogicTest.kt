package app.airpodsandroid.manager

import app.airpodsandroid.manager.model.AdapterAvailability
import app.airpodsandroid.manager.model.AdapterPowerState
import app.airpodsandroid.manager.model.AdapterUiState
import app.airpodsandroid.manager.model.AudioCopy
import app.airpodsandroid.manager.model.BluetoothDeviceCandidate
import app.airpodsandroid.manager.model.BluetoothStateCopy
import app.airpodsandroid.manager.model.BondedAudioDeviceUi
import app.airpodsandroid.manager.model.HfpAudioStatus
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.model.MediaCopy
import app.airpodsandroid.manager.model.PermissionPolicy
import app.airpodsandroid.manager.model.PermissionStatus
import app.airpodsandroid.manager.model.ProfileStatus
import app.airpodsandroid.manager.model.RouteQueryMode
import app.airpodsandroid.manager.model.isAudioDeviceCandidate
import app.airpodsandroid.manager.model.preferredDeviceId
import app.airpodsandroid.manager.model.selectedDeviceId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductLogicTest {
    @Test
    fun permissionPolicyDistinguishesRequestRetryAndDontAsk() {
        assertEquals(PermissionPolicy.BLUETOOTH, PermissionPolicy.requiredPermission(30))
        assertEquals(PermissionPolicy.BLUETOOTH_CONNECT, PermissionPolicy.requiredPermission(31))
        assertEquals(PermissionStatus.GRANTED, PermissionPolicy.status(true, false, false))
        assertEquals(PermissionStatus.NEEDS_REQUEST, PermissionPolicy.status(false, false, false))
        assertEquals(PermissionStatus.DENIED_CAN_ASK, PermissionPolicy.status(false, true, true))
        assertEquals(PermissionStatus.DENIED_DONT_ASK, PermissionPolicy.status(false, true, false))
    }

    @Test
    fun adapterAndProfileCodesMapToExplicitStates() {
        assertEquals(AdapterPowerState.ON, BluetoothStateCopy.powerState(12))
        assertEquals(AdapterPowerState.OFF, BluetoothStateCopy.powerState(10))
        assertEquals("无蓝牙适配器", BluetoothStateCopy.adapterLabel(AdapterUiState(AdapterAvailability.ABSENT)))
        assertEquals("已关闭", BluetoothStateCopy.adapterLabel(AdapterUiState(AdapterAvailability.PRESENT, AdapterPowerState.OFF)))

        assertEquals(ProfileStatus.PENDING, BluetoothStateCopy.profileStatus(2, proxyReady = false))
        assertEquals(ProfileStatus.CONNECTED, BluetoothStateCopy.profileStatus(2, proxyReady = true))
        assertEquals(ProfileStatus.DISCONNECTING, BluetoothStateCopy.profileStatus(3, proxyReady = true))
        assertEquals("正在读取…", BluetoothStateCopy.profileLabel(ProfileStatus.PENDING))
        assertEquals("未连接", BluetoothStateCopy.profileLabel(ProfileStatus.DISCONNECTED))
        assertEquals(HfpAudioStatus.CONNECTED, BluetoothStateCopy.hfpAudioStatus(12, proxyReady = true))
        assertEquals(HfpAudioStatus.PENDING, BluetoothStateCopy.hfpAudioStatus(12, proxyReady = false))
    }

    @Test
    fun audioTypesAndRouteWordingStayDistinct() {
        assertEquals("内置扬声器", AudioCopy.deviceTypeLabel(AudioCopy.TYPE_IN_BUILTIN_SPEAKER))
        assertEquals("蓝牙媒体音频（A2DP）", AudioCopy.deviceTypeLabel(AudioCopy.TYPE_IN_BLUETOOTH_A2DP))
        assertTrue(AudioCopy.isBluetoothAudio(AudioCopy.TYPE_IN_BLUETOOTH_A2DP))
        assertTrue(AudioCopy.isBluetoothAudio(AudioCopy.TYPE_IN_BLUETOOTH_SCO))
        assertFalse(AudioCopy.isBluetoothAudio(AudioCopy.TYPE_IN_BUILTIN_SPEAKER))

        assertEquals("系统按媒体属性返回的当前输出", AudioCopy.mediaQueryLabel(RouteQueryMode.EXACT))
        assertTrue(AudioCopy.mediaQueryLabel(RouteQueryMode.CANDIDATES_ONLY).contains("无法确认"))
        assertEquals("系统当前通信设备", AudioCopy.communicationQueryLabel(RouteQueryMode.EXACT))
        assertTrue(AudioCopy.communicationQueryLabel(RouteQueryMode.CANDIDATES_ONLY).contains("不代表"))
    }

    @Test
    fun audioFilterUsesDeviceClassAndLiveProfilesInsteadOfAirPodsNameAlone() {
        assertTrue(
            isAudioDeviceCandidate(
                BluetoothDeviceCandidate(
                    name = "客厅改名后的音箱",
                    majorDeviceClass = 0x0400,
                    a2dp = ProfileStatus.DISCONNECTED,
                    hfp = ProfileStatus.DISCONNECTED,
                ),
            ),
        )
        assertTrue(
            isAudioDeviceCandidate(
                BluetoothDeviceCandidate("No class", null, ProfileStatus.CONNECTED, ProfileStatus.DISCONNECTED),
            ),
        )
        assertTrue(
            isAudioDeviceCandidate(
                BluetoothDeviceCandidate("My AirPods", null, ProfileStatus.DISCONNECTED, ProfileStatus.DISCONNECTED),
            ),
        )
        assertFalse(
            isAudioDeviceCandidate(
                BluetoothDeviceCandidate("Quiet Mouse", 0x0080, ProfileStatus.DISCONNECTED, ProfileStatus.DISCONNECTED),
            ),
        )
    }

    @Test
    fun automaticSelectionPrefersConnectedThenAirPodsButUserChoiceIsPinned() {
        val phone = device("phone", "Phone", ProfileStatus.CONNECTED, ProfileStatus.DISCONNECTED)
        val airPods = device("airpods", "Renamed AirPods", ProfileStatus.DISCONNECTED, ProfileStatus.DISCONNECTED)
        val connectedAirPods = device("connected-airpods", "My AirPods", ProfileStatus.CONNECTED, ProfileStatus.DISCONNECTED)

        assertEquals("phone", preferredDeviceId(listOf(airPods, phone)))
        assertEquals("connected-airpods", preferredDeviceId(listOf(airPods, phone, connectedAirPods)))
        assertEquals("phone" to false, selectedDeviceId(null, false, listOf(airPods, phone)))
        assertEquals("airpods" to true, selectedDeviceId("airpods", true, listOf(airPods, phone)))
        assertEquals("phone" to false, selectedDeviceId("missing", true, listOf(airPods, phone)))
    }

    @Test
    fun mediaFeedbackDescribesDispatchWithoutClaimingExternalPlayback() {
        val message = MediaCopy.message(MediaCommand.NEXT, successful = true)
        assertEquals("已向当前系统媒体会话发送下一首键。是否响应取决于正在播放的应用。", message)
        assertTrue(MediaCopy.message(MediaCommand.PLAY_PAUSE, false, upFailed = true).contains("抬起事件发送失败"))
        assertFalse(message.contains("正在播放曲目"))
    }

    private fun device(
        id: String,
        name: String,
        a2dp: ProfileStatus,
        hfp: ProfileStatus,
    ) = BondedAudioDeviceUi(
        id = id,
        name = name,
        bond = app.airpodsandroid.manager.model.BondStatus.BONDED,
        a2dp = a2dp,
        hfp = hfp,
        hfpAudio = HfpAudioStatus.DISCONNECTED,
    )
}
