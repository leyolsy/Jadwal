package com.example.jadwal.notifications

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.jadwal.R
import com.example.jadwal.data.SettingsStore
import com.example.jadwal.data.TimetableStore
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.DutySchedule
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SchedulerDiffTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var settingsStore: SettingsStore
    private lateinit var app: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var scheduler: NotificationScheduler

    private var now: ZonedDateTime =
        ZonedDateTime.of(2026, 11, 11, 10, 30, 0, 0, ZoneId.of("Asia/Kolkata"))

    @Before
    fun setUp() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        app = RuntimeEnvironment.getApplication()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "scheduler-${UUID.randomUUID()}.preferences_pb") },
        )
        settingsStore = SettingsStore(dataStore)
        alarmManager = requireNotNull(app.getSystemService(AlarmManager::class.java))
        scheduler = NotificationScheduler(
            context = app,
            timetableStore = TimetableStore(dataStore),
            settingsStore = settingsStore,
            alarmManager = alarmManager,
            now = { now },
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
        NotificationScheduler.resetForTests()
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }

    @Test
    fun `first schedule arms each period once and records success`() = runTest {
        val result = scheduler.schedule(fixture())

        assertEquals(ScheduleResult.Success, result)
        assertEquals(3, alarms().size)
        assertEquals(3, scheduler.alarmWrites)
        assertEquals("success", settingsStore.readLastScheduleResult())
        assertEquals(
            mapOf(
                201 to trigger(DayKey.MONDAY, 8 * 60),
                202 to trigger(DayKey.MONDAY, 9 * 60),
                301 to trigger(DayKey.TUESDAY, 8 * 60),
            ),
            scheduler.scheduledTriggers(),
        )
    }

    @Test
    fun `an unchanged timetable rewrites nothing`() = runTest {
        scheduler.schedule(fixture())
        val writesAfterFirst = scheduler.alarmWrites
        val triggers = scheduler.scheduledTriggers()

        val result = scheduler.schedule(fixture())

        assertEquals(ScheduleResult.Success, result)
        assertEquals(3, alarms().size)
        assertEquals(writesAfterFirst, scheduler.alarmWrites)
        assertEquals(triggers, scheduler.scheduledTriggers())
    }

    @Test
    fun `one moved start updates exactly one alarm`() = runTest {
        scheduler.schedule(fixture())
        val writesBefore = scheduler.alarmWrites
        val moved = fixture().let { timetable ->
            timetable.copy(
                days = timetable.days + (
                    DayKey.MONDAY to listOf(
                        period(1, "MAT", "Room 4", "8:00 AM"),
                        period(2, "ENG", "", "9:10 AM"),
                    )
                    ),
            )
        }

        val result = scheduler.schedule(moved)

        assertEquals(ScheduleResult.Success, result)
        assertEquals(writesBefore + 1, scheduler.alarmWrites)
        assertEquals(3, alarms().size)
        assertEquals(trigger(DayKey.MONDAY, 9 * 60 + 10), scheduler.scheduledTriggers()[202])
        assertTrue(alarms().any { it.triggerAtMs == trigger(DayKey.MONDAY, 9 * 60 + 10) })
    }

    @Test
    fun `a subject-only edit rewrites exactly one alarm`() = runTest {
        scheduler.schedule(fixture())
        val writesBefore = scheduler.alarmWrites
        val renamed = fixture().let { timetable ->
            timetable.copy(
                days = timetable.days + (
                    DayKey.MONDAY to listOf(
                        period(1, "MTH", "Room 4", "8:00 AM"),
                        period(2, "ENG", "", "9:00 AM"),
                    )
                    ),
            )
        }

        val result = scheduler.schedule(renamed)

        assertEquals(ScheduleResult.Success, result)
        assertEquals(writesBefore + 1, scheduler.alarmWrites)
        assertEquals(3, alarms().size)
        assertEquals(trigger(DayKey.MONDAY, 8 * 60), scheduler.scheduledTriggers()[201])

        val pending = PendingIntent.getBroadcast(
            app,
            201,
            Intent(app, PeriodAlarmReceiver::class.java).apply {
                action = NotificationScheduler.ACTION_PERIOD_ALARM
                data = Uri.parse("jadwal://period-alarm/201")
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        assertNotNull(pending)
        assertEquals(
            "MTH",
            shadowOf(requireNotNull(pending)).savedIntent
                .getStringExtra(NotificationScheduler.EXTRA_SUBJECT),
        )
    }

    @Test
    fun `an out of range period is reported and the rest stay armed`() = runTest {
        val invalid = fixture().let { timetable ->
            timetable.copy(
                days = timetable.days + (
                    DayKey.MONDAY to (
                        timetable.periods(DayKey.MONDAY) +
                            period(120, "BAD", "", "10:00 AM")
                        )
                    ),
            )
        }

        val result = scheduler.schedule(invalid)

        assertTrue(result is ScheduleResult.Partial)
        val failed = (result as ScheduleResult.Partial).failedEntries
        assertTrue(failed.isNotEmpty())
        assertTrue(failed.any { it.contains("120") })
        assertEquals(3, alarms().size)
        assertEquals(3, scheduler.alarmWrites)
    }

    @Test
    fun `an empty timetable clears stale alarms and notifications`() = runTest {
        scheduler.schedule(fixture())
        assertEquals(3, alarms().size)
        postNotification(201)
        scheduler.showTestNotification()

        val notificationManager = requireNotNull(app.getSystemService(NotificationManager::class.java))
        assertNotNull(shadowOf(notificationManager).getNotification(201))
        assertNotNull(
            shadowOf(notificationManager)
                .getNotification(NotificationChannels.TEST_NOTIFICATION_ID),
        )

        val result = scheduler.schedule(Timetable.empty())

        assertEquals(ScheduleResult.Success, result)
        assertEquals(0, alarms().size)
        assertNull(shadowOf(notificationManager).getNotification(201))
        assertNotNull(
            shadowOf(notificationManager)
                .getNotification(NotificationChannels.TEST_NOTIFICATION_ID),
        )
        assertEquals("success", settingsStore.readLastScheduleResult())
    }

    @Test
    fun `exact alarm denial arms inexact alarms and reports denied`() = runTest {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        val result = scheduler.schedule(fixture())

        assertEquals(ScheduleResult.Denied, result)
        assertEquals(3, alarms().size)
        assertTrue(alarms().all { it.isAllowWhileIdle })
        assertEquals("denied", settingsStore.readLastScheduleResult())
    }

    @Test
    fun `a changed exact-alarm permission re-arms every affected alarm`() = runTest {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertEquals(ScheduleResult.Denied, scheduler.schedule(fixture()))
        val writesAfterDenial = scheduler.alarmWrites

        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertEquals(ScheduleResult.Success, scheduler.schedule(fixture()))
        assertEquals(writesAfterDenial + 3, scheduler.alarmWrites)

        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertEquals(ScheduleResult.Denied, scheduler.schedule(fixture()))
        assertEquals(writesAfterDenial + 6, scheduler.alarmWrites)
        assertEquals(3, alarms().size)
    }

    @Test
    fun `rearm ignores removed periods and schedules a matching stored period`() = runTest {
        val firedAt = ZonedDateTime.of(2026, 11, 16, 8, 55, 30, 0, ZoneId.of("Asia/Kolkata"))
        now = firedAt
        val intent = Intent().apply {
            putExtra(NotificationScheduler.EXTRA_ID, 202)
            putExtra(NotificationScheduler.EXTRA_DAY, DayKey.MONDAY.key)
            putExtra(NotificationScheduler.EXTRA_PERIOD_NUMBER, 2)
            putExtra(NotificationScheduler.EXTRA_START_MINUTES, 9 * 60)
            putExtra(NotificationScheduler.EXTRA_SUBJECT, "ENG")
            putExtra(NotificationScheduler.EXTRA_CLASSROOM, "Room 1")
        }

        assertFalse(scheduler.rearm(intent))
        assertEquals(0, scheduler.alarmWrites)
        val empty = Timetable.empty()
        val stored = empty.copy(
            days = empty.days + mapOf(DayKey.MONDAY to listOf(period(2, "ENG", "Room 1", "9:00 AM"))),
        )
        TimetableStore(dataStore).save(stored)
        assertTrue(scheduler.rearm(intent))
        assertEquals(1, scheduler.alarmWrites)
        assertEquals(
            WeeklyOccurrence.next(DayKey.MONDAY, MinuteOfDay.of(9 * 60), firedAt)
                .toInstant()
                .toEpochMilli(),
            scheduler.scheduledTriggers()[202],
        )

        assertFalse(scheduler.rearm(Intent()))
        assertEquals(1, scheduler.alarmWrites)
        assertNull(settingsStore.readLastScheduleResult())
    }

    @Test
    fun `off date rolls alarm to next week and weekly off sweeps weekday alarms`() = runTest {
        val mondayOff = LocalDate.of(2026, 11, 16)
        settingsStore.setDutySchedule(DutySchedule(offDates = setOf(mondayOff)))

        scheduler.schedule(fixture())
        assertEquals(
            WeeklyOccurrence.next(DayKey.MONDAY, MinuteOfDay.of(8 * 60), now)
                .plusWeeks(1)
                .toInstant()
                .toEpochMilli(),
            scheduler.scheduledTriggers()[201],
        )

        settingsStore.setDutySchedule(DutySchedule(weeklyOffDays = setOf(DayKey.MONDAY)))
        scheduler.schedule(fixture())
        assertNull(scheduler.scheduledTriggers()[201])
        assertNull(scheduler.scheduledTriggers()[202])
        assertNotNull(scheduler.scheduledTriggers()[301])
        assertEquals(1, alarms().size)
    }

    @Test
    fun `rearm suppresses notification when firing date is marked off duty`() = runTest {
        val firedAt = ZonedDateTime.of(2026, 11, 16, 8, 55, 30, 0, ZoneId.of("Asia/Kolkata"))
        now = firedAt
        val empty = Timetable.empty()
        val stored = empty.copy(
            days = empty.days + mapOf(DayKey.MONDAY to listOf(period(2, "ENG", "Room 1", "9:00 AM"))),
        )
        TimetableStore(dataStore).save(stored)
        settingsStore.setDutySchedule(DutySchedule(offDates = setOf(LocalDate.of(2026, 11, 16))))

        val intent = Intent().apply {
            putExtra(NotificationScheduler.EXTRA_ID, 202)
            putExtra(NotificationScheduler.EXTRA_DAY, DayKey.MONDAY.key)
            putExtra(NotificationScheduler.EXTRA_PERIOD_NUMBER, 2)
            putExtra(NotificationScheduler.EXTRA_START_MINUTES, 9 * 60)
            putExtra(NotificationScheduler.EXTRA_SUBJECT, "ENG")
            putExtra(NotificationScheduler.EXTRA_CLASSROOM, "Room 1")
        }

        var delivered = false
        assertFalse(scheduler.rearm(intent) { delivered = true })
        assertFalse(delivered)
        assertEquals(
            WeeklyOccurrence.next(DayKey.MONDAY, MinuteOfDay.of(9 * 60), firedAt)
                .toInstant()
                .toEpochMilli(),
            scheduler.scheduledTriggers()[202],
        )
    }

    private fun fixture(): Timetable {
        val empty = Timetable.empty("Ms. Rivera")
        return empty.copy(
            days = empty.days + mapOf(
                DayKey.MONDAY to listOf(
                    period(1, "MAT", "Room 4", "8:00 AM"),
                    period(2, "ENG", "", "9:00 AM"),
                ),
                DayKey.TUESDAY to listOf(period(1, "SCI", "", "8:00 AM")),
            ),
        )
    }

    private fun period(
        number: Int,
        subject: String,
        classroom: String,
        start: String,
    ): Period = Period(
        periodNumber = number,
        subject = subject,
        classroom = classroom,
        start = requireNotNull(MinuteOfDay.parse(start)),
        end = requireNotNull(MinuteOfDay.parse("11:59 PM")),
    )

    private fun trigger(day: DayKey, startMinutes: Int): Long =
        WeeklyOccurrence.next(day, MinuteOfDay.of(startMinutes), now)
            .toInstant()
            .toEpochMilli()

    private fun alarms(): List<ShadowAlarmManager.ScheduledAlarm> =
        shadowOf(alarmManager).scheduledAlarms

    private fun postNotification(id: Int) {
        NotificationManagerCompat.from(app).notify(
            id,
            NotificationCompat.Builder(app, NotificationChannels.PERIOD_REMINDERS_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Stale reminder")
                .build(),
        )
    }
}
