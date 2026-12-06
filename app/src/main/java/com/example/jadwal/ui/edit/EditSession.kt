package com.example.jadwal.ui.edit

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable

/** One undoable state of the edit draft. */
data class EditSnapshot(
    val days: Map<DayKey, List<Period>>,
    val periodCount: Int,
)

/** Result of a long-press reorder, validated before any history is written (plan §4.1 bug 2). */
sealed interface ReorderOutcome {
    data object Moved : ReorderOutcome
    data object SameSlot : ReorderOutcome
    data object SourceEmpty : ReorderOutcome
    data class TargetOccupied(val periodNumber: Int) : ReorderOutcome
    data class OutOfRange(val periodNumber: Int) : ReorderOutcome
}

/**
 * Pure editing model for one timetable draft. No Android or coroutine dependencies.
 *
 * The draft period count is `max(storedPeriodCount, highest occupied period)` clamped
 * to 1..15 (plan D5); [hasChanges] compares the current snapshot against the saved
 * baseline in both directions, so undo and redo agree (plan §4.1 bug 3).
 */
class EditSession(initial: Timetable, storedPeriodCount: Int) {
    private val initialSnapshot = EditSnapshot(
        days = DayKey.entries.associateWith { day ->
            initial.days[day].orEmpty().sortedBy(Period::periodNumber)
        },
        periodCount = maxOf(
            storedPeriodCount,
            initial.days.values.flatten().maxOfOrNull(Period::periodNumber) ?: 0,
        ).coerceIn(1, MAX_PERIODS),
    )

    private var current = initialSnapshot
    private var saved = initialSnapshot
    private val undoStack = ArrayDeque<EditSnapshot>()
    private val redoStack = ArrayDeque<EditSnapshot>()

    val snapshot: EditSnapshot get() = current
    val days: Map<DayKey, List<Period>> get() = current.days
    val periodCount: Int get() = current.periodCount
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val hasChanges: Boolean get() = current != saved

    /**
     * Replace-or-add. Subject is trimmed and uppercased, the existing period's
     * [Period.extras] survive, and invalid times or numbers leave history untouched.
     */
    fun setPeriod(
        day: DayKey,
        number: Int,
        subject: String,
        classroom: String,
        start: MinuteOfDay,
        end: MinuteOfDay,
    ): Boolean {
        if (number !in 1..periodCount || start.minutes >= end.minutes) return false
        val periods = current.days[day].orEmpty()
        val existing = periods.firstOrNull { it.periodNumber == number }
        val replacement = Period(
            periodNumber = number,
            subject = subject.trim().uppercase(),
            classroom = classroom,
            start = start,
            end = end,
            extras = existing?.extras ?: emptyMap(),
        )
        val nextPeriods = periods.toMutableList()
        if (existing == null) {
            nextPeriods.add(replacement)
            nextPeriods.sortBy(Period::periodNumber)
        } else {
            nextPeriods[nextPeriods.indexOf(existing)] = replacement
        }
        commit(current.copy(days = current.days + (day to nextPeriods)))
        return true
    }

    fun deletePeriod(day: DayKey, number: Int, record: Period? = null): Boolean {
        val periods = current.days[day].orEmpty()
        val selected = record ?: periods.firstOrNull { it.periodNumber == number } ?: return false
        if (selected.periodNumber != number || selected !in periods) return false
        return commit(current.copy(days = current.days + (day to periods.minus(selected))))
    }

    fun addColumn(): Boolean {
        if (periodCount >= MAX_PERIODS) return false
        return commit(current.copy(periodCount = periodCount + 1))
    }

    /** Removes [number] from every day and renumbers higher periods down in one snapshot. */
    fun removeColumn(number: Int): Boolean {
        if (periodCount <= 1 || number !in 1..periodCount) return false
        val nextDays = current.days.mapValues { (_, periods) ->
            periods
                .filterNot { it.periodNumber == number }
                .map { period ->
                    if (period.periodNumber > number) {
                        period.copy(periodNumber = period.periodNumber - 1)
                    } else {
                        period
                    }
                }
                .sortedBy(Period::periodNumber)
        }
        return commit(EditSnapshot(days = nextDays, periodCount = periodCount - 1))
    }

    /** Move the selected class into the requested empty slot, retaining every other class. */
    fun reorder(day: DayKey, from: Int, to: Int, record: Period? = null): ReorderOutcome {
        if (from == to) return ReorderOutcome.SameSlot
        val periods = current.days[day].orEmpty()
        val moving = record ?: periods.firstOrNull { it.periodNumber == from }
            ?: return ReorderOutcome.SourceEmpty
        if (moving.periodNumber != from || moving !in periods) return ReorderOutcome.SourceEmpty
        if (to !in 1..periodCount) return ReorderOutcome.OutOfRange(to)
        if (periods.any { it.periodNumber == to }) return ReorderOutcome.TargetOccupied(to)

        val updated = (periods.minus(moving) + moving.copy(periodNumber = to))
            .sortedBy(Period::periodNumber)
        commit(current.copy(days = current.days + (day to updated)))
        return ReorderOutcome.Moved
    }

    fun undo(): Boolean {
        val previous = undoStack.removeLastOrNull() ?: return false
        redoStack.addLast(current)
        while (redoStack.size > MAX_HISTORY) redoStack.removeFirst()
        current = previous
        return true
    }

    fun redo(): Boolean {
        val next = redoStack.removeLastOrNull() ?: return false
        undoStack.addLast(current)
        while (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        current = next
        return true
    }

    fun toTimetable(teacher: String): Timetable = Timetable(
        teacher = teacher,
        days = DayKey.entries.associateWith { current.days[it].orEmpty() },
    )

    /** A slow save can finish after the user has already started another edit. */
    fun markSaved(snapshot: EditSnapshot) {
        saved = snapshot
        if (current == saved) {
            undoStack.clear()
            redoStack.clear()
        }
    }

    private fun commit(next: EditSnapshot): Boolean {
        if (next == current) return false
        undoStack.addLast(current)
        while (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        redoStack.clear()
        current = next
        return true
    }

    companion object {
        const val MAX_PERIODS = Timetable.MAX_PERIODS
        private const val MAX_HISTORY = 50
    }
}
