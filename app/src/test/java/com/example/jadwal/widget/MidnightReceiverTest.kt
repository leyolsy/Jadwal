package com.example.jadwal.widget

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MidnightReceiverTest {

    private val zone: ZoneId = ZoneId.of("Asia/Kolkata")
    private val context: Context = RuntimeEnvironment.getApplication()
    private val alarmManager: AlarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java))

    @Test
    fun `schedule arms the next local midnight exactly`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val now = ZonedDateTime.of(2026, 11, 20, 22, 15, 0, 0, zone)

        WidgetRefreshScheduler.schedule(context, WidgetState.snapshot(null, now.toInstant(), zone).nextRefresh)

        val alarm = shadowOf(alarmManager).scheduledAlarms.single()
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.getType())
        val trigger = Instant.ofEpochMilli(alarm.getTriggerAtMs()).atZone(zone)
        assertEquals(LocalDate.of(2026, 11, 21), trigger.toLocalDate())
        assertEquals(LocalTime.MIDNIGHT, trigger.toLocalTime())
    }

    @Test
    fun `receiver invokes widget refresh`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val refreshed = CountDownLatch(1)

        MidnightReceiver { refreshed.countDown() }
            .onReceive(context, Intent(context, MidnightReceiver::class.java))

        assertTrue("widget refresh was not invoked", refreshed.await(5, TimeUnit.SECONDS))
    }
}
