package com.example.jadwal.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimetableJson
import java.io.File
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EditSaveWriterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: TimetableStore
    private lateinit var library: LibraryStore

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "edit-save-${UUID.randomUUID()}.preferences_pb") },
        )
        store = TimetableStore(dataStore) { PATCHED_AT }
        library = LibraryStore(dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `save with period count writes both keys and patches the active row`() = runTest {
        val active = saved("active", data = timetable("Old Teacher"))
        val other = saved("other", data = timetable("Other Teacher"))
        library.upsert(active)
        library.upsert(other)
        library.setActiveId(active.id)

        val updated = timetable("New Teacher")
        store.save(updated, 12)

        assertEquals(updated, store.read())
        assertEquals(updated, store.timetable.first())
        assertEquals(12, dataStore.data.first()[intPreferencesKey(StoreKeys.PERIOD_COUNT)])
        assertEquals(12, SettingsStore(dataStore).periodCount.first())
        assertEquals(TimetableJson.write(updated), rawString(StoreKeys.TIMETABLE_JSON))

        val snapshot = library.read()
        assertEquals(listOf("active", "other"), snapshot.entries.map { it.id })
        val patched = snapshot.entries.first { it.id == "active" }
        assertEquals(updated, patched.data)
        assertEquals(SAVED_AT, patched.createdAt)
        assertEquals(PATCHED_AT, patched.updatedAt)
        assertEquals(timetable("Other Teacher"), snapshot.entries.first { it.id == "other" }.data)
    }

    @Test
    fun `save without a period count leaves the stored count untouched`() = runTest {
        SettingsStore(dataStore).setPeriodCount(9)

        store.save(timetable("New Teacher"))

        assertEquals(9, dataStore.data.first()[intPreferencesKey(StoreKeys.PERIOD_COUNT)])
        assertEquals(9, SettingsStore(dataStore).periodCount.first())
    }

    @Test
    fun `save with period count without an active id leaves the library untouched`() = runTest {
        library.upsert(saved("only"))
        val before = rawString(StoreKeys.SAVED_TIMETABLES_LIBRARY)

        store.save(timetable("Changed"), 10)

        assertEquals(before, rawString(StoreKeys.SAVED_TIMETABLES_LIBRARY))
        assertEquals(10, SettingsStore(dataStore).periodCount.first())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `save rejects a period count outside one to fifteen`() = runTest {
        store.save(timetable(), 16)
    }

    private suspend fun rawString(name: String): String? =
        dataStore.data.first()[stringPreferencesKey(name)]

    private fun period(): Period = Period(
        periodNumber = 1,
        subject = "Math",
        classroom = "R1",
        start = requireNotNull(MinuteOfDay.parse("8:00 AM")),
        end = requireNotNull(MinuteOfDay.parse("8:40 AM")),
    )

    private fun timetable(teacher: String = "Teacher"): Timetable {
        val empty = Timetable.empty(teacher)
        return empty.copy(days = empty.days + (DayKey.MONDAY to listOf(period())))
    }

    private fun saved(id: String, data: Timetable = timetable()): SavedTimetable = SavedTimetable(
        id = id,
        name = id,
        createdAt = SAVED_AT,
        updatedAt = SAVED_AT,
        data = data,
    )

    private companion object {
        val SAVED_AT: LocalDateTime = LocalDateTime.of(2026, 9, 20, 8, 0)
        val PATCHED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 21, 10, 30)
    }
}
