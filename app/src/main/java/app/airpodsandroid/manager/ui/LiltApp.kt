package app.airpodsandroid.manager.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import app.airpodsandroid.manager.LiltViewModel
import app.airpodsandroid.manager.R
import app.airpodsandroid.manager.model.AdapterAvailability
import app.airpodsandroid.manager.model.AdapterPowerState
import app.airpodsandroid.manager.model.AudioRoutesUi
import app.airpodsandroid.manager.model.BluetoothUiState
import app.airpodsandroid.manager.model.FoldSnapshot
import app.airpodsandroid.manager.model.HingeBoundsPx
import app.airpodsandroid.manager.model.LayoutMode
import app.airpodsandroid.manager.model.LayoutOverride
import app.airpodsandroid.manager.model.LayoutSpec
import app.airpodsandroid.manager.model.LiltUiState
import app.airpodsandroid.manager.model.MainDestination
import app.airpodsandroid.manager.model.MediaCommand
import app.airpodsandroid.manager.model.PermissionStatus
import app.airpodsandroid.manager.model.RealPosture
import app.airpodsandroid.manager.model.classifyFold
import app.airpodsandroid.manager.model.resolveLayout
import app.airpodsandroid.manager.ui.components.BrandMark
import app.airpodsandroid.manager.ui.components.LiltGlyph
import app.airpodsandroid.manager.ui.components.LiltIcon
import app.airpodsandroid.manager.ui.theme.Acid
import app.airpodsandroid.manager.ui.theme.Hairline
import app.airpodsandroid.manager.ui.theme.Ink
import app.airpodsandroid.manager.ui.theme.Muted
import app.airpodsandroid.manager.ui.theme.Paper
import app.airpodsandroid.manager.ui.theme.SurfaceWarm
import app.airpodsandroid.manager.ui.theme.Terracotta
import app.airpodsandroid.manager.ui.theme.TerracottaInk
import app.airpodsandroid.manager.ui.theme.LiltTheme
import kotlin.math.roundToInt

data class LiltActions(
    val onDestinationChange: (MainDestination) -> Unit,
    val onRequestPermission: () -> Unit,
    val onOpenAppSettings: () -> Unit,
    val onOpenBluetoothSettings: () -> Unit,
    val onRefresh: () -> Unit,
    val onSelectDevice: (String) -> Unit,
    val onMediaCommand: (MediaCommand) -> Unit,
)

@Composable
fun LiltRoute(
    activity: ComponentActivity,
    viewModel: LiltViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val layoutOverride by viewModel.layoutOverride.collectAsStateWithLifecycle()
    val windowLayoutInfo by remember(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity)
    }.collectAsStateWithLifecycle(initialValue = null as WindowLayoutInfo?)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionResult(activity, granted)
    }
    val actions = LiltActions(
        onDestinationChange = viewModel::navigate,
        onRequestPermission = { permissionLauncher.launch(viewModel.requiredPermission) },
        onOpenAppSettings = viewModel::openAppSettings,
        onOpenBluetoothSettings = viewModel::openBluetoothSettings,
        onRefresh = viewModel::refresh,
        onSelectDevice = viewModel::selectDevice,
        onMediaCommand = viewModel::dispatchMedia,
    )
    val foldSnapshot = remember(windowLayoutInfo) {
        windowLayoutInfo?.displayFeatures.orEmpty()
            .filterIsInstance<FoldingFeature>()
            .firstOrNull()
            ?.let { feature ->
                FoldSnapshot(
                    isSeparating = feature.isSeparating,
                    isHalfOpened = feature.state == FoldingFeature.State.HALF_OPENED,
                    isHorizontal = feature.orientation == FoldingFeature.Orientation.HORIZONTAL,
                    bounds = HingeBoundsPx(
                        left = feature.bounds.left,
                        top = feature.bounds.top,
                        right = feature.bounds.right,
                        bottom = feature.bounds.bottom,
                    ),
                )
            }
    }
    val posture = remember(foldSnapshot) { classifyFold(foldSnapshot) }
    LiltApp(
        state = state,
        destination = destination,
        actions = actions,
        layoutOverride = layoutOverride,
        posture = posture,
    )
}

@Composable
fun LiltApp(
    state: LiltUiState,
    destination: MainDestination,
    actions: LiltActions,
    layoutOverride: LayoutOverride = LayoutOverride.AUTO,
    posture: RealPosture = RealPosture.Flat,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Paper)) {
        val density = LocalDensity.current
        val resolved = resolveLayout(layoutOverride, posture, maxWidth.value.toInt())
        val tabletopHinge = if (resolved.mode == LayoutMode.TABLETOP) {
            resolved.hinge ?: syntheticHinge(
                widthPx = constraints.maxWidth,
                heightPx = constraints.maxHeight,
                gapPx = with(density) { 24.dp.roundToPx() },
            )
        } else {
            null
        }
        LiltFrame(
            spec = resolved,
            hinge = tabletopHinge,
            state = state,
            destination = destination,
            actions = actions,
        )
    }
}

private fun syntheticHinge(widthPx: Int, heightPx: Int, gapPx: Int): HingeBoundsPx {
    val top = (heightPx * 0.43f).roundToInt().coerceIn(0, (heightPx - gapPx).coerceAtLeast(0))
    return HingeBoundsPx(left = 0, top = top, right = widthPx, bottom = top + gapPx)
}

@Composable
private fun LiltFrame(
    spec: LayoutSpec,
    hinge: HingeBoundsPx?,
    state: LiltUiState,
    destination: MainDestination,
    actions: LiltActions,
) {
    when (spec.mode) {
        LayoutMode.COMPACT, LayoutMode.EXPANDED -> StandardFrame(spec.mode, state, destination, actions)
        LayoutMode.TABLETOP -> TabletopFrame(requireNotNull(hinge), state, destination, actions)
    }
}

@Composable
private fun StandardFrame(
    mode: LayoutMode,
    state: LiltUiState,
    destination: MainDestination,
    actions: LiltActions,
) {
    val horizontal = if (mode == LayoutMode.EXPANDED) 22.dp else 14.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LiltHeader(state, horizontal)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            DestinationContent(destination, mode, state, actions)
        }
        BottomNavigation(destination, actions.onDestinationChange, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TabletopFrame(
    hinge: HingeBoundsPx,
    state: LiltUiState,
    destination: MainDestination,
    actions: LiltActions,
) {
    val density = LocalDensity.current
    val topHeight = with(density) { hinge.top.coerceAtLeast(0).toDp() }
    val gapHeight = with(density) { (hinge.bottom - hinge.top).coerceAtLeast(0).toDp() }
    val horizontal = if (topHeight > 620.dp) 24.dp else 14.dp
    Column(modifier = Modifier.fillMaxSize().background(Paper)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(topHeight)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                .padding(horizontal = horizontal, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiltHeader(state, 0.dp, dense = true)
            TabletopSnapshotCard(state)
        }
        Spacer(Modifier.fillMaxWidth().height(gapHeight))
        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                DestinationContent(destination, LayoutMode.TABLETOP, state, actions)
            }
            BottomNavigation(
                destination,
                actions.onDestinationChange,
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
            )
        }
    }
}

@Composable
private fun DestinationContent(
    destination: MainDestination,
    mode: LayoutMode,
    state: LiltUiState,
    actions: LiltActions,
) {
    when (destination) {
        MainDestination.DEVICE -> DeviceDestination(mode, state, actions)
        MainDestination.ROUTES -> RoutesDestination(mode, state, actions)
        MainDestination.MEDIA -> MediaDestination(mode, state, actions)
    }
}

@Composable
private fun LiltHeader(
    state: LiltUiState,
    horizontalPadding: Dp,
    dense: Boolean = false,
) {
    val brandName = stringResource(R.string.brand_name)
    val brandAuxiliary = stringResource(R.string.brand_auxiliary)
    val brandSubtitle = stringResource(R.string.brand_subtitle)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(top = if (dense) 3.dp else 8.dp, bottom = if (dense) 5.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BrandMark(if (dense) 36.dp else 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = brandName,
                    color = Ink,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Box(Modifier.width(1.dp).height(13.dp).background(Terracotta, CircleShape))
                Text(
                    text = brandAuxiliary,
                    color = TerracottaInk,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                )
            }
            if (!dense) {
                Text(text = brandSubtitle, color = Muted, style = MaterialTheme.typography.labelMedium)
            }
        }
        HeaderStatusPill(state)
    }
}

@Composable
private fun HeaderStatusPill(state: LiltUiState) {
    val text = when {
        state.permission.status == PermissionStatus.CHECKING -> "检查权限"
        state.permission.status != PermissionStatus.GRANTED -> "需要权限"
        state.bluetooth.adapter.availability == AdapterAvailability.ABSENT -> "无蓝牙"
        state.bluetooth.adapter.power == AdapterPowerState.ON -> "蓝牙已开启"
        state.bluetooth.adapter.power == AdapterPowerState.OFF -> "蓝牙已关闭"
        state.bluetooth.adapter.power == AdapterPowerState.TURNING_ON -> "正在打开蓝牙"
        state.bluetooth.adapter.power == AdapterPowerState.TURNING_OFF -> "正在关闭蓝牙"
        state.bluetooth.adapter.power == AdapterPowerState.UNKNOWN -> "蓝牙状态未知"
        else -> "读取中"
    }
    val ready = state.bluetoothReady
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(50))
            .background(SurfaceWarm)
            .border(1.dp, if (ready) Acid else Hairline, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (ready) Ink else Terracotta),
        )
        Text(text, color = Ink, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun BottomNavigation(
    selected: MainDestination,
    onSelect: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(SurfaceWarm)
            .border(width = 1.dp, color = Hairline)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainDestination.entries.forEach { destination ->
            val isSelected = destination == selected
            val icon = when (destination) {
                MainDestination.DEVICE -> LiltIcon.DEVICE
                MainDestination.ROUTES -> LiltIcon.AUDIO
                MainDestination.MEDIA -> LiltIcon.MEDIA
            }
            val shape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .background(if (isSelected) Ink else SurfaceWarm)
                    .border(BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) Ink else Hairline), shape)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onSelect(destination) },
                    )
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (isSelected) "已选择" else "未选择"
                    }
                    .padding(horizontal = 5.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiltGlyph(icon, Modifier.size(23.dp), tint = if (isSelected) Acid else Ink)
                Spacer(Modifier.size(6.dp))
                Text(
                    text = destination.label,
                    color = if (isSelected) Acid else Ink,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Preview(name = "窄屏 · 空状态", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun CompactEmptyPreview() {
    LiltTheme {
        LiltApp(
            state = LiltUiState(
                permission = app.airpodsandroid.manager.model.PermissionUiState(PermissionStatus.GRANTED),
                bluetooth = BluetoothUiState(),
                routes = AudioRoutesUi(),
            ),
            destination = MainDestination.DEVICE,
            actions = previewActions(),
            layoutOverride = LayoutOverride.COMPACT,
        )
    }
}

private fun previewActions() = LiltActions({}, {}, {}, {}, {}, {}, {})
