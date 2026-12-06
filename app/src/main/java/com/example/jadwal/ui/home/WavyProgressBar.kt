package com.example.jadwal.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.Motion
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Wavy progress indicator with 1 dp sampling, smoothstep end dampening,
 * clip-based active/remaining split, a 2 s phase loop, and a playhead dot.
 */
@Composable
fun WavyProgressBar(
    value: Float,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = Dimens.Size.wavyProgressHeight,
    amplitude: Dp = Dimens.Size.waveAmplitude,
    wavelength: Dp = Dimens.Size.waveWavelength,
    strokeWidth: Dp = Dimens.Size.waveStroke,
    trackStrokeWidth: Dp = Dimens.Size.waveTrackStroke,
    playheadRadius: Dp = Dimens.Size.wavePlayheadRadius,
    animate: Boolean = true,
) {
    val target = value.coerceIn(0f, 1f)
    val display by animateFloatAsState(
        targetValue = target,
        animationSpec = if (animate) {
            tween(durationMillis = Motion.progressFillMs, easing = Motion.easeInOutCubic)
        } else {
            snap()
        },
        label = "wavy-value",
    )

    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "wavy-phase")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = Motion.waveLoopMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavy-phase-value",
        )
        p
    } else {
        0f
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val step = 1.dp.toPx()
        val centerY = size.height / 2f
        val dampen = 12.dp.toPx()
        val amplitudePx = amplitude.toPx()
        val wavelengthPx = wavelength.toPx()
        val playheadPx = playheadRadius.toPx()
        val activeStroke = Stroke(
            width = strokeWidth.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val trackStroke = Stroke(
            width = trackStrokeWidth.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        fun waveYAt(xPos: Float): Float {
            val clamped = xPos.coerceIn(0f, size.width)
            val left = (clamped / dampen).coerceIn(0f, 1f)
            val right = ((size.width - clamped) / dampen).coerceIn(0f, 1f)
            val envelope = min(left, right)
            val smooth = envelope * envelope * (3 - 2 * envelope)
            return centerY + amplitudePx * smooth *
                sin(((2 * PI) / wavelengthPx).toFloat() * clamped - phase)
        }

        val path = Path()
        var started = false
        var x = 0f
        while (x <= size.width + step) {
            val clamped = x.coerceIn(0f, size.width)
            val y = waveYAt(clamped)
            if (!started) {
                path.moveTo(clamped, y)
                started = true
            } else {
                path.lineTo(clamped, y)
            }
            x += step
        }

        val fillWidth = size.width * display
        if (fillWidth < size.width) {
            clipRect(fillWidth, 0f, size.width, size.height) {
                drawPath(path, trackColor, style = trackStroke)
            }
        }
        if (fillWidth > 0f) {
            clipRect(0f, 0f, fillWidth, size.height) {
                drawPath(path, activeColor, style = activeStroke)
            }
        }
        val playheadX = fillWidth.coerceIn(playheadPx, (size.width - playheadPx).coerceAtLeast(playheadPx))
        val playheadY = waveYAt(playheadX)
        drawCircle(
            color = activeColor,
            radius = playheadPx,
            center = Offset(playheadX, playheadY),
        )
    }
}
