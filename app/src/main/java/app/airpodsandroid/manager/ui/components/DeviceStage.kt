package app.airpodsandroid.manager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.airpodsandroid.manager.ui.theme.Acid
import app.airpodsandroid.manager.ui.theme.Ink
import app.airpodsandroid.manager.ui.theme.Mint
import app.airpodsandroid.manager.ui.theme.Sky

enum class StageSize { COMPACT, EXPANDED, TABLETOP }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceStageCard(
    stageSize: StageSize,
    modifier: Modifier = Modifier,
) {
    val horizontal = when (stageSize) {
        StageSize.COMPACT -> 16.dp
        StageSize.EXPANDED -> 20.dp
        StageSize.TABLETOP -> 16.dp
    }
    val vertical = when (stageSize) {
        StageSize.COMPACT -> 12.dp
        StageSize.EXPANDED -> 20.dp
        StageSize.TABLETOP -> 9.dp
    }
    val visualHeight = when (stageSize) {
        StageSize.COMPACT -> 82.dp
        StageSize.EXPANDED -> 142.dp
        StageSize.TABLETOP -> 70.dp
    }
    val visualWidth = when (stageSize) {
        StageSize.COMPACT -> 100.dp
        StageSize.EXPANDED -> 140.dp
        StageSize.TABLETOP -> 220.dp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Ink)
            .padding(horizontal = horizontal, vertical = vertical),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "当前音频设备 · 模拟",
                color = Color.White.copy(alpha = 0.78f),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            DarkStatusPill("A2DP 已连接（模拟）", Acid)
        }
        Spacer(Modifier.height(if (stageSize == StageSize.TABLETOP) 3.dp else 9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "演示耳机 A",
                    color = Color.White,
                    style = when (stageSize) {
                        StageSize.EXPANDED -> MaterialTheme.typography.headlineMedium
                        else -> MaterialTheme.typography.titleLarge
                    },
                )
                Text(
                    text = if (stageSize == StageSize.COMPACT) {
                        "A2DP 立体声 · 模拟路由"
                    } else {
                        "A2DP 立体声 · 路由至演示耳机"
                    },
                    color = Mint,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (stageSize == StageSize.EXPANDED) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DarkStatusPill("附近广播：模拟可见", Sky)
                        DarkStatusPill("私有控制：未验证", Color(0xFFFFBA9F))
                    }
                }
            }
            HardwareConstellation(
                modifier = Modifier
                    .width(visualWidth)
                    .height(visualHeight),
            )
        }
        if (stageSize == StageSize.COMPACT) {
            Spacer(Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DarkStatusPill("附近广播：模拟可见", Sky)
                DarkStatusPill("私有控制：未验证", Color(0xFFFFBA9F))
            }
        }
        Spacer(Modifier.height(if (stageSize == StageSize.TABLETOP) 3.dp else 9.dp))
        SimulatedBatteryStrip(compact = stageSize != StageSize.EXPANDED)
    }
}

@Composable
private fun DarkStatusPill(text: String, accent: Color) {
    Row(
        modifier = Modifier
            .heightIn(min = 28.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Canvas(Modifier.size(7.dp)) { drawCircle(accent) }
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.92f),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun SimulatedBatteryStrip(compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(Color.White.copy(alpha = 0.075f))
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 6.dp else 9.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "模拟电量概览：左耳百分之七十二，充电盒百分之八十，右耳百分之六十八。数据仅用于原型演示。"
            },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BatteryReading("左耳", "72%", Mint, Modifier.weight(1f), compact)
        BatteryReading("充电盒", "80%", Acid, Modifier.weight(1f), compact)
        BatteryReading("右耳", "68%", Sky, Modifier.weight(1f), compact)
    }
}

@Composable
private fun BatteryReading(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier,
    compact: Boolean,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.size(width = 12.dp, height = 7.dp)) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset.Zero,
                    size = size.copy(width = size.width * 0.86f),
                    cornerRadius = CornerRadius(size.height * 0.3f),
                )
            }
            Text(
                text = value,
                color = Color.White,
                fontSize = if (compact) 15.sp else 18.sp,
                lineHeight = if (compact) 19.sp else 22.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.68f),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
fun HardwareConstellation(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier.clearAndSetSemantics {},
    ) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.47f)
        val aura = minOf(w, h)
        drawCircle(Mint.copy(alpha = 0.1f), aura * 0.39f, center)
        drawCircle(Sky.copy(alpha = 0.18f), aura * 0.29f, center, style = Stroke(1.5.dp.toPx()))
        drawArc(
            color = Acid.copy(alpha = 0.72f),
            startAngle = 205f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(center.x - aura * 0.39f, center.y - aura * 0.39f),
            size = Size(aura * 0.78f, aura * 0.78f),
            style = Stroke(aura * 0.025f, cap = StrokeCap.Round),
        )
        drawArc(
            color = Sky.copy(alpha = 0.5f),
            startAngle = 18f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(center.x - aura * 0.31f, center.y - aura * 0.31f),
            size = Size(aura * 0.62f, aura * 0.62f),
            style = Stroke(aura * 0.012f, cap = StrokeCap.Round),
        )
        val dash = PathEffect.dashPathEffect(floatArrayOf(aura * 0.035f, aura * 0.045f))
        val earY = h * 0.36f
        val leftEar = Offset(w * 0.24f, earY)
        val rightEar = Offset(w * 0.76f, earY)
        val caseCenter = Offset(w * 0.5f, h * 0.72f)
        drawLine(Mint.copy(alpha = 0.46f), leftEar + Offset(w * 0.07f, h * 0.02f), caseCenter - Offset(w * 0.11f, h * 0.08f), aura * 0.014f, StrokeCap.Round, dash)
        drawLine(Sky.copy(alpha = 0.5f), rightEar - Offset(w * 0.07f, -h * 0.02f), caseCenter + Offset(w * 0.11f, -h * 0.08f), aura * 0.014f, StrokeCap.Round, dash)

        val budWidth = aura * 0.19f
        val budHeight = aura * 0.34f
        drawRoundRect(Mint, Offset(leftEar.x - budWidth * 0.5f, leftEar.y - budHeight * 0.5f), Size(budWidth, budHeight * 0.55f), CornerRadius(budWidth * 0.5f))
        drawRoundRect(Mint.copy(alpha = 0.9f), Offset(leftEar.x - budWidth * 0.15f, leftEar.y), Size(budWidth * 0.3f, budHeight * 0.65f), CornerRadius(budWidth * 0.15f))
        drawRoundRect(Sky, Offset(rightEar.x - budWidth * 0.5f, rightEar.y - budHeight * 0.5f), Size(budWidth, budHeight * 0.55f), CornerRadius(budWidth * 0.5f))
        drawRoundRect(Sky.copy(alpha = 0.9f), Offset(rightEar.x - budWidth * 0.15f, rightEar.y), Size(budWidth * 0.3f, budHeight * 0.65f), CornerRadius(budWidth * 0.15f))

        val caseW = aura * 0.46f
        val caseH = aura * 0.31f
        drawRoundRect(
            color = Acid,
            topLeft = Offset(caseCenter.x - caseW * 0.5f, caseCenter.y - caseH * 0.5f),
            size = Size(caseW, caseH),
            cornerRadius = CornerRadius(caseH * 0.34f),
        )
        drawLine(
            color = Ink.copy(alpha = 0.46f),
            start = Offset(caseCenter.x - caseW * 0.28f, caseCenter.y - caseH * 0.05f),
            end = Offset(caseCenter.x + caseW * 0.28f, caseCenter.y - caseH * 0.05f),
            strokeWidth = aura * 0.025f,
            cap = StrokeCap.Round,
        )
        drawCircle(Ink.copy(alpha = 0.72f), aura * 0.023f, caseCenter + Offset(0f, caseH * 0.18f))
    }
}
