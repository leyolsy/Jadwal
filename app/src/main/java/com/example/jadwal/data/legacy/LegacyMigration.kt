package com.example.jadwal.data.legacy

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.jadwal.data.StoreKeys
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.TimetableValidator
import com.example.jadwal.domain.ValidationResult
import kotlin.math.floor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONException

/**
 * One-shot migration of the Flutter `StorageService` blobs into DataStore
 * (analyzed_plan §Phase 3.6). Invalid blobs stay in the legacy file untouched
 * after the marker is written, so nothing is lost and nothing crashes: a corrupt
 * `timetable_json` simply leaves the app on Setup.
 */
class LegacyMigration(
    private val reader: LegacyPrefsReader,
    private val dataStore: DataStore<Preferences>,
) {
    sealed interface Result {
        data object AlreadyDone : Result
        data object NothingToMigrate : Result
        data class Completed(
            val migrated: List<String>,
            val skippedExisting: List<String>,
            val quarantined: List<String>,
        ) : Result
    }

    private val mutex = Mutex()
    private val marker = booleanPreferencesKey(StoreKeys.LEGACY_PREFS_V1)
    private val overrideKeys = DayKey.entries.mapTo(hashSetOf()) { StoreKeys.finishedOverrides(it) }

    suspend fun run(): Result = mutex.withLock {
        if (dataStore.data.first().contains(marker)) {
            return@withLock Result.AlreadyDone
        }

        val snapshot = reader.read()
        if (snapshot.values.isEmpty()) {
            dataStore.edit { it[marker] = true }
            return@withLock Result.NothingToMigrate
        }

        val pending = linkedMapOf<String, Pending>()
        val quarantined = mutableListOf<String>()
        for (key in LegacyPrefsReader.migratedKeys) {
            if (!snapshot.values.containsKey(key)) continue
            val entry = normalize(key, snapshot.values[key])
            if (entry == null) quarantined += key else pending[key] = entry
        }

        val migrated = mutableListOf<String>()
        val skippedExisting = mutableListOf<String>()
        dataStore.edit { prefs ->
            for ((key, entry) in pending) {
                if (prefs.contains(entry.prefKey)) {
                    skippedExisting += key
                } else {
                    prefs.write(entry.prefKey, entry.value)
                    migrated += key
                }
            }
            prefs[marker] = true
        }

        reader.clear(migrated + skippedExisting)
        Result.Completed(migrated.toList(), skippedExisting.toList(), quarantined.toList())
    }

    /** Returns null when [raw] cannot be trusted; the caller quarantines the key. */
    private fun normalize(key: String, raw: Any?): Pending? = when (key) {
        StoreKeys.TIMETABLE_JSON -> stringTarget(key, raw) {
            TimetableValidator.validateStored(it) is ValidationResult.Success
        }

        StoreKeys.TIMING_PROFILES,
        StoreKeys.SAVED_TIMETABLES_LIBRARY,
        -> stringTarget(key, raw, ::isJsonArray)

        StoreKeys.THEME_MODE -> stringTarget(key, raw) { it in THEME_MODES }

        StoreKeys.ACCENT_NAME,
        StoreKeys.ACTIVE_TIMING_PROFILE_ID,
        StoreKeys.ACTIVE_SAVED_TIMETABLE_ID,
        -> stringTarget(key, raw)

        StoreKeys.PERIOD_COUNT -> integral(raw)
            ?.takeIf { it in 1L..99L }
            ?.let { Pending(intPreferencesKey(key), it.coerceAtMost(15L).toInt()) }

        StoreKeys.LAST_GITHUB_UPDATE_CHECK_TIME -> integral(raw)
            ?.let { Pending(longPreferencesKey(key), it) }

        else -> if (key in overrideKeys) stringTarget(key, raw, ::isJsonArray) else null
    }

    private fun stringTarget(
        key: String,
        raw: Any?,
        accept: (String) -> Boolean = { true },
    ): Pending? {
        val text = (raw as? String)?.trim() ?: return null
        if (text.isEmpty() || !accept(text)) return null
        return Pending(stringPreferencesKey(key), text)
    }

    private fun isJsonArray(text: String): Boolean = try {
        JSONArray(text)
        true
    } catch (_: JSONException) {
        false
    }

    private fun integral(raw: Any?): Long? {
        val number = raw as? Number ?: return null
        val value = number.toDouble()
        if (!value.isFinite() || value != floor(value)) return null
        return value.toLong()
    }

    private class Pending(val prefKey: Preferences.Key<*>, val value: Any)

    @Suppress("UNCHECKED_CAST")
    private fun MutablePreferences.write(key: Preferences.Key<*>, value: Any) {
        this[key as Preferences.Key<Any>] = value
    }

    private companion object {
        val THEME_MODES = setOf("system", "light", "dark")
    }
}
