package app.airpodsandroid.manager.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import app.airpodsandroid.manager.PrototypeViewModel
import app.airpodsandroid.manager.R
import app.airpodsandroid.manager.model.FoldSnapshot
import app.airpodsandroid.manager.model.HingeBoundsPx
import app.airpodsandroid.manager.model.LayoutMode
import app.airpodsandroid.manager.model.LayoutSpec
import app.airpodsandroid.manager.model.MainDestination
import app.airpodsandroid.manager.model.PreviewOverride
import app.airpodsandroid.manager.model.PrototypeAction
import app.airpodsandroid.manager.model.PrototypeUiState
import app.airpodsandroid.manager.model.RealPosture
import app.airpodsandroid.manager.model.classifyFold
import app.airpodsandroid.manager.model.resolveLayout
import app.airpodsandroid.manager.ui.components.BrandMark
import app.airpodsandroid.manager.ui.components.DeviceStageCard
import app.airpodsandroid.manager.ui.components.ProtoGlyph
import app.airpodsandroid.manager.ui.components.ProtoIcon
import app.airpodsandroid.manager.ui.components.StageSize
import app.airpodsandroid.manager.ui.theme.Acid
import app.airpodsandroid.manager.ui.theme.AirpodsPrototypeTheme
import app.airpodsandroid.manager.ui.theme.Hairline
import app.airpodsandroid.manager.ui.theme.Ink
import app.airpodsandroid.manager.ui.theme.Muted
import app.airpodsandroid.manager.ui.theme.Paper
import app.airpodsandroid.manager.ui.theme.PaperDeep
import app.airpodsandroid.manager.ui.theme.SurfaceWarm
import app.airpodsandroid.manager.ui.theme.Terracotta
import app.airpodsandroid.manager.ui.theme.TerracottaInk
import kotlin.math.roundToInt

@Composable
fun PrototypeRoute(
    activity: ComponentActivity,
    viewModel: PrototypeViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val windowLayoutInfo by remember(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity)
    }.collectAsStateWithLifecycle(initialValue = null as WindowLayoutInfo?)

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

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Paper)) {
        val widthDp = maxWidth.value.toInt()
        val density = LocalDensity.current
        val resolved = resolveLayout(preview, posture, widthDp)
        val tabletopHinge = if (resolved.mode == LayoutMode.TABLETOP) {
            resolved.hinge ?: previewHinge(
                widthPx = constraints.maxWidth,
                heightPx = constraints.maxHeight,
                gapPx = with(density) { 24.dp.roundToPx() },
            )
        } else {
            null
        }
        PrototypeFrame(
            spec = resolved,
            preview = preview,
            hinge = tabletopHinge,
            state = state,
            destination = destination,
            onAction = viewModel::dispatch,
            onNavigate = viewModel::navigate,
            onPreviewChange = viewModel::setPreview,
        )
    }
}

private fun previewHinge(widthPx: Int, heightPx: Int, gapPx: Int): HingeBoundsPx {
    val top = (heightPx * 0.46f).roundToInt().coerceIn(0, (heightPx - gapPx).coerceAtLeast(0))
    return HingeBoundsPx(left = 0, top = top, right = widthPx, bottom = top + gapPx)
}

@Composable
private fun PrototypeFrame(
    spec: LayoutSpec,
    preview: PreviewOverride,
    hinge: HingeBoundsPx?,
    state: PrototypeUiState,
    destination: MainDestination,
    onAction: (PrototypeAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
    onPreviewChange: (PreviewOverride) -> Unit,
) {
    when (spec.mode) {
        LayoutMode.COMPACT, LayoutMode.EXPANDED -> StandardFrame(
            spec = spec,
            preview = preview,
            state = state,
            destination = destination,
            onAction = onAction,
            onNavigate = onNavigate,
            onPreviewChange = onPreviewChange,
        )
        LayoutMode.TABLETOP -> TabletopFrame(
            spec = spec,
            hinge = requireNotNull(hinge),
            preview = preview,
            state = state,
            destination = destination,
            onAction = onAction,
            onNavigate = onNavigate,
            onPreviewChange = onPreviewChange,
        )
    }
}

@Composable
private fun StandardFrame(
    spec: LayoutSpec,
    preview: PreviewOverride,
    state: PrototypeUiState,
    destination: MainDestination,
    onAction: (PrototypeAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
    onPreviewChange: (PreviewOverride) -> Unit,
) {
    val horizontal = if (spec.mode == LayoutMode.EXPANDED) 22.dp else 14.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        PrototypeHeader(
            spec = spec,
            preview = preview,
            onPreviewChange = onPreviewChange,
            horizontalPadding = horizontal,
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            DestinationContent(
                destination = destination,
                mode = spec.mode,
                state = state,
                onAction = onAction,
                onNavigate = onNavigate,
            )
        }
        BottomNavigation(
            selected = destination,
            onSelect = onNavigate,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TabletopFrame(
    spec: LayoutSpec,
    hinge: HingeBoundsPx,
    preview: PreviewOverride,
    state: PrototypeUiState,
    destination: MainDestination,
    onAction: (PrototypeAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
    onPreviewChange: (PreviewOverride) -> Unit,
) {
    val density = LocalDensity.current
    val topHeight = with(density) { hinge.top.coerceAtLeast(0).toDp() }
    val gapHeight = with(density) { (hinge.bottom - hinge.top).coerceAtLeast(0).toDp() }
    val horizontal = if (topHeight > 620.dp) 24.dp else 14.dp

    Column(modifier = Modifier.fillMaxSize().background(Paper)) {
        Box(modifier = Modifier.fillMaxWidth().height(topHeight)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                    .padding(horizontal = horizontal),
            ) {
                PrototypeHeader(
                    spec = spec,
                    preview = preview,
                    onPreviewChange = onPreviewChange,
                    horizontalPadding = 0.dp,
                    tableDense = true,
                )
                DeviceStageCard(StageSize.TABLETOP)
                Spacer(Modifier.height(4.dp))
            }
        }
        Spacer(Modifier.fillMaxWidth().height(gapHeight))
        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                TabletopControls(
                    destination = destination,
                    state = state,
                    onAction = onAction,
                    onNavigate = onNavigate,
                )
            }
            BottomNavigation(
                selected = destination,
                onSelect = onNavigate,
                modifier = Modifier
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
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val openLab = { onNavigate(MainDestination.LAB) }
    if (mode == LayoutMode.COMPACT) {
        when (destination) {
            MainDestination.DEVICE -> CompactDeviceScreen(state, onAction, openLab)
            MainDestination.LAB -> CompactLabScreen(state, onAction)
            MainDestination.BOUNDARY -> CompactBoundaryScreen()
        }
    } else {
        when (destination) {
            MainDestination.DEVICE -> ExpandedDeviceScreen(state, onAction, openLab)
            MainDestination.LAB -> ExpandedLabScreen(state, onAction)
            MainDestination.BOUNDARY -> ExpandedBoundaryScreen()
        }
    }
}

@Composable
private fun TabletopControls(
    destination: MainDestination,
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    when (destination) {
        MainDestination.DEVICE -> TabletopDeviceControls(
            state = state,
            onAction = onAction,
            onOpenLab = { onNavigate(MainDestination.LAB) },
        )
        MainDestination.LAB -> TabletopLabControls(state, onAction)
        MainDestination.BOUNDARY -> TabletopBoundaryControls()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrototypeHeader(
    spec: LayoutSpec,
    preview: PreviewOverride,
    onPreviewChange: (PreviewOverride) -> Unit,
    horizontalPadding: Dp,
    tableDense: Boolean = false,
) {
    val brandName = stringResource(R.string.brand_name)
    val brandAuxiliary = stringResource(R.string.brand_auxiliary)
    val brandSubtitle = stringResource(R.string.brand_subtitle)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(top = if (tableDense) 3.dp else 8.dp, bottom = if (tableDense) 5.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (tableDense) 5.dp else 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BrandMark(if (tableDense) 36.dp else 40.dp)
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
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(13.dp)
                            .background(Terracotta, CircleShape),
                    )
                    Text(
                        text = brandAuxiliary,
                        color = TerracottaInk,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp,
                    )
                }
                if (!tableDense) {
                    Text(
                        text = brandSubtitle,
                        color = Muted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            PreviewMenu(preview = preview, onPreviewChange = onPreviewChange)
        }
        PrototypeBanner(spec)
    }
}

@Composable
private fun PreviewMenu(
    preview: PreviewOverride,
    onPreviewChange: (PreviewOverride) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "切换形态预览，当前${preview.label}" },
            shape = RoundedCornerShape(16.dp),
            color = SurfaceWarm,
            contentColor = Ink,
            border = BorderStroke(1.dp, Hairline),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("形态", color = Ink, style = MaterialTheme.typography.labelLarge)
                ProtoGlyph(ProtoIcon.CHEVRON, Modifier.size(17.dp), tint = Ink)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PreviewOverride.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            if (option == preview) {
                                ProtoGlyph(ProtoIcon.CHECK, Modifier.size(18.dp), tint = Ink)
                            } else {
                                Spacer(Modifier.size(18.dp))
                            }
                            Text(option.label, color = Ink)
                        }
                    },
                    onClick = {
                        open = false
                        onPreviewChange(option)
                    },
                    modifier = Modifier.semantics {
                        stateDescription = if (option == preview) "当前预览" else "可用预览"
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrototypeBanner(spec: LayoutSpec) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "原型演示，待真机验证。${spec.label}"
            },
        shape = RoundedCornerShape(14.dp),
        color = Acid,
        contentColor = Ink,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Ink))
                Text(
                    text = "原型演示 · 待真机验证",
                    color = Ink,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Text(
                text = spec.label,
                color = Ink.copy(alpha = 0.78f),
                style = MaterialTheme.typography.labelMedium,
            )
        }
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
                MainDestination.DEVICE -> ProtoIcon.DEVICE
                MainDestination.LAB -> ProtoIcon.LAB
                MainDestination.BOUNDARY -> ProtoIcon.BOUNDARY
            }
            val shape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .background(if (isSelected) Ink else SurfaceWarm)
                    .border(if (isSelected) 1.5.dp else 1.dp, if (isSelected) Ink else Hairline, shape)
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
                Box(contentAlignment = Alignment.Center) {
                    ProtoGlyph(
                        icon = icon,
                        modifier = Modifier.size(24.dp),
                        tint = if (isSelected) Acid else Ink,
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(Acid),
                            contentAlignment = Alignment.Center,
                        ) {
                            ProtoGlyph(ProtoIcon.CHECK, Modifier.size(9.dp), tint = Ink)
                        }
                    }
                }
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

@Composable
private fun PrototypePreviewHost(
    preview: PreviewOverride,
    destination: MainDestination = MainDestination.DEVICE,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Paper)) {
        val density = LocalDensity.current
        val hinge = if (preview == PreviewOverride.TABLETOP) {
            previewHinge(
                widthPx = constraints.maxWidth,
                heightPx = constraints.maxHeight,
                gapPx = with(density) { 24.dp.roundToPx() },
            )
        } else {
            null
        }
        val spec = resolveLayout(
            preview = preview,
            posture = RealPosture.Flat,
            widthDp = maxWidth.value.toInt(),
        )
        PrototypeFrame(
            spec = spec,
            preview = preview,
            hinge = hinge,
            state = PrototypeUiState(),
            destination = destination,
            onAction = {},
            onNavigate = {},
            onPreviewChange = {},
        )
    }
}

@Preview(name = "窄直板 · 360×800dp", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun CompactPrototypePreview() {
    AirpodsPrototypeTheme {
        PrototypePreviewHost(PreviewOverride.COMPACT)
    }
}

@Preview(name = "展开内屏 · 800×640dp", widthDp = 800, heightDp = 640, showBackground = true)
@Composable
fun ExpandedPrototypePreview() {
    AirpodsPrototypeTheme {
        PrototypePreviewHost(PreviewOverride.EXPANDED)
    }
}

@Preview(name = "桌面形态预览 · 非真实转轴", widthDp = 800, heightDp = 640, showBackground = true)
@Composable
fun TabletopPrototypePreview() {
    AirpodsPrototypeTheme {
        PrototypePreviewHost(PreviewOverride.TABLETOP)
    }
}
