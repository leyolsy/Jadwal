package com.example.jadwal.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.Primitives
import com.example.jadwal.ui.theme.jadwalColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class FeedbackKind { Success, Error, Info }

data class FeedbackMessage(val text: String, val kind: FeedbackKind)

/**
 * High-contrast floating feedback with the source's 3 s (success/info) and
 * 4 s (error) durations (sketch §3.7 AppFeedback).
 */
class AppFeedbackState internal constructor(private val scope: kotlinx.coroutines.CoroutineScope) {
    var message by mutableStateOf<FeedbackMessage?>(null)
        private set

    private var job: Job? = null

    fun showSuccess(text: String) = show(text, FeedbackKind.Success)

    fun showError(text: String) = show(text, FeedbackKind.Error)

    fun showInfo(text: String) = show(text, FeedbackKind.Info)

    fun show(text: String, kind: FeedbackKind = FeedbackKind.Info) {
        job?.cancel()
        message = FeedbackMessage(text, kind)
        job = scope.launch {
            delay(if (kind == FeedbackKind.Error) 4_000L else 3_000L)
            message = null
        }
    }

    fun dismiss() {
        job?.cancel()
        message = null
    }
}

@Composable
fun rememberAppFeedback(): AppFeedbackState {
    val scope = rememberCoroutineScope()
    return remember(scope) { AppFeedbackState(scope) }
}

@Composable
fun AppFeedbackHost(state: AppFeedbackState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.jadwalColors
    val dark = colors.surface.luminance() < 0.5f
    val background = if (dark) colors.surfaceContainerHighest else Primitives.surfaceDark
    val foreground = if (dark) colors.textPrimary else Primitives.textDark
    val border = if (dark) colors.borderSubtle else Primitives.borderSubtleDark

    DisposableEffect(state) {
        onDispose { state.dismiss() }
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = state.message != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            state.message?.let { current ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.Space.base, vertical = Dimens.Space.md),
                    shape = RoundedCornerShape(Dimens.Radius.card),
                    color = background,
                    contentColor = foreground,
                    border = BorderStroke(Dimens.Stroke.thin, border),
                    shadowElevation = Dimens.Elevation.snackbar,
                ) {
                    Box(modifier = Modifier.padding(horizontal = Dimens.Space.base, vertical = Dimens.Space.mdPlus)) {
                        FeedbackRow(
                            current,
                            foreground,
                            colors.action,
                            colors.danger,
                            colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackRow(
    message: FeedbackMessage,
    foreground: Color,
    actionColor: Color,
    dangerColor: Color,
    secondaryColor: Color,
) {
    val icon = when (message.kind) {
        FeedbackKind.Success -> Icons.Rounded.CheckCircle
        FeedbackKind.Error -> Icons.Rounded.ErrorOutline
        FeedbackKind.Info -> Icons.Rounded.Info
    }
    val iconColor = when (message.kind) {
        FeedbackKind.Success -> actionColor
        FeedbackKind.Error -> dangerColor
        FeedbackKind.Info -> secondaryColor
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(Dimens.Icon.xl))
        Text(
            text = message.text,
            style = JadwalType.body135.copy(
                fontWeight = FontWeight.Medium,
                lineHeight = 1.3.em,
            ),
            color = foreground,
        )
    }
}
