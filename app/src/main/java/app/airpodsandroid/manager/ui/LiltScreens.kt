package app.airpodsandroid.manager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.airpodsandroid.manager.model.AdapterAvailability
import app.airpodsandroid.manager.model.AdapterPowerState
import app.airpodsandroid.manager.model.AudioCopy
import app.airpodsandroid.manager.model.AudioEndpointUi
import app.airpodsandroid.manager.model.BluetoothStateCopy
import app.airpodsandroid.manager.model.BondStatus
import app.airpodsandroid.manager.model.BondedAudioDeviceUi
import app.airpodsandroid.manager.model.HfpAudioStatus
import app.airpodsandroid.manager.model.LayoutMode
import app.airpodsandroid.manager.model.LiltUiState
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.model.MediaFeedback
import app.airpodsandroid.manager.model.PermissionStatus
import app.airpodsandroid.manager.model.ProfileStatus
import app.airpodsandroid.manager.model.RouteQueryMode
import app.airpodsandroid.manager.ui.components.AudioEndpointRow
import app.airpodsandroid.manager.ui.components.InfoBanner
import app.airpodsandroid.manager.ui.components.LiltButton
import app.airpodsandroid.manager.ui.components.LiltCard
import app.airpodsandroid.manager.ui.components.LiltGlyph
import app.airpodsandroid.manager.ui.components.LiltIcon
import app.airpodsandroid.manager.ui.components.RoutingOrnament
import app.airpodsandroid.manager.ui.components.StatusPill
import app.airpodsandroid.manager.ui.theme.Acid
import app.airpodsandroid.manager.ui.theme.Coral
import app.airpodsandroid.manager.ui.theme.CoralWash
import app.airpodsandroid.manager.ui.theme.Hairline
import app.airpodsandroid.manager.ui.theme.Ink
import app.airpodsandroid.manager.ui.theme.InkSoft
import app.airpodsandroid.manager.ui.theme.Mint
import app.airpodsandroid.manager.ui.theme.Muted
import app.airpodsandroid.manager.ui.theme.PaperDeep
import app.airpodsandroid.manager.ui.theme.Sky
import app.airpodsandroid.manager.ui.theme.SurfaceWarm
import app.airpodsandroid.manager.ui.theme.Teal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val PagePadding = 16.dp

@Composable
fun DeviceDestination(mode: LayoutMode, state: LiltUiState, actions: LiltActions) {
    if (mode == LayoutMode.EXPANDED) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(0.46f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle("当前蓝牙")
                DevicePrimaryColumn(state, actions)
            }
            Column(
                modifier = Modifier.weight(0.54f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle("连接明细")
                DeviceSecondaryColumn(state, actions)
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PagePadding, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle("当前蓝牙")
            DevicePrimaryColumn(state, actions)
            DeviceSecondaryColumn(state, actions)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DevicePrimaryColumn(state: LiltUiState, actions: LiltActions) {
    when {
        state.permission.status == PermissionStatus.CHECKING -> LoadingCard("正在检查蓝牙权限…")
        state.permission.status != PermissionStatus.GRANTED -> PermissionCard(state, actions)
        state.bluetooth.adapter.availability == AdapterAvailability.LOADING ->
            LoadingCard("正在读取蓝牙适配器…")
        state.bluetooth.adapter.availability == AdapterAvailability.ABSENT -> NoAdapterCard()
        state.bluetooth.adapter.power != AdapterPowerState.ON -> BluetoothOffCard(state, actions)
        state.bluetooth.readError -> BluetoothReadErrorCard(actions)
        state.selectedDevice != null -> {
            if (state.bluetooth.devices.size > 1) DevicePickerCard(state, actions.onSelectDevice)
            SelectedDeviceCard(requireNotNull(state.selectedDevice))
        }
        else -> EmptyDevicesCard(actions)
    }
}

@Composable
private fun DeviceSecondaryColumn(state: LiltUiState, actions: LiltActions) {
    val device = state.selectedDevice
    if (state.bluetoothReady && device != null) {
        ConnectionDetailsCard(state, device, actions.onRefresh)
        InfoBanner(
            title = "状态之间有什么区别",
            body = "“已绑定”由系统保存配对；“A2DP/HFP 已连接”表示蓝牙 Profile 的连接状态。二者都不等同于系统当前正在把声音送往哪里。",
            background = Sky.copy(alpha = 0.55f),
        )
        PairingActionCard(actions.onOpenBluetoothSettings)
    }
    SupportScopeCard(compact = true)
}

@Composable
private fun PermissionCard(state: LiltUiState, actions: LiltActions) {
    val status = state.permission.status
    val title = when (status) {
        PermissionStatus.NEEDS_REQUEST -> "连接状态读取权限"
        PermissionStatus.DENIED_CAN_ASK -> "尚未允许读取蓝牙状态"
        PermissionStatus.DENIED_DONT_ASK -> "蓝牙权限已在系统设置中关闭"
        else -> "正在检查权限"
    }
    val body = when (status) {
        PermissionStatus.NEEDS_REQUEST -> if (state.permission.usesRuntimePermission) {
            "栖声需要“附近设备”权限来读取已绑定音频设备、A2DP/HFP 连接状态和蓝牙开关。只有点击下面的按钮后，系统才会显示授权询问。"
        } else {
            "Android 8–11 使用安装时授予的蓝牙权限读取已绑定音频设备。当前尚未取得该权限。"
        }
        PermissionStatus.DENIED_CAN_ASK -> "你刚才没有允许。可以再次请求，或到系统应用设置中手动允许。"
        PermissionStatus.DENIED_DONT_ASK -> "系统不再显示授权询问。请打开应用设置，在权限中允许“附近的设备”，返回后会自动重新读取。"
        else -> ""
    }
    LiltCard(
        background = if (status == PermissionStatus.DENIED_DONT_ASK) CoralWash.copy(alpha = 0.60f) else SurfaceWarm,
        borderColor = if (status == PermissionStatus.DENIED_DONT_ASK) Coral.copy(alpha = 0.45f) else Hairline,
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
                LiltGlyph(LiltIcon.DEVICE, Modifier.size(24.dp), tint = Acid)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = Ink, style = MaterialTheme.typography.headlineMedium)
                Text(body, color = InkSoft, style = MaterialTheme.typography.bodyLarge)
            }
        }
        InfoBanner(
            title = "只申请读取所需权限",
            body = "本应用不申请蓝牙扫描、位置或后台扫描权限，也不会搜索附近广播。系统蓝牙设置负责发现、配对和连接。",
            background = Mint.copy(alpha = 0.66f),
        )
        when (status) {
            PermissionStatus.NEEDS_REQUEST -> LiltButton(
                text = "允许读取蓝牙状态",
                onClick = actions.onRequestPermission,
                icon = LiltIcon.DEVICE,
            )
            PermissionStatus.DENIED_CAN_ASK -> {
                LiltButton("再次允许", actions.onRequestPermission)
                LiltButton("打开应用设置", actions.onOpenAppSettings, primary = false, icon = LiltIcon.SETTINGS)
            }
            PermissionStatus.DENIED_DONT_ASK -> {
                LiltButton("打开应用设置", actions.onOpenAppSettings, icon = LiltIcon.SETTINGS)
                LiltButton("重新检查权限", actions.onRefresh, primary = false, icon = LiltIcon.REFRESH)
            }
            else -> Unit
        }
    }
}

@Composable
private fun LoadingCard(text: String) {
    LiltCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiltGlyph(LiltIcon.REFRESH, Modifier.size(24.dp), tint = Teal)
            Text(text, color = Ink, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun NoAdapterCard() {
    LiltCard {
        Text("此手机没有蓝牙适配器", color = Ink, style = MaterialTheme.typography.headlineMedium)
        Text(
            "系统无法提供蓝牙开关、已绑定设备或 A2DP/HFP。媒体键按钮仍会发送给系统，音频页会显示现有的非蓝牙输出。",
            color = InkSoft,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun BluetoothOffCard(state: LiltUiState, actions: LiltActions) {
    val powerLabel = BluetoothStateCopy.adapterLabel(state.bluetooth.adapter)
    val title = when (state.bluetooth.adapter.power) {
        AdapterPowerState.OFF -> "蓝牙已关闭"
        AdapterPowerState.TURNING_ON -> "蓝牙正在打开"
        AdapterPowerState.TURNING_OFF -> "蓝牙正在关闭"
        else -> "暂时无法确认蓝牙状态"
    }
    val explanation = when (state.bluetooth.adapter.power) {
        AdapterPowerState.TURNING_ON -> "系统正在打开蓝牙，稍后会自动刷新。"
        AdapterPowerState.TURNING_OFF -> "系统正在关闭蓝牙；完成后会清除旧的 Profile 与设备状态。"
        AdapterPowerState.OFF -> "打开系统蓝牙设置并开启蓝牙。配对与连接都在系统界面完成，返回栖声后会重新读取状态。"
        else -> "系统没有返回明确的开关状态。请重新读取，或到系统蓝牙设置中确认。"
    }
    LiltCard(background = CoralWash.copy(alpha = 0.55f), borderColor = Coral.copy(alpha = 0.35f)) {
        StatusPill(powerLabel, background = CoralWash, foreground = Ink)
        Text(title, color = Ink, style = MaterialTheme.typography.headlineMedium)
        Text(explanation, color = InkSoft, style = MaterialTheme.typography.bodyLarge)
        LiltButton("打开系统蓝牙设置", actions.onOpenBluetoothSettings, icon = LiltIcon.SETTINGS)
        LiltButton("重新读取", actions.onRefresh, primary = false, icon = LiltIcon.REFRESH)
    }
}

@Composable
private fun BluetoothReadErrorCard(actions: LiltActions) {
    LiltCard(background = CoralWash.copy(alpha = 0.55f)) {
        Text("系统暂时无法读取蓝牙状态", color = Ink, style = MaterialTheme.typography.headlineMedium)
        Text("权限可能刚被撤销，或系统蓝牙服务正在重启。应用不会沿用旧设备并把它当作实时状态。", color = InkSoft)
        LiltButton("重新读取", actions.onRefresh, icon = LiltIcon.REFRESH)
    }
}

@Composable
private fun EmptyDevicesCard(actions: LiltActions) {
    LiltCard(background = Acid) {
        Text("还没有已绑定的音频设备", color = Ink, style = MaterialTheme.typography.headlineMedium)
        Text(
            "把 AirPods 放入充电盒并进入配对状态，然后打开系统蓝牙设置，在“可用设备”中选择它。Android 系统负责发现、配对和连接。",
            color = InkSoft,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "栖声不提供 Apple 一键配对，也不会绕过系统 UI。其他品牌已绑定的耳机、音箱同样会按音频设备类型读取。",
            color = InkSoft,
            style = MaterialTheme.typography.bodyMedium,
        )
        LiltButton("打开系统蓝牙设置", actions.onOpenBluetoothSettings, icon = LiltIcon.SETTINGS)
        LiltButton("已配对，重新读取", actions.onRefresh, primary = false, icon = LiltIcon.REFRESH)
    }
}

@Composable
private fun DevicePickerCard(state: LiltUiState, onSelect: (String) -> Unit) {
    LiltCard {
        Text("选择查看的设备", color = Ink, style = MaterialTheme.typography.titleLarge)
        Text("发现 " + state.bluetooth.devices.size + " 个已绑定音频设备", color = Muted, style = MaterialTheme.typography.bodyMedium)
        state.bluetooth.devices.forEach { device ->
            val selected = device.id == state.selectedDeviceId
            val shape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .background(if (selected) Mint else PaperDeep)
                    .border(if (selected) 2.dp else 1.dp, if (selected) Teal else Hairline, shape)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(device.id) })
                    .semantics(mergeDescendants = true) {
                        contentDescription = "查看 " + device.name
                        stateDescription = if (selected) "当前查看" else "未选择"
                    }
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                LiltGlyph(if (selected) LiltIcon.CHECK else LiltIcon.AUDIO, Modifier.size(20.dp), tint = Ink)
                Text(device.name, color = Ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(if (selected) "当前" else "查看", color = if (selected) Teal else Muted, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SelectedDeviceCard(device: BondedAudioDeviceUi) {
    val connected = device.a2dp == ProfileStatus.CONNECTED || device.hfp == ProfileStatus.CONNECTED
    val status = when {
        device.a2dp == ProfileStatus.CONNECTED && device.hfp == ProfileStatus.CONNECTED -> "A2DP + HFP 已连接"
        device.a2dp == ProfileStatus.CONNECTED -> "A2DP 已连接"
        device.hfp == ProfileStatus.CONNECTED -> "HFP 已连接"
        device.a2dp == ProfileStatus.CONNECTING || device.hfp == ProfileStatus.CONNECTING -> "正在连接"
        else -> "Profile 未连接"
    }
    LiltCard(background = Ink, borderColor = Ink) {
        Text("当前查看的音频设备", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(device.name, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                StatusPill(
                    text = status,
                    background = if (connected) Acid else Color.White.copy(alpha = 0.13f),
                    foreground = if (connected) Ink else Color.White,
                )
            }
            RoutingOrnament(Modifier.width(102.dp).height(74.dp))
        }
        Text(
            "这里只展示 Android 读取到的真实设备。名称来自系统；改名后仍按设备类型识别音频设备。",
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ConnectionDetailsCard(state: LiltUiState, device: BondedAudioDeviceUi, onRefresh: () -> Unit) {
    LiltCard {
        Text("连接明细", color = Ink, style = MaterialTheme.typography.titleLarge)
        DetailRow("绑定状态", BluetoothStateCopy.bondLabel(device.bond), positive = device.bond == BondStatus.BONDED)
        DetailRow("A2DP", BluetoothStateCopy.profileLabel(device.a2dp), positive = device.a2dp == ProfileStatus.CONNECTED)
        DetailRow("HFP 连接", BluetoothStateCopy.profileLabel(device.hfp), positive = device.hfp == ProfileStatus.CONNECTED)
        DetailRow("HFP 音频（SCO）", BluetoothStateCopy.hfpAudioLabel(device.hfpAudio), positive = device.hfpAudio == HfpAudioStatus.CONNECTED)
        DetailRow("蓝牙适配器", BluetoothStateCopy.adapterLabel(state.bluetooth.adapter), positive = state.bluetoothReady)
        DetailRow("最后更新", state.bluetooth.updatedAtMillis?.let(::formatTime) ?: "尚未读取", neutral = true)
        LiltButton("刷新设备状态", onRefresh, primary = false, icon = LiltIcon.REFRESH)
    }
}

@Composable
private fun DetailRow(label: String, value: String, positive: Boolean = false, neutral: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        LiltGlyph(
            icon = if (neutral) LiltIcon.INFO else if (positive) LiltIcon.CHECK else LiltIcon.CLOSE,
            modifier = Modifier.size(18.dp),
            tint = if (neutral) Muted else if (positive) Teal else Coral,
        )
        Text(label, color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, color = Ink, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
    }
}

@Composable
private fun PairingActionCard(onOpenSettings: () -> Unit) {
    LiltCard {
        Text("配对或连接下一副耳机", color = Ink, style = MaterialTheme.typography.titleLarge)
        Text(
            "让耳机进入系统可发现的配对状态，再打开蓝牙设置完成配对。已有 AirPods 也可在这里断开、重连或按系统提示重新配对。",
            color = InkSoft,
            style = MaterialTheme.typography.bodyMedium,
        )
        LiltButton("打开系统蓝牙设置", onOpenSettings, primary = false, icon = LiltIcon.SETTINGS)
    }
}

@Composable
fun RoutesDestination(mode: LayoutMode, state: LiltUiState, actions: LiltActions) {
    if (mode == LayoutMode.EXPANDED) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(0.5f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle("系统路由")
                MediaRouteCard(state)
                CommunicationRouteCard(state)
            }
            Column(
                modifier = Modifier.weight(0.5f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle("蓝牙连接")
                ProfileRouteCard(state, actions)
                RouteMeaningCard()
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PagePadding, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle("系统路由")
            MediaRouteCard(state)
            CommunicationRouteCard(state)
            SectionTitle("蓝牙连接")
            ProfileRouteCard(state, actions)
            RouteMeaningCard()
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MediaRouteCard(state: LiltUiState) {
    val routes = state.routes
    LiltCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Acid), contentAlignment = Alignment.Center) {
                LiltGlyph(LiltIcon.MEDIA, Modifier.size(22.dp), tint = Ink)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("系统媒体路由", color = Ink, style = MaterialTheme.typography.titleLarge)
                Text(AudioCopy.mediaQueryLabel(routes.mediaMode), color = Teal, style = MaterialTheme.typography.labelMedium)
            }
        }
        EndpointList(
            endpoints = routes.mediaEndpoints,
            emptyText = when (routes.mediaMode) {
                RouteQueryMode.LOADING -> "正在向系统查询…"
                RouteQueryMode.UNAVAILABLE -> "系统没有返回媒体输出设备。"
                else -> "当前没有可显示的输出设备。"
            },
        )
        if (routes.mediaMode == RouteQueryMode.CANDIDATES_ONLY) {
            Text(
                "Android 8–12 只提供输出设备候选，不能确认系统此刻选中的媒体路由。此列表不会被写成“正在使用”。",
                color = Muted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        routes.updatedAtMillis?.let {
            Text("最后更新 " + formatTime(it), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun CommunicationRouteCard(state: LiltUiState) {
    val routes = state.routes
    LiltCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Sky), contentAlignment = Alignment.Center) {
                LiltGlyph(LiltIcon.AUDIO, Modifier.size(22.dp), tint = Ink)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("通话 / 通信路由", color = Ink, style = MaterialTheme.typography.titleLarge)
                Text(AudioCopy.communicationQueryLabel(routes.communicationMode), color = Teal, style = MaterialTheme.typography.labelMedium)
            }
        }
        EndpointList(
            endpoints = routes.communicationEndpoints,
            emptyText = when (routes.communicationMode) {
                RouteQueryMode.LOADING -> "正在向系统查询…"
                RouteQueryMode.EXACT -> "系统当前未报告通信输出设备。"
                RouteQueryMode.CANDIDATES_ONLY -> "系统没有列出输出设备候选。"
                RouteQueryMode.UNAVAILABLE -> "无法查询当前通信设备。"
            },
        )
        if (routes.communicationMode == RouteQueryMode.CANDIDATES_ONLY) {
            Text(
                "Android 8–11 没有公开的当前通信路由查询；这些只是已连接的输出候选。",
                color = Muted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun EndpointList(endpoints: List<AudioEndpointUi>, emptyText: String) {
    if (endpoints.isEmpty()) {
        Text(emptyText, color = Muted, style = MaterialTheme.typography.bodyLarge)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            endpoints.forEach { AudioEndpointRow(it) }
        }
    }
}

@Composable
private fun ProfileRouteCard(state: LiltUiState, actions: LiltActions) {
    LiltCard {
        Text("蓝牙 Profile 状态", color = Ink, style = MaterialTheme.typography.titleLarge)
        when {
            state.permission.status != PermissionStatus.GRANTED -> {
                Text("读取 A2DP/HFP 需要蓝牙连接权限。系统媒体与通话路由仍可单独显示。", color = Muted)
                LiltButton("允许读取蓝牙状态", actions.onRequestPermission, icon = LiltIcon.DEVICE)
            }
            !state.bluetoothReady -> {
                Text(
                    if (state.bluetooth.adapter.availability == AdapterAvailability.ABSENT) "手机没有蓝牙适配器。" else "蓝牙未开启，无法读取 Profile。",
                    color = Muted,
                )
                if (state.bluetooth.adapter.availability != AdapterAvailability.ABSENT) {
                    LiltButton("打开系统蓝牙设置", actions.onOpenBluetoothSettings, primary = false, icon = LiltIcon.SETTINGS)
                }
            }
            state.selectedDevice == null -> Text("未发现已绑定的音频设备。", color = Muted)
            else -> {
                val device = requireNotNull(state.selectedDevice)
                Text(device.name, color = Ink, style = MaterialTheme.typography.titleMedium)
                DetailRow("A2DP Profile", BluetoothStateCopy.profileLabel(device.a2dp), positive = device.a2dp == ProfileStatus.CONNECTED)
                DetailRow("HFP Profile", BluetoothStateCopy.profileLabel(device.hfp), positive = device.hfp == ProfileStatus.CONNECTED)
                DetailRow("HFP SCO 音频", BluetoothStateCopy.hfpAudioLabel(device.hfpAudio), positive = device.hfpAudio == HfpAudioStatus.CONNECTED)
            }
        }
    }
}

@Composable
private fun RouteMeaningCard() {
    InfoBanner(
        title = "为什么三项分开显示",
        body = "Profile 已连接是蓝牙握手；系统媒体路由回答媒体声音会被送往哪类输出；通话路由由通信设备选择决定。应用无法仅凭这些信号证明耳机实际可闻。",
        background = Mint.copy(alpha = 0.70f),
    )
}

@Composable
fun MediaDestination(mode: LayoutMode, state: LiltUiState, actions: LiltActions) {
    if (mode == LayoutMode.EXPANDED) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(0.52f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle("系统媒体键")
                MediaControlsCard(state.mediaFeedback, actions.onMediaCommand)
            }
            Column(
                modifier = Modifier.weight(0.48f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle("能力范围")
                SupportScopeCard(compact = false)
                MediaControlNote()
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PagePadding, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle("系统媒体键")
            MediaControlsCard(state.mediaFeedback, actions.onMediaCommand)
            MediaControlNote()
            SupportScopeCard(compact = false)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MediaControlsCard(feedback: MediaFeedback?, onCommand: (MediaCommand) -> Unit) {
    LiltCard {
        Text("播放控制", color = Ink, style = MaterialTheme.typography.headlineMedium)
        Text(
            "按钮向 Android 当前系统媒体会话发送真实的媒体键 DOWN/UP 事件。栖声不读取或推断外部播放器的曲目、播放状态、进度和时长。",
            color = InkSoft,
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top,
        ) {
            MediaControlButton(
                command = MediaCommand.PREVIOUS,
                label = "上一首",
                icon = LiltIcon.PREVIOUS,
                description = "向系统媒体会话发送上一首",
                onClick = { onCommand(MediaCommand.PREVIOUS) },
            )
            MediaControlButton(
                command = MediaCommand.PLAY_PAUSE,
                label = "播放 / 暂停",
                icon = LiltIcon.PLAY_PAUSE,
                description = "向系统媒体会话发送播放暂停",
                onClick = { onCommand(MediaCommand.PLAY_PAUSE) },
                primary = true,
            )
            MediaControlButton(
                command = MediaCommand.NEXT,
                label = "下一首",
                icon = LiltIcon.NEXT,
                description = "向系统媒体会话发送下一首",
                onClick = { onCommand(MediaCommand.NEXT) },
            )
        }
        MediaFeedbackCard(feedback)
    }
}

@Composable
private fun MediaControlButton(
    command: MediaCommand,
    label: String,
    icon: LiltIcon,
    description: String,
    onClick: () -> Unit,
    primary: Boolean = false,
) {
    val buttonSize = if (primary) 68.dp else 58.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            onClick = onClick,
            modifier = Modifier.size(buttonSize).semantics { contentDescription = description },
            shape = CircleShape,
            color = if (primary) Ink else PaperDeep,
            contentColor = if (primary) Acid else Ink,
            border = if (primary) null else BorderStroke(1.dp, Hairline),
        ) {
            Box(contentAlignment = Alignment.Center) {
                LiltGlyph(icon, Modifier.size(buttonSize * 0.43f), tint = if (primary) Acid else Ink)
            }
        }
        Text(label, color = Ink, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MediaFeedbackCard(feedback: MediaFeedback?) {
    val successful = feedback?.successful == true
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                when {
                    feedback == null -> PaperDeep
                    successful -> Mint.copy(alpha = 0.75f)
                    else -> CoralWash
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                if (feedback != null) contentDescription = feedback.message
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LiltGlyph(
            icon = if (successful) LiltIcon.CHECK else LiltIcon.INFO,
            modifier = Modifier.size(19.dp),
            tint = if (feedback != null && !successful) Coral else Teal,
        )
        Text(
            text = feedback?.message ?: "操作后这里会显示系统调用反馈；它不代表外部播放器一定执行了播放或切歌。",
            color = Ink,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun MediaControlNote() {
    InfoBanner(
        title = "控制对象",
        body = "媒体键交给 Android 系统媒体会话分发，而不是直接写入 AirPods。是否响应取决于正在播放的应用、会话焦点和厂商播放器实现；没有活动会话时也可能没有可见效果。",
        background = Sky.copy(alpha = 0.55f),
    )
}

@Composable
private fun SupportScopeCard(compact: Boolean) {
    LiltCard {
        Text("支持范围", color = Ink, style = MaterialTheme.typography.titleLarge)
        ScopeLine(
            icon = LiltIcon.CHECK,
            color = Teal,
            title = "本版可读取与控制",
            body = "已绑定音频设备、绑定与 A2DP/HFP 状态、系统媒体/通信路由、真实系统媒体键。",
        )
        ScopeLine(
            icon = LiltIcon.INFO,
            color = Coral,
            title = "公开 API 尚不能提供",
            body = "精确电量、入耳与佩戴状态、主动降噪、通透、自适应和对话感知仍待验证或不可得。本版不显示这些控件。",
        )
        if (!compact) {
            ScopeLine(
                icon = LiltIcon.CLOSE,
                color = Muted,
                title = "不在本版范围",
                body = "查找、固件更新、空间音频与 Siri 没有可靠的普通安卓公开路径。",
            )
        }
    }
}

@Composable
private fun ScopeLine(icon: LiltIcon, color: Color, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(PaperDeep), contentAlignment = Alignment.Center) {
            LiltGlyph(icon, Modifier.size(16.dp), tint = color)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Ink, style = MaterialTheme.typography.labelLarge)
            Text(body, color = InkSoft, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(Acid))
        Text(text.uppercase(), color = Ink, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun TabletopSnapshotCard(state: LiltUiState) {
    val device = state.selectedDevice
    LiltCard(
        background = if (device != null) Ink else SurfaceWarm,
        borderColor = if (device != null) Ink else Hairline,
    ) {
        val title = when {
            state.permission.status != PermissionStatus.GRANTED -> "等待蓝牙读取权限"
            state.bluetooth.adapter.availability == AdapterAvailability.ABSENT -> "此设备没有蓝牙适配器"
            state.bluetooth.adapter.power != AdapterPowerState.ON -> "蓝牙已关闭"
            device == null -> "尚未发现已绑定的音频设备"
            else -> device.name
        }
        Text(
            text = if (device != null) "当前查看的音频设备" else "真实系统状态",
            color = if (device != null) Color.White.copy(alpha = 0.70f) else Teal,
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            text = title,
            color = if (device != null) Color.White else Ink,
            style = MaterialTheme.typography.titleLarge,
        )
        if (device != null) {
            Text(
                "A2DP：" + BluetoothStateCopy.profileLabel(device.a2dp) +
                    "  ·  HFP：" + BluetoothStateCopy.profileLabel(device.hfp),
                color = Mint,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun formatTime(millis: Long): String = DateTimeFormatter.ofPattern("HH:mm:ss")
    .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
