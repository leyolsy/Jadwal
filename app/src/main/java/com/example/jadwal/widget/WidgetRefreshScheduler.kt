package com.example.jadwal.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.example.jadwal.data.SettingsStore
import com.example.jadwal.data.TimetableStore
import com.example.jadwal.data.jadwalDataStore
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object WidgetRefreshScheduler {

    internal const val MIDNIGHT_REQUEST_CODE = 7701
    private const val ACTION_MIDNIGHT_REFRESH = "com.example.jadwal.MIDNIGHT_REFRESH"
    private const val TAG = "WidgetRefresh"

    private val refreshLock = Mutex()
    private val renderedState = MutableStateFlow<WidgetState>(WidgetState.NoTimetable)
    internal val state = renderedState.asStateFlow()

    internal suspend fun load(context: Context) = refreshLock.withLock {
        val raw = try {
            TimetableStore(context.jadwalDataStore).readRaw()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Could not read widget timetable", e)
            renderedState.value = WidgetState.Error("Failed to load timetable")
            schedule(context, Instant.now().plusSeconds(300))
            return@withLock
        }
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val isOffDuty = runCatching {
            SettingsStore(context.jadwalDataStore).readDutySchedule().isOffDuty(now.atZone(zone).toLocalDate())
        }.getOrDefault(false)
        val snapshot = WidgetState.snapshot(raw, now, zone, isOffDuty = isOffDuty)
        renderedState.value = snapshot.state
        schedule(context, snapshot.nextRefresh)
    }

    internal fun schedule(context: Context, at: Instant) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = midnightIntent(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return

        val canBeExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        try {
            if (canBeExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    at.toEpochMilli(),
                    pending,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    at.toEpochMilli(),
                    pending,
                )
            }
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the call.
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    at.toEpochMilli(),
                    pending,
                )
            }.onFailure { Log.w(TAG, "Midnight widget refresh could not be armed", it) }
        }
    }

    /** Re-renders every placed widget from the store. */
    suspend fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        if (manager.getAppWidgetIds(ComponentName(context, JadwalWidgetReceiver::class.java)).isEmpty()) {
            cancel(context)
            return
        }
        load(context)
        JadwalGlanceWidget().updateAll(context)
    }

    internal fun cancel(context: Context) {
        val pending = midnightIntent(context, PendingIntent.FLAG_NO_CREATE) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(pending)
        pending.cancel()
    }

    private fun midnightIntent(context: Context, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQUEST_CODE,
            Intent(context, MidnightReceiver::class.java).setAction(ACTION_MIDNIGHT_REFRESH),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
}
