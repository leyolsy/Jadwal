package com.example.jadwal.ui.edit

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.example.jadwal.ui.theme.Dimens

/**
 * The source's `DashedBorderPainter` as a modifier: dash 4, gap 3, stroke 1,
 * radius 8 (sketch §3.5). The stroke is inset so the full 1 dp stays visible.
 */
fun Modifier.dashedBorder(
    color: Color,
    dash: Dp = Dimens.Grid.dashLength,
    gap: Dp = Dimens.Grid.dashGap,
    stroke: Dp = Dimens.Stroke.thin,
    radius: Dp = Dimens.Radius.badge,
): Modifier = drawBehind {
    val strokePx = stroke.toPx()
    val inset = strokePx / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius((radius.toPx() - inset).coerceAtLeast(0f)),
        style = Stroke(
            width = strokePx,
            pathEffect = PathEffect.dashPathEffect(
                intervals = floatArrayOf(dash.toPx(), gap.toPx()),
            ),
        ),
    )
}
