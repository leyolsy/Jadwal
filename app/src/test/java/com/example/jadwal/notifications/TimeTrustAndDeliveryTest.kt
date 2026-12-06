package com.example.jadwal.notifications

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.jadwal.data.SettingsStore
import com.example.jadwal.data.TimetableStore
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import java.io.File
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
class TimeTrustAndDeliveryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var timetableStore: TimetableStore
    private lateinit var settingsStore: SettingsStore
    private lateinit var app: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var probe: FakeTimeProbe
    private lateinit var scheduler: NotificationScheduler

    private val kolkata: ZoneId = ZoneId.of("Asia/Kolkata")
    private var now: ZonedDateTime = ZonedDateTime.of(2026, 11, 16, 7, 50, 0, 0, kolkata) // Monday

    @Before
    fun setUp() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        app = RuntimeEnvironment.getApplication()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "trust-${UUID.randomUUID()}.preferences_pb") },
        )
        timetableStore = TimetableStore(dataStore)
        settingsStore = SettingsStore(dataStore)
        alarmManager = requireNotNull(app.getSystemService(AlarmManager::class.java))
        probe = FakeTimeProbe(
            autoTime = true,
            nowMillis = now.toInstant().toEpochMilli(),
            elapsedMillis = 60_000L,
            bootCount = 1,
        )
        scheduler = NotificationScheduler(
            context = app,
            timetableStore = timetableStore,
            settingsStore = settingsStore,
            alarmManager = alarmManager,
            now = { now },
            timeTrustMonitor = TimeTrustMonitor(settingsStore, probe),
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
        NotificationScheduler.resetForTests()
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }

    @Test
    fun `delayed alarm arriving at night does not notify and re-arms next week`() = runTest {
        val scheduledFor = ZonedDateTime.of(2026, 11, 16, 7, 55, 0, 0, kolkata)
        timetableStore.save(sampleTimetable(start = "8:00 AM", end = "8:45 AM"))
        scheduler.reconcile()

        // Phone wakes up at 11:00 PM at night (same day, monotonic clock did not jump).
        advanceClockTo(ZonedDateTime.of(2026, 11, 16, 23, 0, 0, 0, kolkata))

        var notified = false
        val accepted = scheduler.rearm(alarmIntent(scheduledFor)) { notified = true }

        assertFalse("Night-time delayed alarm must not show notification", accepted)
        assertFalse(notified)
        assertEquals(
            WeeklyOccurrence.next(DayKey.MONDAY, MinuteOfDay.of(8 * 60), now).toInstant().toEpochMilli(),
            scheduler.scheduledTriggers()[201],
        )
    }

    @Test
    fun `alarm arriving after short period ended does not notify`() = runTest {
        val scheduledFor = ZonedDateTime.of(2026, 11, 16, 7, 55, 0, 0, kolkata)
        timetableStore.save(sampleTimetable(start = "8:00 AM", end = "8:05 AM"))
        scheduler.reconcile()

        // 11 minutes after trigger (within 15m), but 8:00-8:05 period already ended at 8:06 AM.
        advanceClockTo(ZonedDateTime.of(2026, 11, 16, 8, 6, 0, 0, kolkata))

        var notified = false
        val accepted = scheduler.rearm(alarmIntent(scheduledFor)) { notified = true }

        assertFalse(accepted)
        assertFalse(notified)
    }

    @Test
    fun `slightly early alarm notifies once and re-arms next week instead of today`() = runTest {
        val scheduledFor = ZonedDateTime.of(2026, 11, 16, 7, 55, 0, 0, kolkata)
        timetableStore.save(sampleTimetable(start = "8:00 AM", end = "8:45 AM"))
        scheduler.reconcile()

        advanceClockTo(ZonedDateTime.of(2026, 11, 16, 7, 54, 30, 0, kolkata))

        var notified = false
        val accepted = scheduler.rearm(alarmIntent(scheduledFor)) { notified = true }

        assertTrue(accepted)
        assertTrue(notified)
        val expectedNextWeek = ZonedDateTime.of(2026, 11, 23, 7, 55, 0, 0, kolkata).toInstant().toEpochMilli()
        assertEquals(expectedNextWeek, scheduler.scheduledTriggers()[201])
    }

    @Test
    fun `timezone shift at UTC trigger instant rejects wrong local hour`() = runTest {
        val kolkataTrigger = ZonedDateTime.of(2026, 11, 16, 7, 55, 0, 0, kolkata)
        timetableStore.save(sampleTimetable(start = "8:00 AM", end = "8:45 AM"))
        scheduler.reconcile()

        // Same UTC instant, but timezone switched to Europe/London (02:25 AM local time!).
        val londonInstant = kolkataTrigger.toInstant().atZone(ZoneId.of("Europe/London"))
        now = londonInstant
        probe.nowMillis = londonInstant.toInstant().toEpochMilli()
        probe.elapsedMillis += 5 * 60_000L

        var notified = false
        val accepted = scheduler.rearm(alarmIntent(kolkataTrigger)) { notified = true }

        assertFalse("Must not fire at 02:25 AM local time after timezone change", accepted)
        assertFalse(notified)
    }

    @Test
    fun `manual phone time disables alarms and resumes only when auto time restores real clock`() = runTest {
        val scheduledFor = ZonedDateTime.of(2026, 11, 16, 7, 55, 0, 0, kolkata)
        timetableStore.save(sampleTimetable(start = "8:00 AM", end = "8:45 AM"))
        assertEquals(ScheduleResult.Success, scheduler.reconcile())
        assertEquals(1, alarms().size)

        // User disables automatic time and jumps clock forward +3 hours.
        probe.autoTime = false
        val jumped = now.plusHours(3)
        now = jumped
        probe.nowMillis = jumped.toInstant().toEpochMilli()
        probe.elapsedMillis += 10_000L

        val pausedResult = scheduler.reconcile(TimeCheckTrigger.TIME_CHANGE, forceRearm = true)
        assertTrue(pausedResult is ScheduleResult.Invalid)
        assertEquals(0, alarms().size)
        assertTrue(scheduler.scheduledTriggers().isEmpty())

        // Even if an already-queued alarm fires during the tamper, rearm refuses to notify.
        var notified = false
        assertFalse(scheduler.rearm(alarmIntent(scheduledFor)) { notified = true })
        assertFalse(notified)
        assertEquals(0, alarms().size)

        // User turns auto_time back ON while still offline (clock still shifted +3h): stays paused.
        probe.autoTime = true
        assertTrue(scheduler.reconcile() is ScheduleResult.Invalid)
        assertEquals(0, alarms().size)

        // Network time snaps the clock back to the real time: resumes and re-arms!
        val restored = ZonedDateTime.of(2026, 11, 16, 7, 51, 0, 0, kolkata)
        now = restored
        probe.nowMillis = restored.toInstant().toEpochMilli()
        probe.elapsedMillis += 50_000L

        assertEquals(ScheduleResult.Success, scheduler.reconcile(TimeCheckTrigger.TIME_CHANGE, forceRearm = true))
        assertEquals(1, alarms().size)
    }

    @Test
    fun `sudden clock jump with auto time still enabled pauses until restored or rebooted`() = runTest {
        timetableStore.save(sampleTimetable(start = "8:00 AM", end = "8:45 AM"))
        assertEquals(ScheduleResult.Success, scheduler.reconcile())
        assertEquals(1, alarms().size)

        // Clock jumped +1 hour without toggling auto_time (e.g. adb/emulator clock change).
        val jumped = now.plusHours(1)
        now = jumped
        probe.nowMillis = jumped.toInstant().toEpochMilli()
        probe.elapsedMillis += 5_000L

        assertTrue(scheduler.reconcile(TimeCheckTrigger.TIME_CHANGE, forceRearm = true) is ScheduleResult.Invalid)
        assertEquals(0, alarms().size)

        // Reboot with auto_time enabled establishes a fresh trusted baseline.
        probe.bootCount = 2
        probe.elapsedMillis = 15_000L
        assertEquals(ScheduleResult.Success, scheduler.reconcile(TimeCheckTrigger.BOOT, forceRearm = true))
        assertEquals(1, alarms().size)
    }

    @Test
    fun `changing or adding periods updates and arms alarms accurately`() = runTest {
        timetableStore.save(sampleTimetable(start = "8:00 AM", end = "8:45 AM"))
        assertEquals(ScheduleResult.Success, scheduler.reconcile())
        assertEquals(1, alarms().size)

        // Add Period 2 and Period 10, and change Period 1 to 9:00 AM.
        val empty = Timetable.empty("Ms. Rivera")
        val updated = empty.copy(
            days = empty.days + mapOf(
                DayKey.MONDAY to listOf(
                    Period(1, "MAT", "CL 1", MinuteOfDay.of(9 * 60), MinuteOfDay.of(9 * 60 + 45)),
                    Period(2, "PHY", "CL 2", MinuteOfDay.of(10 * 60), MinuteOfDay.of(10 * 60 + 45)),
                    Period(10, "CHEM", "Lab", MinuteOfDay.of(16 * 60 + 10), MinuteOfDay.of(16 * 60 + 50)),
                ),
            ),
        )
        timetableStore.save(updated)
        assertEquals(ScheduleResult.Success, scheduler.reconcile())
        assertEquals(3, alarms().size)
        assertEquals(
            ZonedDateTime.of(2026, 11, 16, 8, 55, 0, 0, kolkata).toInstant().toEpochMilli(),
            scheduler.scheduledTriggers()[201],
        )
        assertEquals(
            ZonedDateTime.of(2026, 11, 16, 9, 55, 0, 0, kolkata).toInstant().toEpochMilli(),
            scheduler.scheduledTriggers()[202],
        )
        assertEquals(
            ZonedDateTime.of(2026, 11, 16, 16, 5, 0, 0, kolkata).toInstant().toEpochMilli(),
            scheduler.scheduledTriggers()[210],
        )
    }

    private fun advanceClockTo(target: ZonedDateTime) {
        val delta = target.toInstant().toEpochMilli() - now.toInstant().toEpochMilli()
        now = target
        probe.nowMillis = target.toInstant().toEpochMilli()
        probe.elapsedMillis += delta
    }

    private fun sampleTimetable(start: String, end: String): Timetable {
        val empty = Timetable.empty("Ms. Rivera")
        return empty.copy(
            days = empty.days + mapOf(
                DayKey.MONDAY to listOf(
                    Period(
                        periodNumber = 1,
                        subject = "MAT",
                        classroom = "CL 1",
                        start = requireNotNull(MinuteOfDay.parse(start)),
                        end = requireNotNull(MinuteOfDay.parse(end)),
                    ),
                ),
            ),
        )
    }

    private fun alarmIntent(scheduledFor: ZonedDateTime): Intent = Intent().apply {
        putExtra(NotificationScheduler.EXTRA_ID, 201)
        putExtra(NotificationScheduler.EXTRA_DAY, DayKey.MONDAY.key)
        putExtra(NotificationScheduler.EXTRA_PERIOD_NUMBER, 1)
        putExtra(NotificationScheduler.EXTRA_START_MINUTES, 8 * 60)
        putExtra(NotificationScheduler.EXTRA_SUBJECT, "MAT")
        putExtra(NotificationScheduler.EXTRA_CLASSROOM, "CL 1")
        putExtra(NotificationScheduler.EXTRA_TRIGGER_AT_MILLIS, scheduledFor.toInstant().toEpochMilli())
    }

    private fun alarms(): List<ShadowAlarmManager.ScheduledAlarm> =
        shadowOf(alarmManager).scheduledAlarms

    private class FakeTimeProbe(
        var autoTime: Boolean,
        var nowMillis: Long,
        var elapsedMillis: Long,
        var bootCount: Int,
    ) : SystemTimeProbe {
        override fun isAutoTimeEnabled(): Boolean = autoTime
        override fun currentTimeMillis(): Long = nowMillis
        override fun elapsedRealtimeMillis(): Long = elapsedMillis
        override fun bootCount(): Int = bootCount
    }
}
