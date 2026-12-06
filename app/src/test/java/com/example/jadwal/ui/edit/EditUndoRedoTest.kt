package com.example.jadwal.ui.edit

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditUndoRedoTest {

    @Test
    fun `undo then redo restores the exact snapshot and hasChanges is symmetric`() {
        val session = EditSession(Timetable.empty("Teacher"), 9)
        val baselineDays = session.days
        val baselineCount = session.periodCount
        assertFalse(session.hasChanges)

        assertTrue(
            session.setPeriod(
                DayKey.MONDAY, 1, "math", "CL 1", time("7:20 AM"), time("8:05 AM"),
            ),
        )
        val editedDays = session.days
        val edited = editedDays.getValue(DayKey.MONDAY).single()
        assertEquals("MATH", edited.subject)
        assertEquals("CL 1", edited.classroom)
        assertTrue(session.hasChanges)
        assertTrue(session.canUndo)

        assertTrue(session.undo())
        assertEquals(baselineDays, session.days)
        assertEquals(baselineCount, session.periodCount)
        assertFalse(session.hasChanges)
        assertTrue(session.canRedo)

        assertTrue(session.redo())
        assertEquals(editedDays, session.days)
        assertTrue(session.hasChanges)
        assertFalse(session.canRedo)
    }

    @Test
    fun `draft period count changes are undoable and set hasChanges`() {
        val session = EditSession(Timetable.empty("Teacher"), 9)

        assertTrue(session.addColumn())
        assertEquals(10, session.periodCount)
        assertTrue(session.hasChanges)
        assertTrue(session.undo())
        assertEquals(9, session.periodCount)
        assertFalse(session.hasChanges)
        assertTrue(session.redo())
        assertEquals(10, session.periodCount)
        assertTrue(session.hasChanges)

        val removing = EditSession(Timetable.empty("Teacher"), 10)
        assertTrue(removing.removeColumn(10))
        assertEquals(9, removing.periodCount)
        assertTrue(removing.hasChanges)
        assertTrue(removing.undo())
        assertEquals(10, removing.periodCount)
        assertFalse(removing.hasChanges)
    }

    @Test
    fun `reorder onto an occupied target changes neither days nor undo depth`() {
        val session = EditSession(
            timetable(DayKey.MONDAY to listOf(period(1, "A"), period(2, "B"))),
            9,
        )
        val before = session.days

        assertEquals(ReorderOutcome.TargetOccupied(2), session.reorder(DayKey.MONDAY, 1, 2))
        assertEquals(before, session.days)
        assertFalse(session.canUndo)
        assertFalse(session.hasChanges)

        assertTrue(
            session.setPeriod(
                DayKey.MONDAY, 3, "C", "CL 3", time("9:00 AM"), time("9:40 AM"),
            ),
        )
        assertEquals(ReorderOutcome.TargetOccupied(2), session.reorder(DayKey.MONDAY, 3, 2))
        assertTrue(session.undo())
        assertEquals(before, session.days)
        assertFalse(session.canUndo)
    }

    @Test
    fun `reorder from an empty source or the same slot pushes nothing`() {
        val session = EditSession(timetable(DayKey.MONDAY to listOf(period(1))), 9)
        val before = session.days

        assertEquals(ReorderOutcome.SameSlot, session.reorder(DayKey.MONDAY, 1, 1))
        assertEquals(ReorderOutcome.SourceEmpty, session.reorder(DayKey.MONDAY, 4, 5))
        assertEquals(ReorderOutcome.OutOfRange(10), session.reorder(DayKey.MONDAY, 1, 10))

        assertEquals(before, session.days)
        assertFalse(session.canUndo)
        assertFalse(session.hasChanges)
    }

    @Test
    fun `reorder preserves destination and unrelated slot numbers in one snapshot per move`() {
        val session = EditSession(
            timetable(DayKey.MONDAY to listOf(period(1, "A"), period(2, "B"), period(4, "D"))),
            9,
        )

        assertEquals(ReorderOutcome.Moved, session.reorder(DayKey.MONDAY, 4, 3))
        val afterFirst = session.days.getValue(DayKey.MONDAY)
        assertEquals(listOf(1, 2, 3), afterFirst.map(Period::periodNumber))
        assertEquals(listOf("A", "B", "D"), afterFirst.map(Period::subject))

        assertEquals(ReorderOutcome.Moved, session.reorder(DayKey.MONDAY, 1, 5))
        val afterSecond = session.days.getValue(DayKey.MONDAY)
        assertEquals(listOf(2, 3, 5), afterSecond.map(Period::periodNumber))
        assertEquals(listOf("B", "D", "A"), afterSecond.map(Period::subject))

        assertTrue(session.undo())
        assertEquals(listOf("A", "B", "D"), session.days.getValue(DayKey.MONDAY).map(Period::subject))
        assertTrue(session.undo())
        val original = session.days.getValue(DayKey.MONDAY)
        assertEquals(listOf(1, 2, 4), original.map(Period::periodNumber))
        assertEquals(listOf("A", "B", "D"), original.map(Period::subject))
        assertFalse(session.canUndo)
        assertFalse(session.hasChanges)
    }

    @Test
    fun `addColumn caps at fifteen`() {
        val session = EditSession(Timetable.empty("Teacher"), 14)

        assertTrue(session.addColumn())
        assertEquals(15, session.periodCount)
        assertFalse(session.addColumn())
        assertEquals(15, session.periodCount)
        assertTrue(session.hasChanges)

        assertTrue(session.undo())
        assertEquals(14, session.periodCount)
        assertFalse(session.hasChanges)
    }

    @Test
    fun `removeColumn refuses at one and renumbers down in one undo step`() {
        val single = EditSession(Timetable.empty("Teacher"), 1)
        assertFalse(single.removeColumn(1))
        assertFalse(single.hasChanges)
        assertFalse(single.canUndo)

        val session = EditSession(
            timetable(
                DayKey.MONDAY to listOf(period(1, "A"), period(2, "B"), period(3, "C")),
                DayKey.SUNDAY to listOf(period(2, "X"), period(3, "Y")),
            ),
            3,
        )
        assertFalse(session.removeColumn(0))
        assertFalse(session.removeColumn(4))
        assertFalse(session.hasChanges)

        assertTrue(session.removeColumn(2))
        assertEquals(2, session.periodCount)
        assertEquals(
            listOf(1 to "A", 2 to "C"),
            session.days.getValue(DayKey.MONDAY).map { it.periodNumber to it.subject },
        )
        assertEquals(
            listOf(2 to "Y"),
            session.days.getValue(DayKey.SUNDAY).map { it.periodNumber to it.subject },
        )

        assertTrue(session.undo())
        assertEquals(3, session.periodCount)
        assertEquals(
            listOf(1 to "A", 2 to "B", 3 to "C"),
            session.days.getValue(DayKey.MONDAY).map { it.periodNumber to it.subject },
        )
        assertEquals(
            listOf(2 to "X", 3 to "Y"),
            session.days.getValue(DayKey.SUNDAY).map { it.periodNumber to it.subject },
        )
        assertFalse(session.canUndo)
        assertFalse(session.hasChanges)
    }

    @Test
    fun `fifty snapshot cap drops the oldest and still undoes correctly`() {
        val session = EditSession(Timetable.empty("Teacher"), 9)
        repeat(60) { index ->
            assertTrue(
                session.setPeriod(
                    DayKey.MONDAY, 1, "S$index", "CL 1", time("7:20 AM"), time("8:05 AM"),
                ),
            )
        }
        assertEquals("S59", session.days.getValue(DayKey.MONDAY).single().subject)

        var undos = 0
        while (session.undo()) undos++
        assertEquals(50, undos)
        assertEquals("S9", session.days.getValue(DayKey.MONDAY).single().subject)
        assertFalse(session.canUndo)
        assertTrue(session.hasChanges)

        var redos = 0
        while (session.redo()) redos++
        assertEquals(50, redos)
        assertEquals("S59", session.days.getValue(DayKey.MONDAY).single().subject)
        assertFalse(session.canRedo)
    }

    @Test
    fun `a new mutation clears redo`() {
        val session = EditSession(Timetable.empty("Teacher"), 9)
        assertTrue(session.setPeriod(DayKey.MONDAY, 1, "A", "CL 1", time("8:00 AM"), time("8:40 AM")))
        assertTrue(session.undo())
        assertTrue(session.canRedo)

        assertTrue(session.setPeriod(DayKey.MONDAY, 2, "B", "CL 2", time("9:00 AM"), time("9:40 AM")))
        assertFalse(session.canRedo)
        assertTrue(session.hasChanges)
    }

    @Test
    fun `setPeriod normalizes the subject preserves extras and rejects invalid input`() {
        val seeded = Period(
            periodNumber = 1,
            subject = "OLD",
            classroom = "CL 1",
            start = time("7:20 AM"),
            end = time("8:05 AM"),
            extras = mapOf("roomCode" to "R-9"),
        )
        val session = EditSession(timetable(DayKey.MONDAY to listOf(seeded)), 9)

        assertTrue(
            session.setPeriod(
                DayKey.MONDAY, 1, "  math  ", "CL 2", time("7:30 AM"), time("8:10 AM"),
            ),
        )
        val updated = session.days.getValue(DayKey.MONDAY).single()
        assertEquals("MATH", updated.subject)
        assertEquals("CL 2", updated.classroom)
        assertEquals(mapOf<String, Any?>("roomCode" to "R-9"), updated.extras)

        assertFalse(session.setPeriod(DayKey.MONDAY, 1, "X", "CL", time("9:00 AM"), time("9:00 AM")))
        assertFalse(session.setPeriod(DayKey.MONDAY, 10, "X", "CL", time("8:00 AM"), time("9:00 AM")))
        assertFalse(session.setPeriod(DayKey.MONDAY, 0, "X", "CL", time("8:00 AM"), time("9:00 AM")))

        assertTrue(session.undo())
        assertEquals("OLD", session.days.getValue(DayKey.MONDAY).single().subject)
        assertFalse(session.canUndo)
    }

    @Test
    fun `editing a duplicate in old data preserves the other class until repaired`() {
        val day = DayKey.MONDAY
        val duplicate = period(1, "Lab")
        val overflow = period(16, "Tutorial")
        val session = EditSession(timetable(day to listOf(period(1, "First"), duplicate, overflow)), 5)
        assertTrue(session.setPeriod(day, 1, "Revised", "Lab A", time("9:00"), time("10:00")))
        assertEquals(listOf("REVISED", "Lab", "Tutorial"), session.days.getValue(day).map { it.subject })
        assertEquals(ReorderOutcome.Moved, session.reorder(day, 1, 5, duplicate))
        assertEquals(ReorderOutcome.Moved, session.reorder(day, 16, 2, overflow))
        assertEquals(listOf(1, 2, 5), session.days.getValue(day).map { it.periodNumber })
        assertEquals(listOf("REVISED", "Tutorial", "Lab"), session.days.getValue(day).map { it.subject })
        assertTrue(session.undo())
        assertTrue(session.deletePeriod(day, 16, overflow))
        assertEquals(listOf("REVISED", "Lab"), session.days.getValue(day).map { it.subject })
    }

    @Test
    fun `save completion marks only the submitted snapshot clean`() {
        val session = EditSession(Timetable.empty(), 2)
        assertTrue(session.addColumn())
        val submitted = session.snapshot
        assertTrue(session.addColumn())
        session.markSaved(submitted)
        assertTrue(session.hasChanges)
        assertTrue(session.undo())
        assertFalse(session.hasChanges)
        assertEquals(3, session.periodCount)
        assertTrue(session.redo())
        assertTrue(session.hasChanges)
        session.markSaved(session.snapshot)
        assertFalse(session.hasChanges)
        assertFalse(session.canUndo)
    }

    @Test
    fun `toTimetable carries the teacher and all six days`() {
        val session = EditSession(Timetable.empty("Old"), 9)
        assertTrue(
            session.setPeriod(
                DayKey.TUESDAY, 1, "Sci", "CL 5", time("8:00 AM"), time("8:40 AM"),
            ),
        )

        val timetable = session.toTimetable("Ms. Rao")

        assertEquals("Ms. Rao", timetable.teacher)
        assertEquals(DayKey.entries.toSet(), timetable.days.keys)
        assertEquals("SCI", timetable.periods(DayKey.TUESDAY).single().subject)
    }

    @Test
    fun `draft count widens to the highest occupied period and clamps`() {
        assertEquals(
            11,
            EditSession(timetable(DayKey.MONDAY to listOf(period(11))), 9).periodCount,
        )
        assertEquals(
            15,
            EditSession(timetable(DayKey.MONDAY to listOf(period(20))), 9).periodCount,
        )
        assertEquals(1, EditSession(Timetable.empty("Teacher"), 0).periodCount)
    }

    private fun period(
        number: Int,
        subject: String = "SUBJECT $number",
        start: String = "8:00 AM",
        end: String = "8:40 AM",
    ): Period = Period(
        periodNumber = number,
        subject = subject,
        classroom = "CL $number",
        start = time(start),
        end = time(end),
    )

    private fun timetable(vararg days: Pair<DayKey, List<Period>>): Timetable {
        val base = Timetable.empty("Teacher")
        return base.copy(days = base.days + days.toMap())
    }

    private fun time(raw: String): MinuteOfDay = requireNotNull(MinuteOfDay.parse(raw))
}
