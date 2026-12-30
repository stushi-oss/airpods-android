package app.airpodsandroid.manager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.airpodsandroid.manager.model.DemoNotice
import app.airpodsandroid.manager.model.MainDestination
import app.airpodsandroid.manager.model.PrototypeAction
import app.airpodsandroid.manager.model.PrototypeUiState
import app.airpodsandroid.manager.model.SoundMode
import app.airpodsandroid.manager.model.formatDuration
import app.airpodsandroid.manager.ui.components.DeviceStageCard
import app.airpodsandroid.manager.ui.components.ProtoGlyph
import app.airpodsandroid.manager.ui.components.ProtoIcon
import app.airpodsandroid.manager.ui.components.StageSize
import app.airpodsandroid.manager.ui.theme.Acid
import app.airpodsandroid.manager.ui.theme.Coral
import app.airpodsandroid.manager.ui.theme.CoralWash
import app.airpodsandroid.manager.ui.theme.Hairline
import app.airpodsandroid.manager.ui.theme.Ink
import app.airpodsandroid.manager.ui.theme.InkSoft
import app.airpodsandroid.manager.ui.theme.Mint
import app.airpodsandroid.manager.ui.theme.Muted
import app.airpodsandroid.manager.ui.theme.Paper
import app.airpodsandroid.manager.ui.theme.PaperDeep
import app.airpodsandroid.manager.ui.theme.SurfaceWarm
import app.airpodsandroid.manager.ui.theme.Teal

private val PagePadding = 16.dp
private val CardShape = RoundedCornerShape(28.dp)

@Composable
fun CompactDeviceScreen(
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
    onOpenLab: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PagePadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DeviceStageCard(StageSize.COMPACT)
        PlayerCard(state, onAction, dense = true)
        LabShortcutCard(onOpenLab)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun ExpandedDeviceScreen(
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
    onOpenLab: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(0.46f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionKicker("01", "设备与双耳")
            DeviceStageCard(StageSize.EXPANDED)
        }
        Column(
            modifier = Modifier.weight(0.54f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionKicker("02", "当前媒体")
            PlayerCard(state, onAction)
            LabShortcutCard(onOpenLab)
        }
    }
}

@Composable
fun TabletopDeviceControls(
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
    onOpenLab: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.weight(1f)) {
                PlayerCard(state, onAction, dense = true)
            }
            LabShortcutCard(onOpenLab, Modifier.weight(0.42f).heightIn(min = 148.dp), dense = true)
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
fun CompactLabScreen(
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PagePadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LabGuardrailCard()
        SoundModeCard(state.soundMode, onAction)
        InEarCard(state, onAction)
        ConversationLockedCard()
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun ExpandedLabScreen(
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(0.5f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionKicker("LAB", "听音模式 · 仅演示")
            LabGuardrailCard()
            SoundModeCard(state.soundMode, onAction)
        }
        Column(
            modifier = Modifier.weight(0.5f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionKicker("LAB", "入耳与输入 · 仅演示")
            InEarCard(state, onAction)
            ConversationLockedCard()
        }
    }
}

@Composable
fun TabletopLabControls(
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LabGuardrailCard(dense = true)
        SoundModeCard(state.soundMode, onAction, dense = true)
        InEarCard(state, onAction, dense = true)
        ConversationLockedCard()
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
fun CompactBoundaryScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PagePadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BoundaryIntro()
        StandardTierCard()
        ExperimentalTierCard()
        NotBuiltTierCard()
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun ExpandedBoundaryScreen() {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(0.46f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BoundaryIntro()
            StandardTierCard()
        }
        Column(
            modifier = Modifier.weight(0.54f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ExperimentalTierCard()
            NotBuiltTierCard()
        }
    }
}

@Composable
fun TabletopBoundaryControls() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoundaryIntro()
        StandardTierCard()
        ExperimentalTierCard()
        NotBuiltTierCard()
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun SectionKicker(index: String, title: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Ink),
            contentAlignment = Alignment.Center,
        ) {
            Text(index, color = Acid, style = MaterialTheme.typography.labelSmall)
        }
        Text(title.uppercase(), color = Ink, style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerCard(
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SurfaceWarm)
            .border(1.dp, Hairline, CardShape)
            .padding(horizontal = if (dense) 14.dp else 16.dp, vertical = if (dense) 12.dp else 15.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Column(modifier = Modifier.weight(1f).widthIn(min = 150.dp)) {
                Text(
                    text = "播放状态 · 演示",
                    color = Teal,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = state.currentTrack.title,
                    color = Ink,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = state.currentTrack.artist,
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            PlaybackStatusPill(state.isPlaying)
        }
        Slider(
            value = state.positionSeconds.toFloat(),
            onValueChange = { onAction(PrototypeAction.Seek(it.toInt())) },
            valueRange = 0f..state.durationSeconds.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = "演示播放进度"
                    stateDescription = "${formatDuration(state.positionSeconds)}，共${formatDuration(state.durationSeconds)}"
                },
            colors = SliderDefaults.colors(
                thumbColor = Ink,
                activeTrackColor = Teal,
                inactiveTrackColor = PaperDeep,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatDuration(state.positionSeconds), color = Muted, style = MaterialTheme.typography.labelMedium)
            Text(formatDuration(state.durationSeconds), color = Muted, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(if (dense) 4.dp else 7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerControlButton(
                icon = ProtoIcon.PREVIOUS,
                description = "上一首演示曲目",
                onClick = { onAction(PrototypeAction.PreviousTrack) },
            )
            Spacer(Modifier.width(if (dense) 12.dp else 20.dp))
            PlayerControlButton(
                icon = if (state.isPlaying) ProtoIcon.PAUSE else ProtoIcon.PLAY,
                description = if (state.isPlaying) "暂停演示播放" else "播放演示音频",
                onClick = { onAction(PrototypeAction.TogglePlayback) },
                primary = true,
                buttonSize = if (dense) 54.dp else 58.dp,
            )
            Spacer(Modifier.width(if (dense) 12.dp else 20.dp))
            PlayerControlButton(
                icon = ProtoIcon.NEXT,
                description = "下一首演示曲目",
                onClick = { onAction(PrototypeAction.NextTrack) },
            )
        }
    }
}

@Composable
private fun PlaybackStatusPill(isPlaying: Boolean) {
    Row(
        modifier = Modifier
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(50))
            .background(if (isPlaying) Mint else PaperDeep)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        ProtoGlyph(
            icon = if (isPlaying) ProtoIcon.PLAY else ProtoIcon.PAUSE,
            modifier = Modifier.size(12.dp),
            tint = Ink,
        )
        Text(
            text = if (isPlaying) "演示播放中" else "演示已暂停",
            color = Ink,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun PlayerControlButton(
    icon: ProtoIcon,
    description: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    buttonSize: androidx.compose.ui.unit.Dp = 52.dp,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(buttonSize)
            .semantics { contentDescription = description },
        shape = CircleShape,
        color = if (primary) Ink else PaperDeep,
        contentColor = if (primary) Acid else Ink,
        border = if (primary) null else BorderStroke(1.dp, Hairline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            ProtoGlyph(icon, Modifier.size(buttonSize * 0.47f), tint = if (primary) Acid else Ink)
        }
    }
}

@Composable
private fun LabShortcutCard(
    onOpenLab: () -> Unit,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
) {
    val description = "打开实验能力演示。模式与入耳行为只改变原型数据，不会写入真实耳机。"
    Surface(
        onClick = onOpenLab,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description },
        shape = CardShape,
        color = Acid,
        contentColor = Ink,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (dense) 12.dp else 16.dp, vertical = if (dense) 10.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (dense) 8.dp else 12.dp),
        ) {
            Box(
                modifier = Modifier.size(if (dense) 34.dp else 38.dp).clip(CircleShape).background(Ink),
                contentAlignment = Alignment.Center,
            ) {
                ProtoGlyph(ProtoIcon.LAB, Modifier.size(22.dp), tint = Acid)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("实验能力", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "仅演示",
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Ink)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        color = Acid,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Text(
                    "听音模式与入耳行为 · 待真机验证",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                )
            }
            if (!dense) {
                ProtoGlyph(ProtoIcon.CHEVRON, Modifier.size(20.dp).rotate(-90f), tint = Ink)
            }
        }
    }
}

@Composable
private fun LabGuardrailCard(dense: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CoralWash)
            .border(1.dp, Coral.copy(alpha = 0.42f), CardShape)
            .padding(horizontal = 15.dp, vertical = if (dense) 10.dp else 14.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape).background(Coral),
            contentAlignment = Alignment.Center,
        ) {
            ProtoGlyph(ProtoIcon.LAB, Modifier.size(20.dp), tint = Color.White)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("实验能力 · 仅演示", color = Ink, style = MaterialTheme.typography.titleMedium)
            Text(
                "本页只修改模拟状态，不连接或写入真实耳机。真机路径可能依赖私有协议、root、型号与固件，尚无真机实证。",
                color = InkSoft,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SoundModeCard(
    selected: SoundMode,
    onAction: (PrototypeAction) -> Unit,
    dense: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SurfaceWarm)
            .border(1.dp, Hairline, CardShape)
            .padding(horizontal = if (dense) 12.dp else 15.dp, vertical = if (dense) 10.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (dense) 7.dp else 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("听音模式（演示）", color = Ink, style = MaterialTheme.typography.titleMedium)
                Text("当前：${selected.label} · 仅模拟选择", color = Teal, style = MaterialTheme.typography.bodyMedium)
            }
            Tag("待真机验证", CoralWash, Ink)
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            SoundMode.entries.forEach { mode ->
                ModeOption(
                    mode = mode,
                    selected = mode == selected,
                    onClick = { onAction(PrototypeAction.SelectSoundMode(mode)) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    dense = dense,
                )
            }
        }
    }
}

@Composable
private fun ModeOption(
    mode: SoundMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    dense: Boolean,
) {
    val shape = RoundedCornerShape(19.dp)
    Column(
        modifier = modifier
            .heightIn(min = if (dense) 72.dp else 86.dp)
            .clip(shape)
            .background(if (selected) Mint else PaperDeep)
            .border(if (selected) 2.dp else 1.dp, if (selected) Teal else Hairline, shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .semantics { stateDescription = if (selected) "已选择" else "未选择" }
            .padding(horizontal = 5.dp, vertical = if (dense) 7.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        SelectionMark(selected)
        Text(
            text = mode.label,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            color = Ink,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = if (selected) "已选" else "可切换",
            color = if (selected) Teal else Muted,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun SelectionMark(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) Ink else Color.Transparent)
            .border(1.5.dp, if (selected) Ink else Muted, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            ProtoGlyph(ProtoIcon.CHECK, Modifier.size(15.dp), tint = Acid)
        }
    }
}

@Composable
private fun InEarCard(
    state: PrototypeUiState,
    onAction: (PrototypeAction) -> Unit,
    dense: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SurfaceWarm)
            .border(1.dp, Hairline, CardShape)
            .padding(horizontal = if (dense) 13.dp else 15.dp, vertical = if (dense) 11.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (dense) 7.dp else 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("入耳自动暂停", color = Ink, style = MaterialTheme.typography.titleMedium)
                Text("模拟摘下与戴回，不读取真实传感器", color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
            Tag("实验 · 演示", Acid, Ink)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(PaperDeep)
                .toggleable(
                    value = state.inEarAutoPause,
                    role = Role.Switch,
                    onValueChange = { onAction(PrototypeAction.ToggleInEarAutoPause) },
                )
                .semantics {
                    contentDescription = "入耳自动暂停演示开关"
                    stateDescription = if (state.inEarAutoPause) "已开启" else "已关闭"
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("摘下时暂停演示曲目", color = Ink, style = MaterialTheme.typography.labelLarge)
                Text(
                    if (state.inEarAutoPause) "演示开关：已开启" else "演示开关：已关闭",
                    color = Muted,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            ToggleVisual(state.inEarAutoPause)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("当前佩戴状态（模拟）", color = Muted, style = MaterialTheme.typography.labelMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProtoGlyph(
                        icon = if (state.isWorn) ProtoIcon.CHECK else ProtoIcon.CLOSE,
                        modifier = Modifier.size(16.dp),
                        tint = if (state.isWorn) Teal else Coral,
                    )
                    Text(
                        if (state.isWorn) "双耳入耳" else "已摘下",
                        color = Ink,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Surface(
                onClick = { onAction(PrototypeAction.ToggleWorn) },
                modifier = Modifier.heightIn(min = 52.dp),
                shape = RoundedCornerShape(18.dp),
                color = Ink,
                contentColor = Acid,
            ) {
                Text(
                    text = if (state.isWorn) "模拟摘下耳塞" else "模拟戴回耳塞",
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        val notice = noticeText(state)
        if (notice != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Mint.copy(alpha = 0.68f))
                    .padding(horizontal = 11.dp, vertical = 9.dp)
                    .semantics { contentDescription = notice },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProtoGlyph(ProtoIcon.INFO, Modifier.size(18.dp), tint = Teal)
                Text(notice, color = Ink, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun noticeText(state: PrototypeUiState): String? = when (state.notice) {
    DemoNotice.NONE -> null
    DemoNotice.EAR_REMOVED_AUTO_PAUSED -> "模拟摘下已触发自动暂停；演示曲目现在暂停。"
    DemoNotice.EAR_REMOVED_STILL_PLAYING -> "模拟耳塞已摘下；自动暂停关闭，演示曲目保持播放。"
    DemoNotice.EAR_REWEARED -> "模拟耳塞已戴回；原型不自动恢复播放，请手动继续。"
    DemoNotice.AUTO_PAUSE_UPDATED -> if (state.inEarAutoPause) {
        "入耳自动暂停演示已开启；不会读取真实耳机传感器。"
    } else {
        "入耳自动暂停演示已关闭；摘耳行为仍只是模拟。"
    }
}

@Composable
private fun ToggleVisual(checked: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            if (checked) "开" else "关",
            color = Ink,
            style = MaterialTheme.typography.labelLarge,
        )
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 30.dp)
                .clip(RoundedCornerShape(50))
                .background(if (checked) Teal else Muted.copy(alpha = 0.45f))
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                ProtoGlyph(
                    icon = if (checked) ProtoIcon.CHECK else ProtoIcon.CLOSE,
                    modifier = Modifier.size(13.dp),
                    tint = Ink,
                )
            }
        }
    }
}

@Composable
private fun ConversationLockedCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(PaperDeep)
            .border(1.dp, Hairline, CardShape)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape).background(Ink),
            contentAlignment = Alignment.Center,
        ) {
            ProtoGlyph(ProtoIcon.LOCK, Modifier.size(19.dp), tint = Acid)
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("对话感知", color = Ink, style = MaterialTheme.typography.titleMedium)
                Tag("暂不开放", SurfaceWarm, Muted)
            }
            Text(
                "目前只有私有协议逆向证据。本原型不提供可操作开关，避免把模型能力表当成安卓已可用。",
                color = InkSoft,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun BoundaryIntro() {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("能力分级依据已完成研究", color = Teal, style = MaterialTheme.typography.labelMedium)
        Text("哪些能做，哪些先不做", color = Ink, style = MaterialTheme.typography.headlineMedium)
        Text(
            "本页只说明边界，不提供查找、固件升级、空间音频渲染等成功控件。",
            color = Muted,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun StandardTierCard() {
    TierCard(
        tag = "基础层 · 研究支持",
        tagColor = Mint,
        title = "标准蓝牙与媒体",
        footer = "研究结论：存在公开安卓路径。原型状态：仅展示并模拟交互，尚未接真实蓝牙。",
        accent = Teal,
        icon = ProtoIcon.DEVICE,
        items = listOf(
            "系统配对引导" to "使用系统蓝牙流程，不模拟 Apple 一键配对",
            "A2DP / HFP 与音频路由" to "由系统蓝牙栈和 AudioManager 管理",
            "播放 / 暂停 / 切歌" to "通过 MediaSession 与系统媒体键",
        ),
    )
}

@Composable
private fun ExperimentalTierCard() {
    TierCard(
        tag = "实验层 · 待真机验证",
        tagColor = CoralWash,
        title = "电量、入耳与听音模式",
        footer = "原型只在实验页模拟。真机开放前必须逐型号、固件和 Android build 留有实证。",
        accent = Coral,
        icon = ProtoIcon.LAB,
        items = listOf(
            "电量与入耳" to "BLE 粗读或 AACP；广播可能缺失、过期或认错设备",
            "降噪 / 通透 / 自适应" to "依赖私有 AACP，普通 APK 常被蓝牙栈阻挡",
            "对话感知" to "仅逆向实现证据，本原型保持不可操作",
        ),
    )
}

@Composable
private fun NotBuiltTierCard() {
    TierCard(
        tag = "暂不建设 · 未开放",
        tagColor = PaperDeep,
        title = "没有可靠安卓路径",
        footer = "这些项目只列说明，不展示可以假装成功的开关或更新按钮。",
        accent = Muted,
        icon = ProtoIcon.LOCK,
        items = listOf(
            "查找" to "Find My 依赖 Apple 账户与网络；无可靠公开安卓路径",
            "固件更新" to "未发现可交付的普通安卓安全更新链路",
            "空间音频渲染" to "收到头动数据不等于安卓 HRTF 声场闭环",
            "Siri / 原生语音播报" to "Apple 对非 Apple 设备的承诺只有听与说",
        ),
        locked = true,
    )
}

@Composable
private fun TierCard(
    tag: String,
    tagColor: Color,
    title: String,
    footer: String,
    accent: Color,
    icon: ProtoIcon,
    items: List<Pair<String, String>>,
    locked: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SurfaceWarm)
            .border(1.dp, Hairline, CardShape)
            .padding(horizontal = 15.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(accent),
                contentAlignment = Alignment.Center,
            ) {
                ProtoGlyph(icon, Modifier.size(21.dp), tint = if (accent == Mint) Ink else Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Ink, style = MaterialTheme.typography.titleLarge)
                Tag(tag, tagColor, Ink)
            }
        }
        items.forEach { (name, detail) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(accent),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, color = Ink, style = MaterialTheme.typography.labelLarge)
                    Text(detail, color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        HorizontalDivider(color = Hairline)
        Text(
            footer,
            color = InkSoft,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (locked) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun Tag(text: String, background: Color, foreground: Color) {
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = foreground,
        style = MaterialTheme.typography.labelSmall,
    )
}
