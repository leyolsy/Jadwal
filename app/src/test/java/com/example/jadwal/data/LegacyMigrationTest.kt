package com.example.jadwal.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.jadwal.data.legacy.LegacyMigration
import com.example.jadwal.data.legacy.LegacyPrefsReader
import com.example.jadwal.domain.DayKey
import java.io.File
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import org.w3c.dom.Element
import org.w3c.dom.Node

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LegacyMigrationTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val app get() = RuntimeEnvironment.getApplication()
    private val fixtureValues by lazy { readFixtureValues() }

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var legacyPrefs: SharedPreferences
    private var fixtureXmlUsed = false

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "migrate-${UUID.randomUUID()}.preferences_pb") },
        )

        val sharedPrefsDir = File(app.dataDir, "shared_prefs").apply { mkdirs() }
        val target = File(sharedPrefsDir, "${LegacyPrefsReader.PREFS_NAME}.xml")
        target.delete()
        val fixture = checkNotNull(javaClass.classLoader?.getResourceAsStream(FIXTURE_RESOURCE)) {
            "Missing test fixture $FIXTURE_RESOURCE"
        }
        fixture.use { input -> target.outputStream().use { input.copyTo(it) } }

        legacyPrefs = app.getSharedPreferences(LegacyPrefsReader.PREFS_NAME, Context.MODE_PRIVATE)
        fixtureXmlUsed = fixtureWasLoaded()
        if (!fixtureXmlUsed) {
            seedThroughApi()
        }
        println("LegacyMigrationTest fixture source: ${if (fixtureXmlUsed) "shared_prefs XML" else "SharedPreferences API fallback"}")
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `migrates every legacy value under its StoreKeys name`() = runBlocking {
        val result = migration().run()

        assertTrue("was $result", result is LegacyMigration.Result.Completed)
        val completed = result as LegacyMigration.Result.Completed
        assertEquals(
            listOf(
                StoreKeys.TIMETABLE_JSON,
                StoreKeys.THEME_MODE,
                StoreKeys.ACCENT_NAME,
                StoreKeys.PERIOD_COUNT,
                StoreKeys.TIMING_PROFILES,
                StoreKeys.ACTIVE_TIMING_PROFILE_ID,
                StoreKeys.SAVED_TIMETABLES_LIBRARY,
                StoreKeys.ACTIVE_SAVED_TIMETABLE_ID,
                StoreKeys.LAST_GITHUB_UPDATE_CHECK_TIME,
                StoreKeys.finishedOverrides(DayKey.SATURDAY),
            ),
            completed.migrated,
        )
        assertEquals(emptyList<String>(), completed.skippedExisting)
        assertEquals(emptyList<String>(), completed.quarantined)

        val stored = dataStore.data.first()
        assertEquals(fixtureString("flutter.timetable_json").trim(), stored[stringPreferencesKey(StoreKeys.TIMETABLE_JSON)])
        assertEquals("dark", stored[stringPreferencesKey(StoreKeys.THEME_MODE)])
        assertEquals("gold", stored[stringPreferencesKey(StoreKeys.ACCENT_NAME)])
        assertEquals(11, stored[intPreferencesKey(StoreKeys.PERIOD_COUNT)])
        assertEquals(fixtureString("flutter.timing_profiles").trim(), stored[stringPreferencesKey(StoreKeys.TIMING_PROFILES)])
        assertEquals("p1", stored[stringPreferencesKey(StoreKeys.ACTIVE_TIMING_PROFILE_ID)])
        val library = stored[stringPreferencesKey(StoreKeys.SAVED_TIMETABLES_LIBRARY)]
        assertEquals(fixtureString("flutter.saved_timetables_library"), library)
        assertTrue(
            "numeric epoch timestamps must survive (§7.8-1)",
            library != null && library.contains("\"createdAt\":1700000000000"),
        )
        assertEquals("1700000000000", stored[stringPreferencesKey(StoreKeys.ACTIVE_SAVED_TIMETABLE_ID)])
        assertEquals(1_700_000_123_456L, stored[longPreferencesKey(StoreKeys.LAST_GITHUB_UPDATE_CHECK_TIME)])
        assertEquals("[1,2,3.5,4]", stored[stringPreferencesKey(StoreKeys.finishedOverrides(DayKey.SATURDAY))])
        assertEquals(true, stored[booleanPreferencesKey(StoreKeys.LEGACY_PREFS_V1)])

        for (key in completed.migrated) {
            assertFalse("$key should be removed from the legacy file", legacyPrefs.contains("flutter.$key"))
        }
        assertTrue(legacyPrefs.contains("flutter.widget_data"))
        assertTrue(legacyPrefs.contains("flutter.timetable_loaded"))
        assertTrue(legacyPrefs.contains("flutter.dismissed_clipboard_hashes"))
        assertTrue(legacyPrefs.contains("flutter.some_unknown_key"))
        assertEquals("leave-me", legacyPrefs.getString("plain_key", null))
    }

    @Test
    fun `second run is a no-op`() = runBlocking {
        val migration = migration()
        assertTrue(migration.run() is LegacyMigration.Result.Completed)
        val storeBefore = dataStore.data.first().asMap()
        val prefsBefore = legacyPrefs.all.toMap()

        assertEquals(LegacyMigration.Result.AlreadyDone, migration.run())

        assertEquals(storeBefore, dataStore.data.first().asMap())
        assertEquals(prefsBefore, legacyPrefs.all.toMap())
    }

    @Test
    fun `corrupt timetable is quarantined and the rest still migrates`() = runBlocking {
        legacyPrefs.edit().putString("flutter.timetable_json", "{not json").commit()

        val result = migration().run()

        assertTrue("was $result", result is LegacyMigration.Result.Completed)
        val completed = result as LegacyMigration.Result.Completed
        assertEquals(listOf(StoreKeys.TIMETABLE_JSON), completed.quarantined)

        val stored = dataStore.data.first()
        assertNull(stored[stringPreferencesKey(StoreKeys.TIMETABLE_JSON)])
        assertEquals("dark", stored[stringPreferencesKey(StoreKeys.THEME_MODE)])
        assertEquals(11, stored[intPreferencesKey(StoreKeys.PERIOD_COUNT)])
        assertEquals(true, stored[booleanPreferencesKey(StoreKeys.LEGACY_PREFS_V1)])

        assertEquals("{not json", legacyPrefs.getString("flutter.timetable_json", null))
    }

    @Test
    fun `existing DataStore value wins and its legacy key is cleared`() = runBlocking {
        dataStore.edit { it[stringPreferencesKey(StoreKeys.THEME_MODE)] = "light" }

        val result = migration().run()

        assertTrue("was $result", result is LegacyMigration.Result.Completed)
        val completed = result as LegacyMigration.Result.Completed
        assertEquals(listOf(StoreKeys.THEME_MODE), completed.skippedExisting)
        assertEquals("light", dataStore.data.first()[stringPreferencesKey(StoreKeys.THEME_MODE)])
        assertFalse(legacyPrefs.contains("flutter.theme_mode"))
        assertEquals(true, dataStore.data.first()[booleanPreferencesKey(StoreKeys.LEGACY_PREFS_V1)])
    }

    @Test
    fun `no legacy values writes only the marker`() = runBlocking {
        legacyPrefs.edit().clear().commit()

        assertEquals(LegacyMigration.Result.NothingToMigrate, migration().run())

        val stored = dataStore.data.first().asMap()
        assertEquals(setOf(booleanPreferencesKey(StoreKeys.LEGACY_PREFS_V1)), stored.keys)
        assertEquals(true, stored[booleanPreferencesKey(StoreKeys.LEGACY_PREFS_V1)])
        assertTrue(legacyPrefs.all.isEmpty())
    }

    private fun migration() = LegacyMigration(LegacyPrefsReader(app), dataStore)

    private fun fixtureString(name: String): String = fixtureValues.getValue(name) as String

    private fun fixtureWasLoaded(): Boolean {
        val values = fixtureValues
        return legacyPrefs.getString("flutter.theme_mode", null) == values["flutter.theme_mode"] &&
            legacyPrefs.getString("flutter.timetable_json", null) == values["flutter.timetable_json"] &&
            legacyPrefs.getLong("flutter.period_count", -1L) == values["flutter.period_count"]
    }

    /** Robolectric may cache the prefs file across tests, so seed identical values through the API if needed. */
    private fun seedThroughApi() {
        val editor = legacyPrefs.edit().clear()
        for ((name, value) in fixtureValues) {
            when (value) {
                is String -> editor.putString(name, value)
                is Long -> editor.putLong(name, value)
                is Int -> editor.putInt(name, value)
                is Boolean -> editor.putBoolean(name, value)
            }
        }
        assertTrue("Could not seed legacy preferences", editor.commit())
    }

    private fun readFixtureValues(): Map<String, Any> {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream(FIXTURE_RESOURCE)) {
            "Missing test fixture $FIXTURE_RESOURCE"
        }
        val document = stream.use {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it)
        }
        val nodes = document.getElementsByTagName("map").item(0).childNodes
        val values = linkedMapOf<String, Any>()
        for (index in 0 until nodes.length) {
            val node = nodes.item(index)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val element = node as Element
            val name = element.getAttribute("name")
            when (element.tagName) {
                "string" -> values[name] = element.textContent
                "long" -> values[name] = element.getAttribute("value").toLong()
                "int" -> values[name] = element.getAttribute("value").toInt()
                "boolean" -> values[name] = element.getAttribute("value").toBoolean()
            }
        }
        return values
    }

    private companion object {
        const val FIXTURE_RESOURCE = "legacy/FlutterSharedPreferences.xml"
    }
}
