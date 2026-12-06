package com.example.jadwal.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.jadwal.MainActivity
import com.example.jadwal.R
import com.example.jadwal.domain.MinuteOfDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Posts one reminder, then re-arms the same id for next week. One-shot re-arming on
 * every fire keeps the wall-clock time across DST changes (sketch §4.5-9).
 */
class PeriodAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val id = intent.getIntExtra(NotificationScheduler.EXTRA_ID, -1)
                if (id >= 0) {
                    NotificationScheduler.get(context).rearm(intent) {
                        runCatching { post(context, id, intent) }
                            .onFailure { Log.w(TAG, "Period reminder notification failed", it) }
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Period reminder failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    private fun post(context: Context, id: Int, intent: Intent) {
        val startMinutes = intent.getIntExtra(NotificationScheduler.EXTRA_START_MINUTES, -1)
        if (startMinutes !in 0..1439) {
            Log.w(TAG, "Alarm $id has no valid start time")
            return
        }
        val manager = NotificationManagerCompat.from(context)
        if (!AppPermissions.notificationsEnabled(context)) return

        NotificationChannels.ensureCreated(context)
        val content = PeriodNotificationContent.of(
            periodNumber = intent.getIntExtra(NotificationScheduler.EXTRA_PERIOD_NUMBER, 0),
            subject = intent.getStringExtra(NotificationScheduler.EXTRA_SUBJECT).orEmpty(),
            classroom = intent.getStringExtra(NotificationScheduler.EXTRA_CLASSROOM).orEmpty(),
            start = MinuteOfDay.of(startMinutes),
        )

        val tap = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, NotificationChannels.PERIOD_REMINDERS_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFD4930D.toInt())
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(600_000L)
            .setGroup(NotificationChannels.PERIOD_REMINDERS_GROUP)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()

        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS can be revoked after areNotificationsEnabled() was read.
        }
    }

    private companion object {
        const val TAG = "PeriodAlarmReceiver"
    }
}

/** Pure title/body text, kept Android-free so it is a plain JUnit test. */
internal object PeriodNotificationContent {
    data class Content(val title: String, val body: String)

    fun of(periodNumber: Int, subject: String, classroom: String, start: MinuteOfDay): Content {
        val title = if (subject.isNotEmpty()) {
            "Period $periodNumber · $subject"
        } else {
            "Period $periodNumber"
        }
        val room = classroom.trim()
        val time = start.format()
        val body = if (room.isNotEmpty()) "Starts at $time in $room" else "Starts at $time"
        return Content(title, body)
    }
}
