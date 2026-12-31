package app.airpodsandroid.manager

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.airpodsandroid.manager.model.AdapterAvailability
import app.airpodsandroid.manager.model.AdapterPowerState
import app.airpodsandroid.manager.model.AdapterUiState
import app.airpodsandroid.manager.model.AudioEndpointUi
import app.airpodsandroid.manager.model.AudioRoutesUi
import app.airpodsandroid.manager.model.BluetoothUiState
import app.airpodsandroid.manager.model.BondStatus
import app.airpodsandroid.manager.model.BondedAudioDeviceUi
import app.airpodsandroid.manager.model.HfpAudioStatus
import app.airpodsandroid.manager.model.LayoutMode
import app.airpodsandroid.manager.model.LayoutOverride
import app.airpodsandroid.manager.model.LiltUiState
import app.airpodsandroid.manager.model.MainDestination
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.model.MediaCopy
import app.airpodsandroid.manager.model.MediaFeedback
import app.airpodsandroid.manager.model.PermissionStatus
import app.airpodsandroid.manager.model.PermissionUiState
import app.airpodsandroid.manager.model.ProfileStatus
import app.airpodsandroid.manager.model.RouteQueryMode
import app.airpodsandroid.manager.ui.LiltActions
import app.airpodsandroid.manager.ui.LiltApp
import app.airpodsandroid.manager.ui.theme.LiltTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PublicV1InteractionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun permissionPageWaitsForUserActionAndRoutesDeniedStateToAppSettings() {
        var state by mutableStateOf(
            LiltUiState(permission = PermissionUiState(PermissionStatus.NEEDS_REQUEST)),
        )
        val events = mutableListOf<String>()
        composeRule.setContent {
            LiltTheme {
                LiltApp(
                    state = state,
                    destination = MainDestination.DEVICE,
                    actions = recordingActions(events),
                    layoutOverride = LayoutOverride.COMPACT,
                )
            }
        }

        composeRule.onNodeWithText("连接状态读取权限").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("允许读取蓝牙状态").performClick()
        composeRule.runOnIdle { assertEquals(listOf("permission"), events) }

        composeRule.runOnIdle {
            state = state.copy(
                permission = PermissionUiState(PermissionStatus.DENIED_DONT_ASK),
            )
        }
        composeRule.onNodeWithText("蓝牙权限已在系统设置中关闭").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("打开应用设置").performClick()
        composeRule.onNodeWithContentDescription("重新检查权限").performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("permission", "app-settings", "refresh"), events)
        }
    }

    @Test
    fun emptyStateExplainsSystemPairingAndHasNoFakeDevice() {
        val events = mutableListOf<String>()
        val state = LiltUiState(
            permission = PermissionUiState(PermissionStatus.GRANTED),
            bluetooth = BluetoothUiState(
                adapter = AdapterUiState(AdapterAvailability.PRESENT, AdapterPowerState.ON),
                devices = emptyList(),
                updatedAtMillis = 1_000L,
            ),
        )
        composeRule.setContent {
            LiltTheme {
                LiltApp(
                    state = state,
                    destination = MainDestination.DEVICE,
                    actions = recordingActions(events),
                    layoutOverride = LayoutOverride.COMPACT,
                )
            }
        }

        composeRule.onNodeWithText("还没有已绑定的音频设备").assertIsDisplayed()
        composeRule.onNodeWithText("打开系统蓝牙设置").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("打开系统蓝牙设置").performClick()
        composeRule.runOnIdle { assertEquals(listOf("bluetooth-settings"), events) }
        composeRule.onAllNodes(hasText("72%", substring = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("演示耳机", substring = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("ANC", substring = true) and hasClickAction()).assertCountEquals(0)
    }

    @Test
    fun realDeviceSelectionMediaKeysAndFeedbackUseOnlyReadableSystemFacts() {
        val events = mutableListOf<String>()
        val headphones = device(
            id = "renamed-device",
            name = "客厅改名后的耳机",
            a2dp = ProfileStatus.CONNECTED,
            hfp = ProfileStatus.CONNECTED,
        )
        val speaker = device(
            id = "speaker",
            name = "桌面音箱",
            a2dp = ProfileStatus.DISCONNECTED,
            hfp = ProfileStatus.DISCONNECTED,
        )
        var state by mutableStateOf(
            LiltUiState(
                permission = PermissionUiState(PermissionStatus.GRANTED),
                bluetooth = BluetoothUiState(
                    adapter = AdapterUiState(AdapterAvailability.PRESENT, AdapterPowerState.ON),
                    devices = listOf(headphones, speaker),
                    updatedAtMillis = 1_000L,
                ),
                selectedDeviceId = headphones.id,
            ),
        )
        var destination by mutableStateOf(MainDestination.DEVICE)
        composeRule.setContent {
            LiltTheme {
                LiltApp(
                    state = state,
                    destination = destination,
                    actions = recordingActions(events, onMedia = { command ->
                        state = state.copy(
                            mediaFeedback = MediaFeedback(
                                successful = true,
                                message = MediaCopy.message(command, successful = true),
                                sentAtMillis = 1_000L,
                            ),
                        )
                    }, onDestination = { destination = it }),
                    layoutOverride = LayoutOverride.COMPACT,
                )
            }
        }

        composeRule.onAllNodes(hasText("客厅改名后的耳机")).assertCountEquals(2)
        composeRule.onNodeWithText("A2DP + HFP 已连接").assertIsDisplayed()
        composeRule.onNodeWithText("已绑定").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("查看 桌面音箱").performClick()
        composeRule.runOnIdle { assertEquals(listOf("select:speaker"), events) }

        composeRule.onNodeWithText("媒体").performClick()
        composeRule.onNodeWithContentDescription("向系统媒体会话发送播放暂停").performClick()
        composeRule.onNodeWithContentDescription("向系统媒体会话发送下一首").performClick()
        composeRule.onNodeWithContentDescription("向系统媒体会话发送上一首").performClick()
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    "select:speaker",
                    "destination:MEDIA",
                    "media:PLAY_PAUSE",
                    "media:NEXT",
                    "media:PREVIOUS",
                ),
                events,
            )
        }
        composeRule.onNodeWithText(MediaCopy.message(MediaCommand.PREVIOUS, successful = true)).assertIsDisplayed()

        composeRule.onAllNodes(hasText("演示", substring = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("界面原型", substring = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("ANC", substring = true) and hasClickAction()).assertCountEquals(0)
        composeRule.onAllNodes(hasText("92%", substring = true)).assertCountEquals(0)
        composeRule.onNodeWithText("主动降噪", substring = true).assertIsDisplayed()
    }

    @Test
    fun routePageShowsSpeakerAndLegacyLimitsWithoutPretendingItIsAirPods() {
        val state = LiltUiState(
            permission = PermissionUiState(PermissionStatus.GRANTED),
            bluetooth = BluetoothUiState(
                adapter = AdapterUiState(AdapterAvailability.PRESENT, AdapterPowerState.ON),
                devices = emptyList(),
            ),
            routes = AudioRoutesUi(
                mediaMode = RouteQueryMode.CANDIDATES_ONLY,
                mediaEndpoints = listOf(AudioEndpointUi(2, "内置扬声器", "sdk_gphone64_arm64")),
                communicationMode = RouteQueryMode.EXACT,
                communicationEndpoints = listOf(AudioEndpointUi(1, "内置听筒")),
                updatedAtMillis = 1_000L,
            ),
        )
        composeRule.setContent {
            LiltTheme {
                LiltApp(
                    state = state,
                    destination = MainDestination.ROUTES,
                    actions = recordingActions(mutableListOf()),
                    layoutOverride = LayoutOverride.COMPACT,
                )
            }
        }

        composeRule.onNodeWithText("系统媒体路由").assertIsDisplayed()
        composeRule.onNodeWithText("内置扬声器").assertIsDisplayed()
        composeRule.onNodeWithText("sdk_gphone64_arm64").assertIsDisplayed()
        composeRule.onNodeWithText("通话 / 通信路由").assertIsDisplayed()
        composeRule.onNodeWithText("内置听筒").assertIsDisplayed()
        composeRule.onNodeWithText("Android 8–12 只提供输出设备候选", substring = true).assertIsDisplayed()
        composeRule.onAllNodes(hasText("AirPods")).assertCountEquals(0)
    }

    private fun recordingActions(
        events: MutableList<String>,
        onMedia: (MediaCommand) -> Unit = {},
        onDestination: (MainDestination) -> Unit = {},
    ) = LiltActions(
        onDestinationChange = {
            events += "destination:" + it.name
            onDestination(it)
        },
        onRequestPermission = { events += "permission" },
        onOpenAppSettings = { events += "app-settings" },
        onOpenBluetoothSettings = { events += "bluetooth-settings" },
        onRefresh = { events += "refresh" },
        onSelectDevice = { events += "select:" + it },
        onMediaCommand = {
            events += "media:" + it.name
            onMedia(it)
        },
    )

    private fun device(
        id: String,
        name: String,
        a2dp: ProfileStatus,
        hfp: ProfileStatus,
    ) = BondedAudioDeviceUi(
        id = id,
        name = name,
        bond = BondStatus.BONDED,
        a2dp = a2dp,
        hfp = hfp,
        hfpAudio = HfpAudioStatus.DISCONNECTED,
    )
}
