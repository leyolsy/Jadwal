package com.example.jadwal.update

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.jadwal.data.SettingsStore
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateCheckerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: SettingsStore

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "test-${UUID.randomUUID()}.preferences_pb") },
        )
        store = SettingsStore(dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun releaseBody(tag: String): String =
        """{"tag_name":"$tag","name":"Jadwal","body":"- note","html_url":"https://example.test","assets":[]}"""

    @Test
    fun `fresh check fetches a newer release and marks the cooldown`() = runTest {
        var clock = 1_000_000L
        var fetches = 0
        val checker = UpdateChecker(
            settingsStore = store,
            currentVersion = { "2.10.8" },
            fetch = { fetches++; releaseBody("v2.10.9") },
            now = { clock },
        )

        val result = checker.check(force = false)

        assertTrue(result is UpdateCheckResult.Available)
        assertEquals("v2.10.9", (result as UpdateCheckResult.Available).release.tagName)
        assertEquals(1, fetches)
        assertEquals(clock, store.readLastUpdateCheckTime())
    }

    @Test
    fun `an equal version is up to date`() = runTest {
        val checker = UpdateChecker(
            settingsStore = store,
            currentVersion = { "2.10.8" },
            fetch = { releaseBody("v2.10.8") },
        )

        assertTrue(checker.check(force = true) is UpdateCheckResult.UpToDate)
    }

    @Test
    fun `cooldown blocks a non forced check for 24 hours`() = runTest {
        var clock = 1_000_000L
        var fetches = 0
        val checker = UpdateChecker(
            settingsStore = store,
            currentVersion = { "2.10.8" },
            fetch = { fetches++; releaseBody("v2.10.9") },
            now = { clock },
        )
        store.markUpdateChecked(clock)

        clock += 23L * 60 * 60 * 1000
        assertEquals(UpdateCheckResult.Cooldown, checker.check(force = false))
        assertEquals(0, fetches)

        clock += 2L * 60 * 60 * 1000
        assertTrue(checker.check(force = false) is UpdateCheckResult.Available)
        assertEquals(1, fetches)
    }

    @Test
    fun `force ignores the cooldown`() = runTest {
        var clock = 1_000_000L
        val checker = UpdateChecker(
            settingsStore = store,
            currentVersion = { "2.10.8" },
            fetch = { releaseBody("v2.10.9") },
            now = { clock },
        )
        store.markUpdateChecked(clock)

        assertTrue(checker.check(force = true) is UpdateCheckResult.Available)
    }

    @Test
    fun `network failure is unreachable and leaves the cooldown unset`() = runTest {
        val checker = UpdateChecker(
            settingsStore = store,
            currentVersion = { "2.10.8" },
            fetch = { null },
        )

        assertEquals(UpdateCheckResult.Unreachable, checker.check(force = false))
        assertNull(store.readLastUpdateCheckTime())
    }

    @Test
    fun `malformed responses allow an immediate automatic retry`() = runTest {
        val clock = 1_000_000L
        var response = "not json"
        val checker = UpdateChecker(
            settingsStore = store,
            currentVersion = { "2.10.8" },
            fetch = { response },
            now = { clock },
        )

        assertEquals(UpdateCheckResult.Unreachable, checker.check(force = false))
        assertNull(store.readLastUpdateCheckTime())
        response = "{}"
        assertEquals(UpdateCheckResult.Unreachable, checker.check(force = false))
        assertNull(store.readLastUpdateCheckTime())
        response = releaseBody("v2.10.9")
        assertTrue(checker.check(force = false) is UpdateCheckResult.Available)
        assertEquals(clock, store.readLastUpdateCheckTime())
    }
}
