package com.example.jadwal.ui.timings

import android.app.AlarmManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.jadwal.data.LibraryStore
import com.example.jadwal.domain.SavedTimetable
import java.time.LocalDateTime
import com.example.jadwal.data.OverrideStore
import com.example.jadwal.data.ProfileRepository
import com.example.jadwal.data.ProfileStore
import com.example.jadwal.data.SettingsRepository
import com.example.jadwal.data.SettingsStore
import com.example.jadwal.data.TimetableRepository
import com.example.jadwal.data.TimetableStore
import com.example.jadwal.data.WidgetRefresher
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.domain.TimingProfileCodec
import com.example.jadwal.domain.TimingSlot
import com.example.jadwal.notifications.NotificationScheduler
import java.io.File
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
class TimingsContractTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var profileStore: ProfileStore
    private lateinit var timetableStore: TimetableStore
    private lateinit var settingsStore: SettingsStore
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var timetableRepository: TimetableRepository
    private lateinit var repository: ProfileRepository

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "timings-${UUID.randomUUID()}.preferences_pb") },
        )
        profileStore = ProfileStore(dataStore)
        timetableStore = TimetableStore(dataStore)
        settingsStore = SettingsStore(dataStore)
        settingsRepository = SettingsRepository(settingsStore, scope)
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
        repository = ProfileRepository(profileStore, timetableRepository, scope)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `add period slot caps at fifteen`() = runTest {
        val profiles = listOf(profile("p1", 14))

        val added = repository.addPeriodSlot(profiles, 14)
        assertFalse(added.atMax)
        assertEquals(15, added.periodCount)
        assertEquals(15, added.profiles.single().slots.size)
        assertTrue(profileStore.read().entries.isEmpty())
        assertEquals(9, settingsStore.periodCount.first())
        repository.saveProfiles(added.profiles, added.periodCount)
        assertEquals(added.profiles, profileStore.read().entries)
        assertEquals(15, settingsStore.periodCount.first())

        val capped = repository.addPeriodSlot(added.profiles, added.periodCount)
        assertTrue(capped.atMax)
        assertEquals(15, capped.periodCount)
        assertEquals(added.profiles, capped.profiles)
    }

    @Test
    fun `remove last period slot refuses at one`() = runTest {
        val profiles = listOf(profile("p1", 1))

        val result = repository.removeLastPeriodSlot(profiles, 1)

        assertTrue(result.atMin)
        assertEquals(1, result.periodCount)
        assertEquals(profiles, result.profiles)
        assertEquals(emptyList<TimingProfile>(), profileStore.read().entries)
    }

    @Test
    fun `the last profile cannot be deleted`() = runTest {
        profileStore.upsert(profile("only", 1))

        assertEquals(ProfileRepository.DeleteResult.LastProfile, repository.delete("only"))
        assertEquals(listOf("only"), profileStore.read().entries.map { it.id })
    }

    @Test
    fun `apply uses the visible fallback times for undefined slots on all six days`() = runTest {
        val timetable = Timetable.empty("Ms. Rao").copy(
            days = DayKey.entries.associateWith { day ->
                when (day) {
                    DayKey.SATURDAY -> listOf(
                        period(1, "8:00 AM", "8:40 AM"),
                        period(2, "8:45 AM", "9:25 AM"),
                        period(3, "8:50 AM", "9:30 AM"),
                    )
                    DayKey.SUNDAY -> listOf(
                        period(1, "8:05 AM", "8:45 AM"),
                        period(2, "8:50 AM", "9:30 AM"),
                    )
                    else -> listOf(period(1, "8:10 AM", "8:50 AM"))
                }
            },
        )
        timetableRepository.save(timetable)

        val winter = TimingProfile(
            id = "winter",
            name = "Winter",
            slots = mapOf(
                1 to slot("7:00 AM", "7:40 AM"),
                2 to slot("7:45 AM", "8:25 AM"),
            ),
        )

        val result = repository.apply(winter, listOf(winter))

        assertTrue(result is ProfileRepository.ApplyResult.Applied)
        val applied = (result as ProfileRepository.ApplyResult.Applied).timetable
        for (day in DayKey.entries) {
            val first = applied.periods(day).first { it.periodNumber == 1 }
            assertEquals("7:00 AM", first.start.format())
            assertEquals("7:40 AM", first.end.format())
            assertEquals("MATHEMATICS", first.subject)
            assertEquals("CL 4", first.classroom)
        }
        val saturdayTwo = applied.periods(DayKey.SATURDAY).first { it.periodNumber == 2 }
        assertEquals("7:45 AM", saturdayTwo.start.format())
        assertEquals("8:25 AM", saturdayTwo.end.format())
        val sundayTwo = applied.periods(DayKey.SUNDAY).first { it.periodNumber == 2 }
        assertEquals("7:45 AM", sundayTwo.start.format())

        val saturdayThree = applied.periods(DayKey.SATURDAY).first { it.periodNumber == 3 }
        assertEquals(winter.timingFor(3).start, saturdayThree.start)
        assertEquals(winter.timingFor(3).end, saturdayThree.end)
    }

    @Test
    fun `apply persists active id profiles and timetable in the same store`() = runTest {
        timetableRepository.save(
            Timetable.empty("Ms. Rao").copy(
                days = DayKey.entries.associateWith {
                    listOf(period(1, "8:00 AM", "8:40 AM"))
                },
            ),
        )
        val profile = TimingProfile(
            id = "summer",
            name = "Summer",
            slots = mapOf(1 to slot("7:10 AM", "7:50 AM")),
        )
        val all = listOf(profile)

        val library = LibraryStore(dataStore)
        val date = LocalDateTime.of(2026, 1, 1, 0, 0)
        library.activate(SavedTimetable("a", "Original", date, date, requireNotNull(timetableStore.read())))

        val result = repository.apply(profile, all)

        assertTrue(result is ProfileRepository.ApplyResult.Applied)
        val applied = (result as ProfileRepository.ApplyResult.Applied).timetable
        assertEquals(profile.id, profileStore.activeId.first())
        assertEquals(all, profileStore.read().entries)
        assertEquals(applied, timetableStore.read())
        assertEquals(applied, library.read().entries.single().data)
        assertEquals(applied, timetableRepository.timetable.value)
    }

    @Test
    fun `deleting the applied profile does not mark the replacement as applied`() = runTest {
        profileStore.saveProfiles(listOf(profile("A", 1), profile("B", 1)))
        profileStore.setActiveId("A")

        assertEquals(ProfileRepository.DeleteResult.Deleted, repository.delete("A"))
        assertEquals(null, profileStore.activeId.first())
    }

    @Test
    fun `invalid time edits leave the saved profile and count intact`() = runTest {
        val saved = profile("valid", 1)
        repository.saveProfiles(listOf(saved), 1)
        val broken = saved.copy(slots = mapOf(1 to slot("10:00 AM", "9:00 AM")))
        val failure = runCatching { repository.saveProfiles(listOf(broken), 2) }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertEquals(listOf(saved), profileStore.read().entries)
        assertEquals(1, settingsStore.periodCount.first())
    }

    @Test
    fun `parseProfilePayload handles all four wrapper forms`() {
        val profile = TimingProfile(
            id = "shared",
            name = "Winter",
            slots = mapOf(
                1 to slot("7:00 AM", "7:40 AM"),
                2 to slot("7:45 AM", "8:25 AM"),
            ),
        )
        val payload = TimingProfileCodec.encode(profile)
        val forms = listOf(
            "jadwal://profile?data=$payload",
            "JADWAL_PROFILE:$payload",
            "https://dariokisumo.github.io/p#$payload",
            profile.toJson().toString(),
        )

        for (raw in forms) {
            val parsed = PeriodTimingsViewModel.parseProfilePayload(raw)
            assertNotNull(raw, parsed)
            assertEquals("Winter", parsed!!.name)
            assertEquals(profile.slots, parsed.slots)
        }
    }

    private fun period(number: Int, start: String, end: String): Period = Period(
        periodNumber = number,
        subject = "MATHEMATICS",
        classroom = "CL 4",
        start = requireNotNull(MinuteOfDay.parse(start)),
        end = requireNotNull(MinuteOfDay.parse(end)),
    )

    private fun slot(start: String, end: String): TimingSlot = TimingSlot(
        requireNotNull(MinuteOfDay.parse(start)),
        requireNotNull(MinuteOfDay.parse(end)),
    )

    private fun profile(id: String, count: Int): TimingProfile = TimingProfile(
        id = id,
        name = id,
        slots = (1..count).associateWith { slot("8:00 AM", "8:40 AM") },
    )
}
