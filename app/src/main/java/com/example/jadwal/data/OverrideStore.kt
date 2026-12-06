package com.example.jadwal.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val FINISHED_PREFIX = "finished_overrides_"
private val finishedDateKey = longPreferencesKey("${FINISHED_PREFIX}epoch_day")

private fun finishedKey(savedId: String?) = stringSetPreferencesKey(
    if (savedId == null) "${FINISHED_PREFIX}live" else "${FINISHED_PREFIX}saved_$savedId",
)

internal fun MutablePreferences.removeAllOverrides() {
    asMap().keys.filter { it.name.startsWith(FINISHED_PREFIX) }.forEach { remove(it) }
}

/** If the deleted saved entry stays on Home, its completions belong to the live copy. */
internal fun MutablePreferences.forgetSavedCompletions(id: String, remainsLive: Boolean) {
    val periods = remove(finishedKey(id))
    if (remainsLive) {
        val live = finishedKey(null)
        if (periods == null) remove(live) else this[live] = periods
    }
}

data class FinishedPeriods(
    val savedId: String?,
    private val epochDay: Long?,
    private val periods: Set<Int>,
) {
    fun on(date: LocalDate): Set<Int> = if (epochDay == date.toEpochDay()) periods else emptySet()
}

/** Undated weekday-only marks from older versions have no trustworthy date and expire. */
class OverrideStore(
    private val dataStore: DataStore<Preferences>,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    val active: Flow<FinishedPeriods> = dataStore.data.map { prefs ->
        val savedId = prefs[activeSavedTimetableKey]
        val periods = prefs[finishedKey(savedId)].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        FinishedPeriods(savedId, prefs[finishedDateKey], periods)
    }.distinctUntilChanged()

    suspend fun toggle(date: LocalDate, savedId: String?, periodNumber: Int) {
        dataStore.edit { prefs ->
            if (date != today() || prefs[activeSavedTimetableKey] != savedId || prefs[timetableKey] == null) {
                return@edit
            }
            if (prefs[finishedDateKey] != date.toEpochDay()) {
                prefs.removeAllOverrides()
                prefs[finishedDateKey] = date.toEpochDay()
            }
            val key = finishedKey(savedId)
            val periods = prefs[key].orEmpty().toMutableSet()
            val number = periodNumber.toString()
            if (!periods.remove(number)) periods.add(number)
            if (periods.isEmpty()) prefs.remove(key) else prefs[key] = periods
        }
    }
}
