package com.example.jadwal.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.Period
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.Motion
import com.example.jadwal.ui.theme.jadwalColors
import java.time.LocalTime

@Composable
fun PeriodCard(
    period: Period,
    now: LocalTime,
    modifier: Modifier = Modifier,
    showStatus: Boolean = true,
    isVeryNext: Boolean = false,
    isManuallyFinished: Boolean = false,
    onToggleFinished: (() -> Unit)? = null,
) {
    val animations = Motion.animationsEnabled()
    val status = when {
        !showStatus -> PeriodStatus.Upcoming
        isManuallyFinished -> PeriodStatus.Finished
        else -> period.statusAt(now)
    }

    var pressing by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressing && animations) Motion.pressScale else 1f,
        animationSpec = tween(Motion.pressMs, easing = Motion.easeOutCubic),
        label = "period-press",
    )

    val content: @Composable () -> Unit = {
        when (status) {
            PeriodStatus.Active -> ActiveCard(period, now, animations, onToggleFinished)
            PeriodStatus.Finished -> FinishedCard(
                period = period,
                onToggleFinished = onToggleFinished,
            )
            PeriodStatus.Upcoming -> UpcomingCard(
                period = period,
                veryNext = isVeryNext,
                now = now,
                onToggleFinished = onToggleFinished,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressing = true
                        tryAwaitRelease()
                        pressing = false
                    },
                )
            }
            .semantics {
                contentDescription = "Period ${period.periodNumber}, ${period.subject}, " +
                    "${period.classroom}, ${period.start.format()} to ${period.end.format()}"
            },
    ) {
        content()
    }
}

@Composable
private fun UpcomingCard(
    period: Period,
    veryNext: Boolean,
    now: LocalTime,
    onToggleFinished: (() -> Unit)?,
) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    val countdown = period.minutesUntilStart(now)
    CardShell(
        color = scheme.surfaceContainerLow,
        border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
    ) {
        CardContent(
            period = period,
            badgeContainerColor = scheme.surfaceContainerHigh,
            badgeTextColor = colors.textPrimary,
            subjectColor = colors.textPrimary,
            locationIconColor = colors.textSecondary,
            classroomTextColor = colors.textPrimary,
            timeColor = colors.textSecondary,
            checkBorderColor = colors.borderSubtle,
            badge = if (veryNext && countdown != null && countdown > 0) {
                { CountdownBadge(countdown) }
            } else {
                null
            },
            strikethrough = false,
            onToggleFinished = onToggleFinished,
        )
    }
}

@Composable
private fun ActiveCard(
    period: Period,
    now: LocalTime,
    animations: Boolean,
    onToggleFinished: (() -> Unit)?,
) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    val progress = period.progressAt(now)
    val remaining = period.minutesRemaining(now)
    val shape = RoundedCornerShape(Dimens.Radius.scheduleCard)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh, shape)
            .border(BorderStroke(Dimens.Stroke.regular, colors.action), shape),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = Dimens.Size.cardPaddingH,
                vertical = Dimens.Size.cardPaddingV,
            ),
        ) {
            CardContent(
                period = period,
                badgeContainerColor = scheme.primaryContainer,
                badgeTextColor = scheme.onPrimaryContainer,
                subjectColor = colors.textPrimary,
                locationIconColor = colors.action,
                classroomTextColor = colors.textPrimary,
                timeColor = colors.textSecondary,
                checkBorderColor = colors.borderMuted,
                badge = { OngoingBadge(animations) },
                strikethrough = false,
                onToggleFinished = onToggleFinished,
            )
            if (progress != null) {
                Spacer(modifier = Modifier.height(Dimens.Space.base))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space.md),
                ) {
                    WavyProgressBar(
                        value = progress,
                        activeColor = colors.action,
                        trackColor = colors.borderSubtle,
                        amplitude = Dimens.Size.waveAmplitude,
                        animate = animations,
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                contentDescription =
                                    "Period progress ${(progress * 100).toInt()} percent"
                            },
                    )
                    if (remaining != null) {
                        Text(
                            text = "${formatMinutes(remaining)} left",
                            style = JadwalType.monoSm,
                            color = colors.action,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (animations) {
            EdgeLight(color = colors.action)
        }
    }
}

@Composable
private fun FinishedCard(period: Period, onToggleFinished: (() -> Unit)?) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.alpha(0.75f)) {
        CardShell(
            color = scheme.surfaceContainerLow,
            border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle.copy(alpha = 0.65f)),
        ) {
            CardContent(
                period = period,
                badgeContainerColor = colors.surfaceContainerHighest,
                badgeTextColor = colors.borderMuted,
                subjectColor = colors.borderMuted,
                locationIconColor = colors.borderMuted,
                classroomTextColor = colors.borderMuted,
                timeColor = colors.borderMuted,
                checkBorderColor = colors.borderSubtle,
                badge = { DoneChip(onToggleFinished) },
                strikethrough = true,
            )
        }
    }
}

@Composable
private fun CardShell(
    color: Color,
    border: BorderStroke?,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(Dimens.Radius.scheduleCard)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color, shape)
            .then(
                if (border != null) Modifier.border(border, shape) else Modifier,
            )
            .padding(
                horizontal = Dimens.Size.cardPaddingH,
                vertical = Dimens.Size.cardPaddingV,
            ),
    ) {
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardContent(
    period: Period,
    badgeContainerColor: Color,
    badgeTextColor: Color,
    subjectColor: Color,
    locationIconColor: Color,
    classroomTextColor: Color,
    timeColor: Color,
    checkBorderColor: Color,
    badge: (@Composable () -> Unit)?,
    strikethrough: Boolean,
    onToggleFinished: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space.md),
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.iconWell40)
                .background(badgeContainerColor, RoundedCornerShape(Dimens.Radius.card)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = period.periodNumber.toString(),
                style = JadwalType.headlineNumeral,
                color = badgeTextColor,
                maxLines = 1,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = period.subject,
                    style = JadwalType.headlineSm.copy(
                        textDecoration = if (strikethrough) TextDecoration.LineThrough else null,
                    ),
                    color = subjectColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (badge != null || (!strikethrough && onToggleFinished != null)) {
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
                    ) {
                        badge?.invoke()
                        if (!strikethrough && onToggleFinished != null) {
                            MarkFinishedButton(
                                borderColor = checkBorderColor,
                                onToggleFinished = onToggleFinished,
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            scheme.surfaceContainer,
                            RoundedCornerShape(Dimens.Radius.chip),
                        )
                        .padding(
                            horizontal = Dimens.Size.classroomChipPadH,
                            vertical = Dimens.Size.classroomChipPadV,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = locationIconColor,
                        modifier = Modifier.size(Dimens.Icon.sm),
                    )
                    Text(
                        text = period.classroom,
                        style = JadwalType.labelMd,
                        color = classroomTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${period.start.format()} \u2013 ${period.end.format()}",
                    style = JadwalType.bodyMd,
                    color = timeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
    }
}

@Composable
private fun CountdownBadge(minutes: Int) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .background(scheme.secondaryContainer, CircleShape)
            .padding(horizontal = Dimens.Space.md, vertical = Dimens.Space.xs),
    ) {
        Text(
            text = "in ${formatMinutes(minutes)}",
            style = JadwalType.monoSm,
            color = scheme.onSecondaryContainer,
            maxLines = 1,
        )
    }
}

@Composable
private fun OngoingBadge(animations: Boolean) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = Modifier
            .semantics { contentDescription = "Ongoing" }
            .background(colors.action, CircleShape)
            .padding(
                horizontal = Dimens.Space.md,
                vertical = Dimens.Size.badgePadVSmall,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Size.tinyDot),
    ) {
        if (animations) BreathingDot(colors.onAction) else StaticDot(colors.onAction)
        Text(
            text = "now",
            style = JadwalType.labelMd,
            color = colors.onAction,
            maxLines = 1,
        )
    }
}

@Composable
private fun DoneChip(onToggleFinished: (() -> Unit)?) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .background(scheme.surfaceContainer, CircleShape)
            .border(BorderStroke(Dimens.Stroke.thin, colors.borderSubtle), CircleShape)
            .then(
                if (onToggleFinished != null) {
                    Modifier
                        .semantics {
                            contentDescription = "Done. Tap to mark as unfinished"
                            role = Role.Button
                            onClick {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleFinished()
                                true
                            }
                        }
                        .pointerInput(onToggleFinished) {
                            detectTapGestures { onToggleFinished() }
                        }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = Dimens.Space.smPlus, vertical = Dimens.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(Dimens.Icon.smPlus),
        )
        Text(
            text = "Done",
            style = JadwalType.labelMd,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MarkFinishedButton(
    borderColor: Color,
    onToggleFinished: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .size(Dimens.Size.toggleRing)
            .clip(CircleShape)
            .background(scheme.surfaceContainer, CircleShape)
            .border(BorderStroke(Dimens.Stroke.thin, borderColor), CircleShape)
            .semantics {
                contentDescription = "Mark as finished"
                role = Role.Button
                onClick {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleFinished()
                    true
                }
            }
            .pointerInput(onToggleFinished) {
                detectTapGestures { onToggleFinished() }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(Dimens.Icon.lg),
        )
    }
}

@Composable
private fun StaticDot(color: Color) {
    Box(
        modifier = Modifier
            .size(Dimens.Size.tinyDot)
            .background(color, CircleShape),
    )
}

@Composable
private fun BreathingDot(color: Color) {
    val transition = rememberInfiniteTransition(label = "breathing-dot")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(Motion.breathingLoopMs, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathing-glow",
    )
    Canvas(modifier = Modifier.size(Dimens.Size.breathDot)) {
        val radius = size.minDimension / 2f
        val glow = radius + (Dimens.Size.breathBlurMax.toPx() - Dimens.Size.breathBlurMin.toPx()) * value
        drawCircle(color = color.copy(alpha = 0.35f), radius = glow * 0.55f)
        drawCircle(color = color, radius = radius)
    }
}

@Composable
private fun EdgeLight(color: Color) {
    val transition = rememberInfiniteTransition(label = "edge-light")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(Motion.sheenLoopMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "edge-light-sweep",
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(Dimens.Size.sheenHeight),
    ) {
        drawSheen(color, value)
    }
}

private fun DrawScope.drawSheen(color: Color, value: Float) {
    val sweepWidth = size.width * 0.3f
    val start = (Motion.sheenFrom + value * (Motion.sheenTo - Motion.sheenFrom)) * size.width
    if (start + sweepWidth < 0f || start > size.width) return
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                color.copy(alpha = 0f),
                color.copy(alpha = 0.5f),
                color.copy(alpha = 0f),
            ),
            startX = start,
            endX = start + sweepWidth,
        ),
        topLeft = Offset(start, 0f),
        size = Size(sweepWidth, size.height),
    )
}
