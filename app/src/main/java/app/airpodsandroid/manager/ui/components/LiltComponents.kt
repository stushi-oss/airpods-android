package app.airpodsandroid.manager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.airpodsandroid.manager.model.AudioEndpointUi
import app.airpodsandroid.manager.ui.theme.Acid
import app.airpodsandroid.manager.ui.theme.Hairline
import app.airpodsandroid.manager.ui.theme.Ink
import app.airpodsandroid.manager.ui.theme.Mint
import app.airpodsandroid.manager.ui.theme.Muted
import app.airpodsandroid.manager.ui.theme.PaperDeep
import app.airpodsandroid.manager.ui.theme.Sky
import app.airpodsandroid.manager.ui.theme.SurfaceWarm
import app.airpodsandroid.manager.ui.theme.Teal

val LiltCardShape = RoundedCornerShape(26.dp)

@Composable
fun LiltCard(
    modifier: Modifier = Modifier,
    background: Color = SurfaceWarm,
    borderColor: Color = Hairline,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(LiltCardShape)
            .background(background)
            .border(1.dp, borderColor, LiltCardShape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun LiltButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: LiltIcon? = null,
    primary: Boolean = true,
    contentDescription: String = text,
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 56.dp)
            .semantics { this.contentDescription = contentDescription },
        shape = shape,
        color = if (primary) Ink else PaperDeep,
        contentColor = if (primary) Acid else Ink,
        border = if (primary) null else BorderStroke(1.dp, Hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                LiltGlyph(icon, Modifier.size(20.dp), tint = if (primary) Acid else Ink)
                Box(Modifier.size(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = Mint,
    foreground: Color = Ink,
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        color = foreground,
        style = MaterialTheme.typography.labelSmall,
    )
}

@Composable
fun InfoBanner(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    background: Color = Mint.copy(alpha = 0.72f),
    icon: LiltIcon = LiltIcon.INFO,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .padding(horizontal = 13.dp, vertical = 11.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LiltGlyph(icon, Modifier.size(21.dp), tint = Teal)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Ink, style = MaterialTheme.typography.titleMedium)
            Text(body, color = app.airpodsandroid.manager.ui.theme.InkSoft, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun AudioEndpointRow(
    endpoint: AudioEndpointUi,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PaperDeep)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiltGlyph(LiltIcon.AUDIO, Modifier.size(24.dp), tint = if (endpoint.typeCode in setOf(7, 8, 26, 27, 30, 33)) Acid else Ink)
        Column(modifier = Modifier.weight(1f)) {
            Text(endpoint.typeLabel, color = Ink, style = MaterialTheme.typography.titleMedium)
            endpoint.name?.let { name ->
                Text(name, color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun RoutingOrnament(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.clearAndSetSemantics {}) {
        val center = Offset(size.width * 0.56f, size.height * 0.5f)
        val unit = size.minDimension
        drawCircle(Sky.copy(alpha = 0.22f), unit * 0.43f, center)
        drawCircle(Ink.copy(alpha = 0.16f), unit * 0.32f, center, style = Stroke(unit * 0.045f))
        drawArc(
            Mint.copy(alpha = 0.92f),
            -92f,
            128f,
            false,
            Offset(center.x - unit * 0.43f, center.y - unit * 0.43f),
            Size(unit * 0.86f, unit * 0.86f),
            style = Stroke(unit * 0.055f, cap = StrokeCap.Round),
        )
        drawCircle(Acid, unit * 0.10f, center)
        drawCircle(Ink, unit * 0.035f, center)
        drawCircle(Sky, unit * 0.045f, Offset(center.x - unit * 0.31f, center.y + unit * 0.13f))
        drawCircle(Mint, unit * 0.035f, Offset(center.x + unit * 0.28f, center.y - unit * 0.22f))
    }
}
