package com.example.jadwal.widget

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColor
import com.example.jadwal.MainActivity
import com.example.jadwal.ui.theme.Accent
import com.example.jadwal.ui.theme.JadwalColors

/**
 * Reads the timetable at render time and computes "Now:"/"Next:" in Kotlin.
 * Colours come from [JadwalColors]; none are hardcoded here (plan §5.3, D6).
 */
class JadwalGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        WidgetRefreshScheduler.load(context)
        provideContent {
            val state by WidgetRefreshScheduler.state.collectAsState()
            GlanceTheme {
                WidgetContent(state)
            }
        }
    }

    @Composable
    private fun WidgetContent(state: WidgetState) {
        val openApp = actionStartActivity(ComponentName(LocalContext.current, MainActivity::class.java))
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(14.dp)
                .background(WidgetPalette.surface)
                .clickable(openApp),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                is WidgetState.NoTimetable -> NoTimetableContent()
                is WidgetState.Today -> TodayContent(state)
                is WidgetState.NoClassesToday -> NoClassesContent(state)
                is WidgetState.Error -> ErrorContent(state)
            }
        }
    }

    @Composable
    private fun NoTimetableContent() {
        Column {
            BrandTitle()
            Spacer(modifier = GlanceModifier.height(4.dp))
            MutedText("Tap to set up timetable", 11.sp)
        }
    }

    @Composable
    private fun TodayContent(state: WidgetState.Today) {
        Column {
            DayTitle(state.dayName)
            Spacer(modifier = GlanceModifier.height(2.dp))
            MutedText("${state.periodCount} period${if (state.periodCount != 1) "s" else ""}", 12.sp)
            state.currentPeriod?.let {
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = "Now: $it",
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = WidgetPalette.action,
                    ),
                )
            }
            val next = state.nextPeriod
            val start = state.nextStart
            if (next != null && start != null) {
                Spacer(modifier = GlanceModifier.height(3.dp))
                MutedText("Next: $next at $start", 10.sp)
            }
        }
    }

    @Composable
    private fun NoClassesContent(state: WidgetState.NoClassesToday) {
        Column {
            DayTitle(state.dayName)
            Spacer(modifier = GlanceModifier.height(2.dp))
            MutedText(state.subtitle, 12.sp)
        }
    }

    @Composable
    private fun ErrorContent(state: WidgetState.Error) {
        Column {
            BrandTitle()
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = state.message,
                style = TextStyle(fontSize = 12.sp, color = WidgetPalette.danger),
            )
        }
    }

    @Composable
    private fun BrandTitle() {
        Text(
            text = "Jadwal",
            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = WidgetPalette.action),
        )
    }

    @Composable
    private fun DayTitle(text: String) {
        Text(
            text = text,
            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = WidgetPalette.textPrimary),
        )
    }

    @Composable
    private fun MutedText(text: String, size: TextUnit) {
        Text(
            text = text,
            style = TextStyle(fontSize = size, color = WidgetPalette.textSecondary),
        )
    }

}

/** Day/night pairs straight from the theme's semantic tokens. */
private object WidgetPalette {
    private val light = JadwalColors.of(dark = false, accent = Accent.DEFAULT)
    private val dark = JadwalColors.of(dark = true, accent = Accent.DEFAULT)

    val surface: GlanceColor = ColorProvider(day = light.surface, night = dark.surface)
    val action: GlanceColor = ColorProvider(day = light.action, night = dark.action)
    val textPrimary: GlanceColor = ColorProvider(day = light.textPrimary, night = dark.textPrimary)
    val textSecondary: GlanceColor = ColorProvider(day = light.textSecondary, night = dark.textSecondary)
    val danger: GlanceColor = ColorProvider(day = light.danger, night = dark.danger)
}
