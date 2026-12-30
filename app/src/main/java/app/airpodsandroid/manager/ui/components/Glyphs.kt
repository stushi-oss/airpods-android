package app.airpodsandroid.manager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.airpodsandroid.manager.ui.theme.Acid
import app.airpodsandroid.manager.ui.theme.Ink

enum class ProtoIcon {
    DEVICE,
    LAB,
    BOUNDARY,
    PLAY,
    PAUSE,
    PREVIOUS,
    NEXT,
    CHECK,
    CLOSE,
    LOCK,
    INFO,
    CHEVRON,
    WAVE,
}

@Composable
fun ProtoGlyph(
    icon: ProtoIcon,
    modifier: Modifier = Modifier,
    tint: Color = Ink,
    contentDescription: String? = null,
) {
    val semantics = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier.clearAndSetSemantics {}
    }
    Canvas(modifier = semantics) {
        val unit = size.minDimension
        val stroke = unit * 0.085f
        val line = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            ProtoIcon.DEVICE -> {
                drawCircle(tint, radius = unit * 0.15f, center = Offset(unit * 0.34f, unit * 0.34f))
                drawLine(tint, Offset(unit * 0.38f, unit * 0.44f), Offset(unit * 0.32f, unit * 0.76f), stroke, StrokeCap.Round)
                drawCircle(tint, radius = unit * 0.15f, center = Offset(unit * 0.68f, unit * 0.34f))
                drawLine(tint, Offset(unit * 0.64f, unit * 0.44f), Offset(unit * 0.70f, unit * 0.76f), stroke, StrokeCap.Round)
            }
            ProtoIcon.LAB -> {
                val path = Path().apply {
                    moveTo(unit * 0.38f, unit * 0.18f)
                    lineTo(unit * 0.62f, unit * 0.18f)
                    moveTo(unit * 0.44f, unit * 0.18f)
                    lineTo(unit * 0.44f, unit * 0.42f)
                    lineTo(unit * 0.23f, unit * 0.76f)
                    quadraticBezierTo(unit * 0.2f, unit * 0.84f, unit * 0.29f, unit * 0.84f)
                    lineTo(unit * 0.71f, unit * 0.84f)
                    quadraticBezierTo(unit * 0.8f, unit * 0.84f, unit * 0.77f, unit * 0.76f)
                    lineTo(unit * 0.56f, unit * 0.42f)
                    lineTo(unit * 0.56f, unit * 0.18f)
                }
                drawPath(path, tint, style = line)
                drawLine(tint, Offset(unit * 0.35f, unit * 0.66f), Offset(unit * 0.65f, unit * 0.66f), stroke, StrokeCap.Round)
                drawCircle(tint, unit * 0.045f, Offset(unit * 0.48f, unit * 0.76f))
            }
            ProtoIcon.BOUNDARY -> {
                val path = Path().apply {
                    moveTo(unit * 0.5f, unit * 0.15f)
                    lineTo(unit * 0.79f, unit * 0.27f)
                    lineTo(unit * 0.76f, unit * 0.61f)
                    quadraticBezierTo(unit * 0.66f, unit * 0.78f, unit * 0.5f, unit * 0.87f)
                    quadraticBezierTo(unit * 0.34f, unit * 0.78f, unit * 0.24f, unit * 0.61f)
                    lineTo(unit * 0.21f, unit * 0.27f)
                    close()
                }
                drawPath(path, tint, style = line)
                drawLine(tint, Offset(unit * 0.36f, unit * 0.5f), Offset(unit * 0.64f, unit * 0.5f), stroke, StrokeCap.Round)
            }
            ProtoIcon.PLAY -> {
                val path = Path().apply {
                    moveTo(unit * 0.35f, unit * 0.22f)
                    lineTo(unit * 0.78f, unit * 0.5f)
                    lineTo(unit * 0.35f, unit * 0.78f)
                    close()
                }
                drawPath(path, tint)
            }
            ProtoIcon.PAUSE -> {
                drawRoundRect(tint, Offset(unit * 0.29f, unit * 0.22f), Size(unit * 0.15f, unit * 0.56f), CornerRadius(unit * 0.06f))
                drawRoundRect(tint, Offset(unit * 0.56f, unit * 0.22f), Size(unit * 0.15f, unit * 0.56f), CornerRadius(unit * 0.06f))
            }
            ProtoIcon.PREVIOUS, ProtoIcon.NEXT -> {
                val flip = icon == ProtoIcon.NEXT
                fun x(value: Float) = if (flip) 1f - value else value
                val path = Path().apply {
                    moveTo(unit * x(0.54f), unit * 0.26f)
                    lineTo(unit * x(0.22f), unit * 0.5f)
                    lineTo(unit * x(0.54f), unit * 0.74f)
                    close()
                }
                drawPath(path, tint)
                drawLine(tint, Offset(unit * x(0.17f), unit * 0.27f), Offset(unit * x(0.17f), unit * 0.73f), stroke, StrokeCap.Round)
            }
            ProtoIcon.CHECK -> {
                drawLine(tint, Offset(unit * 0.2f, unit * 0.52f), Offset(unit * 0.42f, unit * 0.72f), stroke, StrokeCap.Round)
                drawLine(tint, Offset(unit * 0.42f, unit * 0.72f), Offset(unit * 0.82f, unit * 0.3f), stroke, StrokeCap.Round)
            }
            ProtoIcon.CLOSE -> {
                drawLine(tint, Offset(unit * 0.25f, unit * 0.25f), Offset(unit * 0.75f, unit * 0.75f), stroke, StrokeCap.Round)
                drawLine(tint, Offset(unit * 0.75f, unit * 0.25f), Offset(unit * 0.25f, unit * 0.75f), stroke, StrokeCap.Round)
            }
            ProtoIcon.LOCK -> {
                drawRoundRect(tint, Offset(unit * 0.23f, unit * 0.43f), Size(unit * 0.54f, unit * 0.4f), CornerRadius(unit * 0.08f), style = line)
                drawArc(tint, 180f, 180f, false, Offset(unit * 0.33f, unit * 0.2f), Size(unit * 0.34f, unit * 0.46f), style = line)
                drawCircle(tint, unit * 0.05f, Offset(unit * 0.5f, unit * 0.63f))
            }
            ProtoIcon.INFO -> {
                drawCircle(tint, unit * 0.38f, Offset(unit * 0.5f, unit * 0.5f), style = line)
                drawCircle(tint, unit * 0.055f, Offset(unit * 0.5f, unit * 0.33f))
                drawLine(tint, Offset(unit * 0.5f, unit * 0.47f), Offset(unit * 0.5f, unit * 0.69f), stroke, StrokeCap.Round)
            }
            ProtoIcon.CHEVRON -> {
                drawLine(tint, Offset(unit * 0.28f, unit * 0.4f), Offset(unit * 0.5f, unit * 0.62f), stroke, StrokeCap.Round)
                drawLine(tint, Offset(unit * 0.5f, unit * 0.62f), Offset(unit * 0.72f, unit * 0.4f), stroke, StrokeCap.Round)
            }
            ProtoIcon.WAVE -> {
                drawCircle(tint, unit * 0.08f, Offset(unit * 0.5f, unit * 0.5f))
                drawArc(tint, -55f, 110f, false, Offset(unit * 0.23f, unit * 0.23f), Size(unit * 0.54f, unit * 0.54f), style = line)
                drawArc(tint, 125f, 110f, false, Offset(unit * 0.23f, unit * 0.23f), Size(unit * 0.54f, unit * 0.54f), style = line)
            }
        }
    }
}

@Composable
fun BrandMark(size: Dp = 42.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Ink, RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        ProtoGlyph(
            icon = ProtoIcon.WAVE,
            modifier = Modifier.size(size * 0.68f),
            tint = Acid,
        )
    }
}
