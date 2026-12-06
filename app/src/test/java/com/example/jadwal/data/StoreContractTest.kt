package com.example.jadwal.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimetableJson
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.domain.TimingSlot
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoreContractTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "test-${UUID.randomUUID()}.preferences_pb") },
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `settings use the shipped defaults`() = runTest {
        val store = SettingsStore(dataStore)

        assertEquals("system", store.themeMode.first())
        assertEquals("default", store.accentName.first())
        assertEquals(9, store.periodCount.first())
        assertNull(store.readLastUpdateCheckTime())
        assertEquals(emptyList<String>(), store.readDismissedHashes())
    }

    @Test
    fun `settings round trip theme accent and period count`() = runTest {
        val store = SettingsStore(dataStore)

        store.setThemeMode("dark")
        store.setAccentName("gold")
        store.setPeriodCount(11)

        assertEquals("dark", store.themeMode.first())
        assertEquals("gold", store.accentName.first())
        assertEquals(11, store.periodCount.first())
    }

    @Test
    fun `update check timestamp round trips`() = runTest {
        val store = SettingsStore(dataStore)
        store.markUpdateChecked(1_758_326_400_000L)

        assertEquals(1_758_326_400_000L, store.readLastUpdateCheckTime())
    }

    @Test
    fun `clipboard hashes are deduped and lowercase sha-256`() = runTest {
        val store = SettingsStore(dataStore)

        store.markClipboardDismissed("alpha")
        store.markClipboardDismissed("alpha")
        store.markClipboardDismissed("beta")

        val hashes = store.readDismissedHashes()
        assertEquals(listOf(sha256("alpha"), sha256("beta")), hashes)
        hashes.forEach { hash ->
            assertTrue(hash, Regex("^[0-9a-f]{64}$").matches(hash))
        }
        assertTrue(store.isClipboardDismissed("alpha"))
        assertFalse(store.isClipboardDismissed("Alpha"))
    }

    @Test
    fun `clipboard dismissals keep the newest fifty hashes`() = runTest {
        val store = SettingsStore(dataStore)
        repeat(55) { store.markClipboardDismissed("clipboard-$it") }

        val hashes = store.readDismissedHashes()
        assertEquals(50, hashes.size)
        assertEquals(sha256("clipboard-5"), hashes.first())
        assertEquals(sha256("clipboard-54"), hashes.last())
    }

    @Test
    fun `timetable save round trips through read and the flow`() = runTest {
        val store = TimetableStore(dataStore)
        val value = timetable("Ms. Rivera")

        store.save(value)

        assertEquals(value, store.read())
        assertEquals(value, store.timetable.first())
        assertEquals(TimetableJson.write(value), rawString(StoreKeys.TIMETABLE_JSON))
    }

    @Test
    fun `a corrupt timetable blob reads as null`() = runTest {
        writeRaw(StoreKeys.TIMETABLE_JSON, """{"teacher":"X","timetable":""")
        val store = TimetableStore(dataStore)

        assertNull(store.read())
        assertNull(store.timetable.first())
    }

    @Test
    fun `save syncs the active library row and leaves the other row byte-identical`() = runTest {
        val library = LibraryStore(dataStore)
        val active = saved("active", name = "Active", data = timetable("Old Teacher"))
        val other = saved("other", name = "Other", data = timetable("Other Teacher"))
        library.upsert(active)
        library.upsert(other)
        library.setActiveId(active.id)

        val before = JSONArray(rawString(StoreKeys.SAVED_TIMETABLES_LIBRARY))
        val updated = timetable("New Teacher")
        val store = TimetableStore(dataStore) { LocalDateTime.of(2026, 1, 2, 3, 4, 5) }

        store.save(updated)

        val snapshot = library.read()
        assertEquals(listOf("active", "other"), snapshot.entries.map { it.id })
        val patched = snapshot.entries.first { it.id == active.id }
        assertEquals(updated, patched.data)
        assertEquals(LocalDateTime.of(2026, 1, 2, 3, 4, 5), patched.updatedAt)

        val after = JSONArray(rawString(StoreKeys.SAVED_TIMETABLES_LIBRARY))
        assertEquals(2, after.length())
        assertEquals(before.getJSONObject(1).toString(), after.getJSONObject(1).toString())
        assertNotEquals(before.getJSONObject(0).toString(), after.getJSONObject(0).toString())
    }

    @Test
    fun `save without an active library id leaves the library untouched`() = runTest {
        val library = LibraryStore(dataStore)
        library.upsert(saved("only"))
        val before = rawString(StoreKeys.SAVED_TIMETABLES_LIBRARY)

        TimetableStore(dataStore).save(timetable("Changed"))

        assertEquals(before, rawString(StoreKeys.SAVED_TIMETABLES_LIBRARY))
    }

    @Test
    fun `clear removes the timetable overrides and active ids but keeps library and settings`() = runTest {
        val settings = SettingsStore(dataStore)
        val library = LibraryStore(dataStore)
        val profiles = ProfileStore(dataStore)
        val overrides = OverrideStore(dataStore)
        val store = TimetableStore(dataStore)

        val entry = saved("active")
        val timing = profile("p1")
        library.upsert(entry)
        library.setActiveId(entry.id)
        profiles.upsert(timing)
        profiles.setActiveId(timing.id)
        settings.setThemeMode("dark")
        settings.setAccentName("gold")
        settings.setPeriodCount(11)
        store.save(timetable())
        val today = java.time.LocalDate.now()
        overrides.toggle(today, entry.id, 1)
        assertEquals(setOf(1), overrides.active.first().on(today))

        store.clear()

        assertNull(store.read())
        assertEquals(emptySet<Int>(), overrides.active.first().on(today))
        assertNull(library.activeId.first())
        assertEquals("p1", profiles.activeId.first())
        assertEquals(listOf("active"), library.library.first().map { it.id })
        assertEquals(listOf("p1"), profiles.profiles.first().map { it.id })
        assertEquals("dark", settings.themeMode.first())
        assertEquals("gold", settings.accentName.first())
        assertEquals(11, settings.periodCount.first())
        assertTrue(prefs().asMap().keys.none { it.name.startsWith("finished_overrides_") })
    }

    @Test
    fun `library upsert appends updates by id and deletes`() = runTest {
        val store = LibraryStore(dataStore)
        store.upsert(saved("a", name = "A"))
        store.upsert(saved("b", name = "B"))
        assertEquals(listOf("a", "b"), store.read().entries.map { it.id })

        store.upsert(saved("a", name = "A renamed"))
        val afterUpdate = store.read()
        assertEquals(2, afterUpdate.entries.size)
        assertEquals("A renamed", afterUpdate.entries.first { it.id == "a" }.name)

        store.setActiveId("b")
        assertEquals("b", store.activeId.first())

        store.delete("a")
        assertEquals(listOf("b"), store.read().entries.map { it.id })
        assertEquals(0, store.read().corruptRows)
    }

    @Test
    fun `corrupt library rows are counted and preserved across writes`() = runTest {
        val corrupt = JSONObject().apply {
            put("id", "broken")
            put("name", "Broken")
        }
        writeRaw(
            StoreKeys.SAVED_TIMETABLES_LIBRARY,
            JSONArray().put(corrupt).put(saved("good").toJson()).toString(),
        )
        val store = LibraryStore(dataStore)

        val initial = store.read()
        assertEquals(listOf("good"), initial.entries.map { it.id })
        assertEquals(1, initial.corruptRows)

        store.upsert(saved("new"))
        val afterUpsert = JSONArray(rawString(StoreKeys.SAVED_TIMETABLES_LIBRARY))
        assertEquals(3, afterUpsert.length())
        assertEquals(corrupt.toString(), afterUpsert.getJSONObject(0).toString())
        assertEquals(1, store.read().corruptRows)
        assertEquals(listOf("good", "new"), store.read().entries.map { it.id })

        store.delete("good")
        val afterDelete = JSONArray(rawString(StoreKeys.SAVED_TIMETABLES_LIBRARY))
        assertEquals(2, afterDelete.length())
        assertEquals(corrupt.toString(), afterDelete.getJSONObject(0).toString())
        assertEquals(1, store.read().corruptRows)
    }

    @Test
    fun `a corrupt library blob is quarantined before the next write`() = runTest {
        val store = LibraryStore(dataStore)
        writeRaw(StoreKeys.SAVED_TIMETABLES_LIBRARY, "{not an array")

        val snapshot = store.read()
        assertEquals(emptyList<SavedTimetable>(), snapshot.entries)
        assertEquals(1, snapshot.corruptRows)
        assertNull(rawString(StoreKeys.quarantineOf(StoreKeys.SAVED_TIMETABLES_LIBRARY)))

        store.upsert(saved("first"))
        assertEquals(
            "{not an array",
            rawString(StoreKeys.quarantineOf(StoreKeys.SAVED_TIMETABLES_LIBRARY)),
        )
        assertEquals(listOf("first"), store.read().entries.map { it.id })

        writeRaw(StoreKeys.SAVED_TIMETABLES_LIBRARY, "[[[")
        store.delete("missing")
        assertEquals("[[[", rawString(StoreKeys.quarantineOf(StoreKeys.SAVED_TIMETABLES_LIBRARY)))
        assertEquals(emptyList<SavedTimetable>(), store.read().entries)
    }

    @Test
    fun `profile upsert updates by id deletes and tracks the active id`() = runTest {
        val store = ProfileStore(dataStore)
        store.upsert(profile("p1", "First"))
        store.upsert(profile("p2", "Second"))
        assertEquals(listOf("p1", "p2"), store.read().entries.map { it.id })

        store.upsert(profile("p1", "Renamed"))
        assertEquals(listOf("Renamed", "Second"), store.read().entries.map { it.name })

        store.setActiveId("p2")
        assertEquals("p2", store.activeId.first())

        store.delete("p1")
        assertEquals(listOf("p2"), store.read().entries.map { it.id })

        store.setActiveId(null)
        assertNull(store.activeId.first())
    }

    @Test
    fun `profile snapshot counts corrupt rows and preserves them on write`() = runTest {
        val corrupt = JSONObject().apply { put("id", "broken") }
        writeRaw(
            StoreKeys.TIMING_PROFILES,
            JSONArray().put(corrupt).put(profile("p1").toJson()).toString(),
        )
        val store = ProfileStore(dataStore)

        assertEquals(1, store.read().corruptRows)
        assertEquals(listOf("p1"), store.read().entries.map { it.id })

        store.upsert(profile("p2"))
        val raw = JSONArray(rawString(StoreKeys.TIMING_PROFILES))
        assertEquals(3, raw.length())
        assertEquals(corrupt.toString(), raw.getJSONObject(0).toString())
        assertEquals(1, store.read().corruptRows)
    }

    @Test
    fun `a corrupt profile blob is quarantined before the next write`() = runTest {
        val store = ProfileStore(dataStore)
        writeRaw(StoreKeys.TIMING_PROFILES, "{not an array")

        val snapshot = store.read()
        assertEquals(emptyList<TimingProfile>(), snapshot.entries)
        assertEquals(1, snapshot.corruptRows)
        assertNull(rawString(StoreKeys.quarantineOf(StoreKeys.TIMING_PROFILES)))

        store.upsert(profile("p1"))
        assertEquals(
            "{not an array",
            rawString(StoreKeys.quarantineOf(StoreKeys.TIMING_PROFILES)),
        )
        assertEquals(listOf("p1"), store.read().entries.map { it.id })
    }

    @Test
    fun `legacy undated overrides do not mark a future class finished`() = runTest {
        writeRaw(StoreKeys.finishedOverrides(DayKey.SATURDAY), "[1,2]")
        assertTrue(OverrideStore(dataStore).active.first().on(java.time.LocalDate.now()).isEmpty())
    }

    @Test
    fun `marks expire on the next date and stale actions cannot restore them`() = runTest {
        var today = java.time.LocalDate.of(2026, 11, 21)
        val store = OverrideStore(dataStore) { today }
        TimetableStore(dataStore).save(timetable())
        store.toggle(today, null, 1)
        assertEquals(setOf(1), store.active.first().on(today))
        val yesterday = today
        today = today.plusDays(1)
        store.toggle(yesterday, null, 2)
        assertTrue(store.active.first().on(today).isEmpty())
        store.toggle(today, null, 3)
        assertEquals(setOf(3), store.active.first().on(today))
    }

    private suspend fun prefs(): Preferences = dataStore.data.first()

    private suspend fun rawString(name: String): String? = prefs()[stringPreferencesKey(name)]

    private suspend fun writeRaw(name: String, value: String) {
        dataStore.edit { it[stringPreferencesKey(name)] = value }
    }

    private fun period(
        number: Int = 1,
        subject: String = "Math",
        classroom: String = "R1",
        start: String = "8:00 AM",
        end: String = "8:40 AM",
    ): Period = Period(
        periodNumber = number,
        subject = subject,
        classroom = classroom,
        start = requireNotNull(MinuteOfDay.parse(start)),
        end = requireNotNull(MinuteOfDay.parse(end)),
    )

    private fun timetable(teacher: String = "Teacher", day: DayKey = DayKey.SATURDAY): Timetable {
        val empty = Timetable.empty(teacher)
        return empty.copy(days = empty.days + (day to listOf(period())))
    }

    private fun saved(
        id: String,
        name: String = id,
        data: Timetable = timetable(),
    ): SavedTimetable = SavedTimetable(
        id = id,
        name = name,
        createdAt = LocalDateTime.of(2026, 9, 20, 8, 0),
        updatedAt = LocalDateTime.of(2026, 9, 20, 8, 0),
        data = data,
    )

    private fun profile(id: String, name: String = id): TimingProfile = TimingProfile(
        id = id,
        name = name,
        slots = mapOf(
            1 to TimingSlot(
                requireNotNull(MinuteOfDay.parse("8:00 AM")),
                requireNotNull(MinuteOfDay.parse("8:40 AM")),
            ),
        ),
    )

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte ->
                (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
            }
}
