package com.example.jadwal.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.jadwal.R
import com.example.jadwal.data.SettingsStore
import com.example.jadwal.data.TimetableStore
import com.example.jadwal.data.jadwalDataStore
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.DutySchedule
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Timetable
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Diffs the timetable's desired alarm set against what is actually armed instead
 * of cancelling everything first (sketch §4.5-10). One-shot alarms are re-armed
 * from [PeriodAlarmReceiver] after each fire, which keeps the wall-clock time
 * across DST changes (sketch §4.5-9).
 */
class NotificationScheduler internal constructor(
    private val context: Context,
    private val timetableStore: TimetableStore,
    private val settingsStore: SettingsStore,
    private val alarmManager: AlarmManager,
    private val now: () -> ZonedDateTime = { ZonedDateTime.now(ZoneId.systemDefault()) },
    private val timeTrustMonitor: TimeTrustMonitor = TimeTrustMonitor(
        settingsStore = settingsStore,
        probe = AndroidSystemTimeProbe(context),
    ),
) {
    private val mutex = Mutex()

    /**
     * Full content fingerprint per id: [PendingIntent] equality ignores extras, so a
     * trigger-time-only memo would leave stale subject/classroom text armed. The armed
     * mode is part of the fingerprint too, so a permission revoke re-arms inexactly
     * instead of assuming the system-cancelled exact alarm still exists.
     */
    private val memo = HashMap<Int, Armed>()

    /** Number of real [AlarmManager] set/cancel calls; lets tests prove a no-op diff. */
    @VisibleForTesting
    internal var alarmWrites: Int = 0
        private set

    @VisibleForTesting
    internal fun scheduledTriggers(): Map<Int, Long> =
        memo.mapValues { it.value.alarm.triggerAtMillis }

    suspend fun schedule(timetable: Timetable?): ScheduleResult =
        mutex.withLock { scheduleLocked(timetable, TimeCheckTrigger.RECONCILE, forceRearm = false) }

    suspend fun reconcile(
        trigger: TimeCheckTrigger = TimeCheckTrigger.RECONCILE,
        forceRearm: Boolean = false,
    ): ScheduleResult = mutex.withLock { scheduleLocked(timetableStore.read(), trigger, forceRearm) }

    private suspend fun scheduleLocked(
        timetable: Timetable?,
        trigger: TimeCheckTrigger,
        forceRearm: Boolean,
    ): ScheduleResult {
        NotificationChannels.ensureCreated(context)

        if (!timeTrustMonitor.isTrusted(trigger)) {
            sweep(emptySet())
            memo.clear()
            val paused = ScheduleResult.Invalid(TIME_TAMPERED_REASON)
            settingsStore.setLastScheduleResult(paused.toStorageValue())
            return paused
        }

        if (forceRearm) {
            memo.clear()
        }

        val failed = mutableListOf<String>()
        val duty = settingsStore.readDutySchedule()
        val desired = timetable?.let { buildDesired(it, now(), duty, failed) }.orEmpty()

        val exact = canScheduleExact()
        var usedInexactFallback = false
        for (alarm in desired.values) {
            if (!forceRearm && isArmed(alarm, exact)) continue
            when (arm(alarm, exact)) {
                ArmOutcome.EXACT -> memo[alarm.id] = Armed(alarm, exact = true)
                ArmOutcome.INEXACT -> {
                    usedInexactFallback = true
                    memo[alarm.id] = Armed(alarm, exact = false)
                }
                ArmOutcome.FAILED -> {
                    cancelAlarm(alarm.id)
                    failed += "${alarm.day.label}: period ${alarm.periodNumber} could not be scheduled"
                }
            }
        }

        sweep(desired.keys)
        memo.keys.retainAll(desired.keys)

        val result = when {
            timetable == null -> ScheduleResult.Invalid("No timetable stored")
            desired.isNotEmpty() && (!exact || usedInexactFallback) -> ScheduleResult.Denied
            failed.isNotEmpty() -> ScheduleResult.Partial(failed)
            else -> ScheduleResult.Success
        }
        settingsStore.setLastScheduleResult(result.toStorageValue())
        return result
    }

    /**
     * Accept a delivered alarm only while time is trusted, its slot and notification
     * content still match the store, and delivery falls inside the current reminder window.
     */
    suspend fun rearm(intent: Intent, onCurrent: () -> Unit = {}): Boolean = mutex.withLock {
        if (!timeTrustMonitor.isTrusted(TimeCheckTrigger.ALARM_FIRE)) {
            sweep(emptySet())
            memo.clear()
            settingsStore.setLastScheduleResult(ScheduleResult.Invalid(TIME_TAMPERED_REASON).toStorageValue())
            return@withLock false
        }

        val id = intent.getIntExtra(EXTRA_ID, -1)
        val day = intent.getStringExtra(EXTRA_DAY)?.let(DayKey::fromKey)
            ?: return@withLock false
        val periodNumber = intent.getIntExtra(EXTRA_PERIOD_NUMBER, -1)
        val startMinutes = intent.getIntExtra(EXTRA_START_MINUTES, -1)

        if (id !in 0..MAX_ALARM_ID || periodNumber !in 1..99 || startMinutes !in 0..1439) {
            return@withLock false
        }
        if (id != WeeklyOccurrence.notificationId(day.ordinal, periodNumber)) {
            return@withLock false
        }

        val period = timetableStore.read()?.periods(day)?.lastOrNull { it.periodNumber == periodNumber }
        if (period == null ||
            period.start.minutes != startMinutes ||
            period.subject != intent.getStringExtra(EXTRA_SUBJECT) ||
            period.classroom != intent.getStringExtra(EXTRA_CLASSROOM)
        ) {
            cancelAlarm(id)
            return@withLock false
        }

        val currentNow = now()
        val duty = settingsStore.readDutySchedule()
        val delivery = checkDeliveryWindow(
            intent = intent,
            day = day,
            start = period.start,
            end = period.end,
            currentNow = currentNow,
        )

        val firingDate = delivery.occurrence?.let { WeeklyOccurrence.periodDate(day, period.start, it) }
            ?: currentNow.toLocalDate()
        val delivered = delivery.inWindow && !duty.isOffDuty(firingDate)
        if (delivered) {
            onCurrent()
        }

        val rearmAnchor = if (delivery.inWindow && delivery.occurrence != null && delivery.occurrence.isAfter(currentNow)) {
            delivery.occurrence
        } else {
            currentNow
        }

        val nextTrigger = WeeklyOccurrence.nextWorking(day, period.start, rearmAnchor, duty)
        if (nextTrigger == null) {
            cancelAlarm(id)
            return@withLock false
        }

        val alarm = Alarm(
            id = id,
            triggerAtMillis = nextTrigger.toInstant().toEpochMilli(),
            day = day,
            periodNumber = periodNumber,
            startMinutes = startMinutes,
            subject = period.subject,
            classroom = period.classroom,
        )
        val outcome = arm(alarm, canScheduleExact())
        if (outcome == ArmOutcome.FAILED) {
            cancelAlarm(id)
            return@withLock false
        }
        memo[id] = Armed(alarm, exact = outcome == ArmOutcome.EXACT)
        delivered
    }

    /** Deliberately outside the alarm diff: id 9999 is never swept or persisted. */
    suspend fun showTestNotification() {
        NotificationChannels.ensureCreated(context)
        val notification = NotificationCompat.Builder(context, NotificationChannels.PERIOD_REMINDERS_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(NotificationChannels.TEST_TITLE)
            .setContentText(NotificationChannels.TEST_BODY)
            .setColor(0xFFD4930D.toInt())
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(600_000L)
            .setGroup(NotificationChannels.PERIOD_REMINDERS_GROUP)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context)
                .notify(NotificationChannels.TEST_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS can be revoked between any two reads; never crash.
        }
    }

    private fun checkDeliveryWindow(
        intent: Intent,
        day: DayKey,
        start: MinuteOfDay,
        end: MinuteOfDay,
        currentNow: ZonedDateTime,
    ): DeliveryCheck {
        val nowMillis = currentNow.toInstant().toEpochMilli()
        val scheduledTriggerMillis = intent.getLongExtra(EXTRA_TRIGGER_AT_MILLIS, -1L)
        if (scheduledTriggerMillis > 0L) {
            if (nowMillis < scheduledTriggerMillis - EARLY_TOLERANCE_MS ||
                nowMillis > scheduledTriggerMillis + LATE_TOLERANCE_MS
            ) {
                return DeliveryCheck(inWindow = false, occurrence = null)
            }
        }

        val searchAnchor = currentNow.minusMinutes(LATE_TOLERANCE_MINUTES + 1)
        val occurrence = WeeklyOccurrence.next(day, start, searchAnchor)
        val occMillis = occurrence.toInstant().toEpochMilli()
        if (nowMillis < occMillis - EARLY_TOLERANCE_MS ||
            nowMillis > occMillis + LATE_TOLERANCE_MS
        ) {
            return DeliveryCheck(inWindow = false, occurrence = occurrence)
        }

        if (end.minutes > start.minutes) {
            val periodStartZdt = occurrence.plusMinutes(WeeklyOccurrence.LEAD_MINUTES.toLong())
            val periodEndZdt = periodStartZdt.toLocalDate()
                .atTime(end.minutes / 60, end.minutes % 60)
                .atZone(currentNow.zone)
            if (!currentNow.isBefore(periodEndZdt)) {
                return DeliveryCheck(inWindow = false, occurrence = occurrence)
            }
        }

        return DeliveryCheck(inWindow = true, occurrence = occurrence)
    }

    private fun buildDesired(
        timetable: Timetable,
        now: ZonedDateTime,
        duty: DutySchedule,
        failed: MutableList<String>,
    ): Map<Int, Alarm> {
        val desired = LinkedHashMap<Int, Alarm>()
        for ((dayIndex, day) in DayKey.entries.withIndex()) {
            if (duty.isWeeklyOff(day)) continue
            for (period in timetable.periods(day)) {
                if (period.periodNumber !in 1..99) {
                    failed += "${day.label}: period ${period.periodNumber} is outside 1..99"
                    continue
                }
                val nextTrigger = WeeklyOccurrence.nextWorking(day, period.start, now, duty) ?: continue
                val alarm = Alarm(
                    id = WeeklyOccurrence.notificationId(dayIndex, period.periodNumber),
                    triggerAtMillis = nextTrigger
                        .toInstant()
                        .toEpochMilli(),
                    day = day,
                    periodNumber = period.periodNumber,
                    startMinutes = period.start.minutes,
                    subject = period.subject,
                    classroom = period.classroom,
                )
                desired[alarm.id] = alarm
            }
        }
        return desired
    }

    private fun isArmed(alarm: Alarm, exact: Boolean): Boolean =
        pendingIntent(alarm.id, PendingIntent.FLAG_NO_CREATE) != null &&
            memo[alarm.id] == Armed(alarm, exact)

    private fun arm(alarm: Alarm, exact: Boolean): ArmOutcome {
        val pending = PendingIntent.getBroadcast(
            context,
            alarm.id,
            alarmIntent(alarm),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return try {
            set(alarm.triggerAtMillis, pending, exact)
            alarmWrites++
            if (exact) ArmOutcome.EXACT else ArmOutcome.INEXACT
        } catch (_: SecurityException) {
            if (!exact) return ArmOutcome.FAILED
            try {
                set(alarm.triggerAtMillis, pending, exact = false)
                alarmWrites++
                ArmOutcome.INEXACT
            } catch (_: SecurityException) {
                ArmOutcome.FAILED
            }
        }
    }

    private fun set(triggerAtMillis: Long, pending: PendingIntent, exact: Boolean) {
        if (exact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    /** Re-read inside the lock: the permission can change while the app is open. */
    private fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun cancelAlarm(id: Int) {
        val pending = pendingIntent(id, PendingIntent.FLAG_NO_CREATE)
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
            alarmWrites++
        }
        NotificationManagerCompat.from(context).cancel(id)
        memo.remove(id)
    }

    private fun sweep(desiredIds: Set<Int>) {
        val notifications = NotificationManagerCompat.from(context)
        for (id in 0..MAX_ALARM_ID) {
            if (id in desiredIds) continue
            val pending = pendingIntent(id, PendingIntent.FLAG_NO_CREATE)
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
                alarmWrites++
            }
            notifications.cancel(id)
            memo.remove(id)
        }
    }

    private fun pendingIntent(id: Int, extraFlags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, PeriodAlarmReceiver::class.java).apply {
                action = ACTION_PERIOD_ALARM
                data = Uri.parse("jadwal://period-alarm/$id")
            },
            extraFlags or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun alarmIntent(alarm: Alarm): Intent =
        Intent(context, PeriodAlarmReceiver::class.java).apply {
            action = ACTION_PERIOD_ALARM
            data = Uri.parse("jadwal://period-alarm/${alarm.id}")
            putExtra(EXTRA_ID, alarm.id)
            putExtra(EXTRA_DAY, alarm.day.key)
            putExtra(EXTRA_PERIOD_NUMBER, alarm.periodNumber)
            putExtra(EXTRA_START_MINUTES, alarm.startMinutes)
            putExtra(EXTRA_SUBJECT, alarm.subject)
            putExtra(EXTRA_CLASSROOM, alarm.classroom)
            putExtra(EXTRA_TRIGGER_AT_MILLIS, alarm.triggerAtMillis)
        }

    private data class DeliveryCheck(val inWindow: Boolean, val occurrence: ZonedDateTime?)

    private data class Armed(val alarm: Alarm, val exact: Boolean)

    private data class Alarm(
        val id: Int,
        val triggerAtMillis: Long,
        val day: DayKey,
        val periodNumber: Int,
        val startMinutes: Int,
        val subject: String,
        val classroom: String,
    )

    private enum class ArmOutcome { EXACT, INEXACT, FAILED }

    companion object {
        const val ACTION_PERIOD_ALARM = "com.example.jadwal.action.PERIOD_ALARM"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_DAY = "extra_day"
        const val EXTRA_PERIOD_NUMBER = "extra_period_number"
        const val EXTRA_START_MINUTES = "extra_start_minutes"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_CLASSROOM = "extra_classroom"
        const val EXTRA_TRIGGER_AT_MILLIS = "extra_trigger_at_millis"

        internal const val TIME_TAMPERED_REASON = "Device time is not set to automatic"
        private const val EARLY_TOLERANCE_MS = 2 * 60_000L
        private const val LATE_TOLERANCE_MINUTES = 15L
        private const val LATE_TOLERANCE_MS = LATE_TOLERANCE_MINUTES * 60_000L

        /** Six working days times 100 ids; the test notification's 9999 is outside. */
        private const val MAX_ALARM_ID = 599

        @Volatile
        private var instance: NotificationScheduler? = null

        fun get(context: Context): NotificationScheduler =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        @VisibleForTesting
        internal fun resetForTests() {
            instance = null
        }

        private fun build(context: Context): NotificationScheduler = NotificationScheduler(
            context = context,
            timetableStore = TimetableStore(context.jadwalDataStore),
            settingsStore = SettingsStore(context.jadwalDataStore),
            alarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java)),
        )
    }
}
