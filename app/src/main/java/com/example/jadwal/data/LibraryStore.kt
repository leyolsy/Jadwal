package com.example.jadwal.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.jadwal.domain.IsoTime
import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimetableJson
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException

internal val savedTimetablesKey = stringPreferencesKey(StoreKeys.SAVED_TIMETABLES_LIBRARY)
internal val activeSavedTimetableKey = stringPreferencesKey(StoreKeys.ACTIVE_SAVED_TIMETABLE_ID)
private val libraryQuarantineKey =
    stringPreferencesKey(StoreKeys.quarantineOf(StoreKeys.SAVED_TIMETABLES_LIBRARY))

class LibraryStore(private val dataStore: DataStore<Preferences>) {
    data class Snapshot(val entries: List<SavedTimetable>, val corruptRows: Int)

    val library: Flow<List<SavedTimetable>> =
        dataStore.data.map { decode(it[savedTimetablesKey]).entries }

    val activeId: Flow<String?> = dataStore.data.map { it[activeSavedTimetableKey] }

    suspend fun read(): Snapshot = decode(dataStore.data.first()[savedTimetablesKey])

    suspend fun upsert(entry: SavedTimetable) {
        dataStore.edit { preferences ->
            val array = writableArray(preferences)
            var replaced = false
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                if (row.optString("id") == entry.id) {
                    array.put(index, entry.toJson())
                    replaced = true
                    break
                }
            }
            if (!replaced) array.put(entry.toJson())
            preferences[savedTimetablesKey] = array.toString()
        }
    }

    suspend fun delete(id: String) {
        dataStore.edit { preferences ->
            val raw = preferences[savedTimetablesKey]
            if (raw.isNullOrBlank()) return@edit
            val array = try {
                JSONArray(raw)
            } catch (_: JSONException) {
                preferences[libraryQuarantineKey] = raw
                preferences[savedTimetablesKey] = JSONArray().toString()
                return@edit
            }
            var removed = false
            for (index in array.length() - 1 downTo 0) {
                val row = array.optJSONObject(index) ?: continue
                if (row.optString("id") == id) {
                    array.remove(index)
                    removed = true
                }
            }
            if (removed) {
                preferences[savedTimetablesKey] = array.toString()
                val wasActive = preferences[activeSavedTimetableKey] == id
                preferences.forgetSavedCompletions(id, remainsLive = wasActive)
                if (wasActive) preferences.remove(activeSavedTimetableKey)
            }
        }
    }

    suspend fun setActiveId(id: String?) {
        dataStore.edit { preferences ->
            if (id == null) {
                preferences.remove(activeSavedTimetableKey)
            } else {
                preferences[activeSavedTimetableKey] = id
            }
        }
    }

    /**
     * Patches or inserts [entry], marks it active and writes the live timetable in
     * one transaction. Completions are scoped to the active saved id.
     */
    suspend fun activate(entry: SavedTimetable) {
        dataStore.edit { preferences ->
            val array = writableArray(preferences)
            var replaced = false
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                if (row.optString("id") == entry.id) {
                    array.put(index, entry.toJson())
                    replaced = true
                    break
                }
            }
            if (!replaced) array.put(entry.toJson())
            preferences[savedTimetablesKey] = array.toString()
            preferences[activeSavedTimetableKey] = entry.id
            preferences[stringPreferencesKey(StoreKeys.TIMETABLE_JSON)] =
                TimetableJson.write(entry.data)
        }
    }

    /** Parses for writing, quarantining an unreadable blob instead of destroying it. */
    private fun writableArray(preferences: MutablePreferences): JSONArray {
        val raw = preferences[savedTimetablesKey]
        if (raw.isNullOrBlank()) return JSONArray()
        return try {
            JSONArray(raw)
        } catch (_: JSONException) {
            preferences[libraryQuarantineKey] = raw
            JSONArray()
        }
    }

    private fun decode(raw: String?): Snapshot {
        if (raw.isNullOrBlank()) return Snapshot(emptyList(), 0)
        val array = try {
            JSONArray(raw)
        } catch (_: JSONException) {
            return Snapshot(emptyList(), 1)
        }
        val entries = ArrayList<SavedTimetable>(array.length())
        var corruptRows = 0
        for (index in 0 until array.length()) {
            val entry = array.optJSONObject(index)?.let(SavedTimetable::fromJson)
            if (entry == null) corruptRows++ else entries += entry
        }
        return Snapshot(entries, corruptRows)
    }
}

/**
 * Rewrites the row matching [activeId] with [timetable] and [updatedAt], leaving
 * every other row and unknown fields in place. Returns null when the blob is not
 * a JSON array or no row matches, so the caller leaves the library untouched.
 */
internal fun patchActiveLibraryRow(
    raw: String,
    activeId: String,
    timetable: Timetable,
    updatedAt: LocalDateTime,
): String? {
    val array = try {
        JSONArray(raw)
    } catch (_: JSONException) {
        return null
    }
    for (index in 0 until array.length()) {
        val row = array.optJSONObject(index) ?: continue
        if (row.optString("id") != activeId) continue
        row.put("data", TimetableJson.toJsonObject(timetable))
        row.put("updatedAt", IsoTime.format(updatedAt))
        return array.toString()
    }
    return null
}
