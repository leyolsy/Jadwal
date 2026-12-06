package com.example.jadwal.ui.library

import android.app.AlarmManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.jadwal.data.LibraryRepository
import com.example.jadwal.data.LibraryStore
import com.example.jadwal.data.OverrideStore
import com.example.jadwal.data.SettingsRepository
import com.example.jadwal.data.SettingsStore
import com.example.jadwal.data.TimetableRepository
import com.example.jadwal.data.TimetableStore
import com.example.jadwal.data.WidgetRefresher
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimetableJson
import com.example.jadwal.notifications.NotificationScheduler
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LibraryCrudTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var libraryStore: LibraryStore
    private lateinit var timetableStore: TimetableStore
    private lateinit var timetableRepository: TimetableRepository
    private lateinit var repository: LibraryRepository
    private var idCounter = 0

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "library-${UUID.randomUUID()}.preferences_pb") },
        )
        libraryStore = LibraryStore(dataStore)
        timetableStore = TimetableStore(dataStore)
        val settingsStore = SettingsStore(dataStore)
        val settingsRepository = SettingsRepository(settingsStore, scope)
        timetableRepository = TimetableRepository(
            timetableStore = timetableStore,
            overrideStore = OverrideStore(dataStore),
            settingsRepository = settingsRepository,
            scheduler = NotificationScheduler(
                context = context,
                timetableStore = timetableStore,
                settingsStore = settingsStore,
                alarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java)),
            ),
            widgetRefresher = WidgetRefresher(context),
            scope = scope,
        )
        repository = LibraryRepository(
            store = libraryStore,
            timetableRepository = timetableRepository,
            scope = scope,
            clock = { FIXED },
            idProvider = { "id-${++idCounter}" },
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `import accepts a timetable and strips the extension and underscores`() = runTest {
        val result = repository.importFile("winter_schedule.jadwal", TimetableJson.write(timetable()))

        assertTrue(result is LibraryRepository.ImportResult.Imported)
        val entry = (result as LibraryRepository.ImportResult.Imported).entry
        assertEquals("winter schedule", entry.name)
        assertEquals("Ms. Rao", entry.data.teacher)
        assertEquals(listOf(entry), libraryStore.read().entries)
    }

    @Test
    fun `import rejects invalid content`() = runTest {
        val result = repository.importFile("bad.jadwal", "not a timetable")

        assertTrue(result is LibraryRepository.ImportResult.Invalid)
        assertEquals(emptyList<SavedTimetable>(), libraryStore.read().entries)
    }

    @Test
    fun `import falls back to the teacher name`() = runTest {
        val result = repository.importFile("_.jadwal", TimetableJson.write(timetable()))

        assertTrue(result is LibraryRepository.ImportResult.Imported)
        assertEquals(
            "Ms. Rao Timetable",
            (result as LibraryRepository.ImportResult.Imported).entry.name,
        )
    }

    @Test
    fun `save current snapshots the live timetable or returns null`() = runTest {
        assertNull(repository.saveCurrent("Snapshot"))

        timetableRepository.save(timetable())
        val entry = repository.saveCurrent("Snapshot")

        assertNotNull(entry)
        assertEquals("Snapshot", entry!!.name)
        assertEquals(timetable(), entry.data)
        assertEquals(listOf(entry), libraryStore.read().entries)
    }

    @Test
    fun `activate writes the row active id and live timetable`() = runTest {
        val first = repository.saveOnly("First", timetable("First Teacher"))
        val second = repository.saveOnly("Second", timetable("Second Teacher"))

        repository.activate(second)

        assertEquals(second.id, libraryStore.activeId.first())
        assertEquals(second.data, timetableStore.read())
        assertEquals(second.data, timetableRepository.timetable.value)
        assertEquals(listOf(first, second), libraryStore.read().entries)
    }

    @Test
    fun `rename trims updates the timestamp and rejects unknown ids`() = runTest {
        val entry = repository.saveOnly("Old", timetable())

        assertTrue(repository.rename(entry.id, "  New  "))
        val renamed = libraryStore.read().entries.single()
        assertEquals("New", renamed.name)
        assertEquals(FIXED, renamed.updatedAt)
        assertFalse(repository.rename("missing", "Nope"))
    }

    @Test
    fun `duplicate creates a copy with a new id`() = runTest {
        val entry = repository.saveOnly("Original", timetable())

        val copy = repository.duplicate(entry)

        assertEquals("Original (Copy)", copy.name)
        assertEquals(entry.data, copy.data)
        assertFalse(copy.id == entry.id)
        assertEquals(listOf(entry, copy), libraryStore.read().entries)
    }

    @Test
    fun `the active timetable is protected while others exist`() = runTest {
        val first = repository.saveOnly("First", timetable("First Teacher"))
        val second = repository.saveOnly("Second", timetable("Second Teacher"))
        repository.activate(first)

        assertEquals(
            LibraryRepository.DeleteResult.ActiveProtected,
            repository.delete(first.id),
        )
        assertEquals(2, libraryStore.read().entries.size)

        assertEquals(LibraryRepository.DeleteResult.Deleted, repository.delete(second.id))
        assertEquals(listOf(first.id), libraryStore.read().entries.map { it.id })

        assertEquals(LibraryRepository.DeleteResult.Deleted, repository.delete(first.id))
        assertEquals(emptyList<SavedTimetable>(), libraryStore.read().entries)
        assertNull(libraryStore.activeId.first())
        assertEquals(first.data, timetableStore.read())
    }

    @Test
    fun `export file names sanitize punctuation and fall back for empty names`() {
        assertEquals(
            "My_Schedule__Timetable.jadwal",
            repository.exportFileName(saved("My Schedule!")),
        )
        assertEquals("A-b_c_Timetable.jadwal", repository.exportFileName(saved("A-b_c")))
        assertEquals("Jadwal_Timetable.jadwal", repository.exportFileName(saved("...")))
        assertEquals("Jadwal_Timetable.jadwal", repository.exportFileName(saved("   ")))
        assertEquals("Jadwal_Timetable.jadwal", repository.exportFileName(saved("")))
    }

    private fun period(): Period = Period(
        periodNumber = 1,
        subject = "MATHEMATICS",
        classroom = "CL 4",
        start = requireNotNull(MinuteOfDay.parse("8:00 AM")),
        end = requireNotNull(MinuteOfDay.parse("8:40 AM")),
    )

    private fun timetable(teacher: String = "Ms. Rao"): Timetable {
        val empty = Timetable.empty(teacher)
        return empty.copy(days = empty.days + (DayKey.MONDAY to listOf(period())))
    }

    private fun saved(name: String): SavedTimetable = SavedTimetable(
        id = "saved",
        name = name,
        createdAt = FIXED,
        updatedAt = FIXED,
        data = timetable(),
    )

    private companion object {
        val FIXED: LocalDateTime = LocalDateTime.of(2026, 11, 21, 9, 0)
    }
}
