package com.example.jadwal.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChannelContractTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `channel keeps the shipped identity`() {
        NotificationChannels.ensureCreated(context)

        val channel = channel()
        assertEquals("period_reminders", channel.id)
        assertEquals("Period Reminders", channel.name.toString())
        assertEquals("Reminds you 5 minutes before each class period", channel.description)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }

    @Test
    fun `a second ensure leaves the channel unchanged`() {
        NotificationChannels.ensureCreated(context)
        val first = channel()
        val snapshot = listOf(first.name.toString(), first.description, first.importance)

        NotificationChannels.ensureCreated(context)

        val second = channel()
        assertEquals(snapshot, listOf(second.name.toString(), second.description, second.importance))
        assertEquals(first.id, second.id)

        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        assertEquals(1, manager.notificationChannels.count { it.id == NotificationChannels.PERIOD_REMINDERS_ID })
    }

    private fun channel(): NotificationChannel {
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        return requireNotNull(manager.getNotificationChannel(NotificationChannels.PERIOD_REMINDERS_ID))
    }
}
