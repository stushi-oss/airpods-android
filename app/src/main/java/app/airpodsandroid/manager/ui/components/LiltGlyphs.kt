package app.airpodsandroid.manager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.airpodsandroid.manager.R
import app.airpodsandroid.manager.ui.theme.Ink
import app.airpodsandroid.manager.ui.theme.Terracotta

enum class LiltIcon {
    DEVICE,
    AUDIO,
    MEDIA,
    PREVIOUS,
    NEXT,
    PLAY_PAUSE,
    CHECK,
    CLOSE,
    INFO,
    REFRESH,
    SETTINGS,
}

@Composable
fun LiltGlyph(
    icon: LiltIcon,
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
        val strokeWidth = unit * 0.085f
        val line = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            LiltIcon.DEVICE -> {
                drawCircle(tint, radius = unit * 0.14f, center = Offset(unit * 0.34f, unit * 0.34f))
                drawLine(tint, Offset(unit * 0.38f, unit * 0.44f), Offset(unit * 0.32f, unit * 0.76f), strokeWidth, StrokeCap.Round)
                drawCircle(tint, radius = unit * 0.14f, center = Offset(unit * 0.68f, unit * 0.34f))
                drawLine(tint, Offset(unit * 0.64f, unit * 0.44f), Offset(unit * 0.70f, unit * 0.76f), strokeWidth, StrokeCap.Round)
            }
            LiltIcon.AUDIO -> {
                val left = Path().apply {
                    moveTo(unit * 0.42f, unit * 0.22f)
                    cubicTo(unit * 0.18f, unit * 0.22f, unit * 0.17f, unit * 0.56f, unit * 0.37f, unit * 0.56f)
                    lineTo(unit * 0.42f, unit * 0.56f)
                    close()
                }
                val right = Path().apply {
                    moveTo(unit * 0.58f, unit * 0.22f)
                    cubicTo(unit * 0.82f, unit * 0.22f, unit * 0.83f, unit * 0.56f, unit * 0.63f, unit * 0.56f)
                    lineTo(unit * 0.58f, unit * 0.56f)
                    close()
                }
                drawPath(left, tint)
                drawPath(right, tint)
                drawLine(tint, Offset(unit * 0.42f, unit * 0.48f), Offset(unit * 0.39f, unit * 0.80f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(unit * 0.58f, unit * 0.48f), Offset(unit * 0.61f, unit * 0.80f), strokeWidth, StrokeCap.Round)
            }
            LiltIcon.MEDIA -> {
                drawCircle(tint, radius = unit * 0.31f, center = Offset(unit * 0.5f, unit * 0.5f), style = line)
                val play = Path().apply {
                    moveTo(unit * 0.42f, unit * 0.34f)
                    lineTo(unit * 0.66f, unit * 0.5f)
                    lineTo(unit * 0.42f, unit * 0.66f)
                    close()
                }
                drawPath(play, tint)
            }
            LiltIcon.PLAY_PAUSE -> {
                val play = Path().apply {
                    moveTo(unit * 0.22f, unit * 0.22f)
                    lineTo(unit * 0.48f, unit * 0.5f)
                    lineTo(unit * 0.22f, unit * 0.78f)
                    close()
                }
                drawPath(play, tint)
                drawRoundRect(tint, Offset(unit * 0.58f, unit * 0.25f), Size(unit * 0.10f, unit * 0.50f), CornerRadius(unit * 0.03f))
                drawRoundRect(tint, Offset(unit * 0.76f, unit * 0.25f), Size(unit * 0.10f, unit * 0.50f), CornerRadius(unit * 0.03f))
            }
            LiltIcon.PREVIOUS, LiltIcon.NEXT -> {
                val flip = icon == LiltIcon.NEXT
                fun x(value: Float) = if (flip) 1f - value else value
                val path = Path().apply {
                    moveTo(unit * x(0.54f), unit * 0.26f)
                    lineTo(unit * x(0.22f), unit * 0.5f)
                    lineTo(unit * x(0.54f), unit * 0.74f)
                    close()
                }
                drawPath(path, tint)
                drawLine(tint, Offset(unit * x(0.17f), unit * 0.27f), Offset(unit * x(0.17f), unit * 0.73f), strokeWidth, StrokeCap.Round)
            }
            LiltIcon.CHECK -> {
                drawLine(tint, Offset(unit * 0.2f, unit * 0.52f), Offset(unit * 0.42f, unit * 0.72f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(unit * 0.42f, unit * 0.72f), Offset(unit * 0.82f, unit * 0.3f), strokeWidth, StrokeCap.Round)
            }
            LiltIcon.CLOSE -> {
                drawLine(tint, Offset(unit * 0.25f, unit * 0.25f), Offset(unit * 0.75f, unit * 0.75f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(unit * 0.75f, unit * 0.25f), Offset(unit * 0.25f, unit * 0.75f), strokeWidth, StrokeCap.Round)
            }
            LiltIcon.INFO -> {
                drawCircle(tint, radius = unit * 0.36f, center = Offset(unit * 0.5f, unit * 0.5f), style = line)
                drawCircle(tint, radius = unit * 0.052f, center = Offset(unit * 0.5f, unit * 0.33f))
                drawLine(tint, Offset(unit * 0.5f, unit * 0.48f), Offset(unit * 0.5f, unit * 0.69f), strokeWidth, StrokeCap.Round)
            }
            LiltIcon.REFRESH -> {
                drawArc(tint, -70f, 270f, false, Offset(unit * 0.2f, unit * 0.2f), Size(unit * 0.6f, unit * 0.6f), style = line)
                val arrow = Path().apply {
                    moveTo(unit * 0.16f, unit * 0.30f)
                    lineTo(unit * 0.43f, unit * 0.25f)
                    lineTo(unit * 0.29f, unit * 0.48f)
                    close()
                }
                drawPath(arrow, tint)
            }
            LiltIcon.SETTINGS -> {
                drawCircle(tint, radius = unit * 0.16f, center = Offset(unit * 0.5f, unit * 0.5f), style = line)
                drawCircle(tint, radius = unit * 0.31f, center = Offset(unit * 0.5f, unit * 0.5f), style = Stroke(strokeWidth * 1.5f))
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val dx = kotlin.math.cos(angle).toFloat() * unit * 0.36f
                    val dy = kotlin.math.sin(angle).toFloat() * unit * 0.36f
                    drawLine(
                        tint,
                        Offset(unit * 0.5f + dx, unit * 0.5f + dy),
                        Offset(unit * 0.5f + dx * 1.20f, unit * 0.5f + dy * 1.20f),
                        strokeWidth * 1.25f,
                        StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
fun BrandMark(size: Dp = 42.dp) {
    val shape = RoundedCornerShape(size * 0.225f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Terracotta),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
