package com.example.jadwal.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimetableJson
import com.example.jadwal.domain.TimetableValidator
import com.example.jadwal.domain.ValidationResult
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal val timetableKey = stringPreferencesKey(StoreKeys.TIMETABLE_JSON)

/** Keep the live schedule and its active saved copy in the same edit. */
internal fun MutablePreferences.writeTimetable(timetable: Timetable, updatedAt: LocalDateTime) {
    this[timetableKey] = TimetableJson.write(timetable)
    val id = this[activeSavedTimetableKey] ?: return
    val library = this[savedTimetablesKey] ?: return
    patchActiveLibraryRow(library, id, timetable, updatedAt)?.let { this[savedTimetablesKey] = it }
}

class TimetableStore(
    private val dataStore: DataStore<Preferences>,
    private val clock: () -> LocalDateTime = { LocalDateTime.now() },
) {

    val timetable: Flow<Timetable?> = dataStore.data.map { decode(it[timetableKey]) }

    suspend fun read(): Timetable? = decode(dataStore.data.first()[timetableKey])

    /** Raw blob for the widget, so a corrupt value renders an error instead of "no timetable". */
    suspend fun readRaw(): String? = dataStore.data.first()[timetableKey]

    /**
     * Writes the live timetable and syncs the active library row in one transaction,
     * replacing the source's three non-atomic writes (sketch §7.8-3).
     */
    suspend fun save(timetable: Timetable) {
        write(timetable, periodCount = null)
    }

    /**
     * Same transaction as [save], plus the drafted `period_count` (plan D5). The edit
     * screen's save is one atomic write instead of timetable-then-count.
     */
    suspend fun save(timetable: Timetable, periodCount: Int) {
        require(periodCount in 1..15) { "Period count must be 1..15, was $periodCount" }
        write(timetable, periodCount)
    }

    /** Removes the live timetable, active-library link and per-day overrides; keeps the rest. */
    suspend fun clear() {
        dataStore.edit { preferences ->
            preferences.remove(timetableKey)
            preferences.remove(activeSavedTimetableKey)
            preferences.removeAllOverrides()
        }
    }

    private suspend fun write(timetable: Timetable, periodCount: Int?) {
        dataStore.edit { preferences ->
            preferences.writeTimetable(timetable, clock())
            if (periodCount != null) preferences[periodCountKey] = periodCount
        }
    }

    private fun decode(raw: String?): Timetable? =
        (raw?.let { TimetableValidator.validateStored(it) } as? ValidationResult.Success)?.timetable
}
