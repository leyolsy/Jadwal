package com.example.jadwal.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * The single channel used by period reminders and the test notification.
 *
 * The accent colour is applied per notification by the builder: Android channels
 * have no accent-colour field. Importance cannot be raised after a channel exists,
 * so [ensureCreated] leaves an existing channel untouched.
 */
object NotificationChannels {
    const val PERIOD_REMINDERS_ID = "period_reminders"
    const val PERIOD_REMINDERS_NAME = "Period Reminders"
    const val PERIOD_REMINDERS_DESCRIPTION = "Reminds you 5 minutes before each class period"
    const val PERIOD_REMINDERS_GROUP = "com.jadwal.period_reminders"
    const val TEST_NOTIFICATION_ID = 9999
    const val TEST_TITLE = "Notification Test"
    const val TEST_BODY = "Class reminders are working properly."

    /** Idempotent; safe to call from every process start. */
    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(PERIOD_REMINDERS_ID) != null) return

        val channel = NotificationChannel(
            PERIOD_REMINDERS_ID,
            PERIOD_REMINDERS_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = PERIOD_REMINDERS_DESCRIPTION
        }
        manager.createNotificationChannel(channel)
    }
}
