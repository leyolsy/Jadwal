package com.example.jadwal.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.jadwal.domain.Timetable
import java.time.LocalDateTime
import com.example.jadwal.domain.TimingProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException

private val profilesKey = stringPreferencesKey(StoreKeys.TIMING_PROFILES)
private val activeProfileKey = stringPreferencesKey(StoreKeys.ACTIVE_TIMING_PROFILE_ID)
private val profileQuarantineKey =
    stringPreferencesKey(StoreKeys.quarantineOf(StoreKeys.TIMING_PROFILES))

class ProfileStore(private val dataStore: DataStore<Preferences>) {
    data class Snapshot(val entries: List<TimingProfile>, val corruptRows: Int)

    val profiles: Flow<List<TimingProfile>> =
        dataStore.data.map { decode(it[profilesKey]).entries }

    val activeId: Flow<String?> = dataStore.data.map { it[activeProfileKey] }

    suspend fun read(): Snapshot = decode(dataStore.data.first()[profilesKey])

    suspend fun upsert(profile: TimingProfile) {
        dataStore.edit { preferences ->
            val array = writableArray(preferences)
            var replaced = false
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                if (row.optString("id") == profile.id) {
                    array.put(index, profile.toJson())
                    replaced = true
                    break
                }
            }
            if (!replaced) array.put(profile.toJson())
            preferences[profilesKey] = array.toString()
        }
    }

    suspend fun delete(id: String) {
        dataStore.edit { preferences ->
            val raw = preferences[profilesKey]
            if (raw.isNullOrBlank()) return@edit
            val array = try {
                JSONArray(raw)
            } catch (_: JSONException) {
                preferences[profileQuarantineKey] = raw
                preferences[profilesKey] = JSONArray().toString()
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
                preferences[profilesKey] = array.toString()
                if (preferences[activeProfileKey] == id) preferences.remove(activeProfileKey)
            }
        }
    }

    suspend fun setActiveId(id: String?) {
        dataStore.edit { preferences ->
            if (id == null) {
                preferences.remove(activeProfileKey)
            } else {
                preferences[activeProfileKey] = id
            }
        }
    }

    /** Replaces the whole profile list; an unreadable blob is quarantined first. */
    suspend fun saveProfiles(profiles: List<TimingProfile>) {
        dataStore.edit { preferences -> replaceProfiles(preferences, profiles) }
    }

    /** Profiles and the drafted period count commit together (plan D5). */
    suspend fun saveProfilesAndCount(profiles: List<TimingProfile>, periodCount: Int) {
        require(periodCount in 1..15) { "Period count must be 1..15, was $periodCount" }
        dataStore.edit { preferences ->
            replaceProfiles(preferences, profiles)
            preferences[periodCountKey] = periodCount
        }
    }

    /** Timetable, active profile and profiles commit in one transaction (sketch §7.8-3). */
    suspend fun applyProfile(
        timetable: Timetable,
        profileId: String,
        profiles: List<TimingProfile>,
        periodCount: Int,
    ) {
        require(periodCount in 1..15)
        dataStore.edit { preferences ->
            preferences.writeTimetable(timetable, LocalDateTime.now())
            preferences[periodCountKey] = periodCount
            preferences[activeProfileKey] = profileId
            replaceProfiles(preferences, profiles)
        }
    }

    private fun replaceProfiles(
        preferences: MutablePreferences,
        profiles: List<TimingProfile>,
    ) {
        val raw = preferences[profilesKey]
        if (!raw.isNullOrBlank()) {
            try {
                JSONArray(raw)
            } catch (_: JSONException) {
                preferences[profileQuarantineKey] = raw
            }
        }
        val array = JSONArray()
        for (profile in profiles) array.put(profile.toJson())
        preferences[profilesKey] = array.toString()
    }

    /** Parses for writing, quarantining an unreadable blob instead of destroying it. */
    private fun writableArray(preferences: MutablePreferences): JSONArray {
        val raw = preferences[profilesKey]
        if (raw.isNullOrBlank()) return JSONArray()
        return try {
            JSONArray(raw)
        } catch (_: JSONException) {
            preferences[profileQuarantineKey] = raw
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
        val entries = ArrayList<TimingProfile>(array.length())
        var corruptRows = 0
        for (index in 0 until array.length()) {
            val entry = array.optJSONObject(index)?.let(TimingProfile::fromJson)
            if (entry == null) corruptRows++ else entries += entry
        }
        return Snapshot(entries, corruptRows)
    }
}
