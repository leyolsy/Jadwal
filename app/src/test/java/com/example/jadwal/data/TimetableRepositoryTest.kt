package com.example.jadwal.data

import android.app.AlarmManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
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
import org.junit.Assert.assertNull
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
class TimetableRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var storeScope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var context: Context
    private lateinit var timetableStore: TimetableStore
    private lateinit var overrideStore: OverrideStore
    private lateinit var settingsStore: SettingsStore
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var repository: TimetableRepository

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        storeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { File(tempFolder.root, "repo-${UUID.randomUUID()}.preferences_pb") },
        )
        timetableStore = TimetableStore(dataStore)
        overrideStore = OverrideStore(dataStore)
        settingsStore = SettingsStore(dataStore)
        settingsRepository = SettingsRepository(settingsStore, storeScope)
        repository = TimetableRepository(
            timetableStore = timetableStore,
            overrideStore = overrideStore,
            settingsRepository = settingsRepository,
            scheduler = NotificationScheduler(
                context = context,
                timetableStore = timetableStore,
                settingsStore = settingsStore,
                alarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java)),
            ),
            widgetRefresher = WidgetRefresher(context),
            scope = storeScope,
        )
    }

    @After
    fun tearDown() {
        storeScope.cancel()
    }

    @Test
    fun `save clear overrides and period count round trip`() = runTest {
        repository.load()
        assertNull(repository.timetable.value)
        assertEquals(9, repository.periodCount.value)

        val timetable = Timetable(
            teacher = "Ms. Rao",
            days = DayKey.entries.associateWith { day ->
                if (day == DayKey.MONDAY) {
                    listOf(
                        Period(
                            periodNumber = 1,
                            subject = "MATHEMATICS",
                            classroom = "CL 4",
                            start = MinuteOfDay.of(7 * 60 + 20),
                            end = MinuteOfDay.of(8 * 60 + 5),
                        ),
                    )
                } else {
                    emptyList()
                }
            },
        )

        repository.save(timetable)
        assertEquals(timetable, repository.timetable.value)
        assertEquals(timetable, timetableStore.read())

        val date = java.time.LocalDate.now()
        repository.toggleFinished(date, null, 1)
        assertEquals(setOf(1), repository.finishedPeriods.first().on(date))
        assertEquals(setOf(1), overrideStore.active.first().on(date))

        repository.setPeriodCount(12)
        assertEquals(12, repository.periodCount.value)
        assertEquals(12, settingsStore.periodCount.first())

        repository.clear()
        assertNull(repository.timetable.value)
        assertNull(timetableStore.read())
        assertEquals(emptySet<Int>(), repository.finishedPeriods.first().on(date))
        assertEquals(emptySet<Int>(), overrideStore.active.first().on(date))
    }
}
