package com.example.jadwal.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.DutySchedule
import java.security.MessageDigest
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException

/** Shared so the profile and timetable writers can persist the count in their own transaction. */
internal val periodCountKey = intPreferencesKey(StoreKeys.PERIOD_COUNT)

/** Scalar preferences: theme, accent, period count, update cooldown, clipboard dismissals, last schedule result. */
class SettingsStore(private val dataStore: DataStore<Preferences>) {
    data class Snapshot(
        val themeMode: String,
        val accentName: String,
        val periodCount: Int,
        val dutySchedule: DutySchedule = DutySchedule(),
    )

    data class TimeTrustState(
        val bootCount: Int?,
        val bootEpochMillis: Long?,
        val elapsedMillis: Long?,
        val tampered: Boolean,
    )

    val themeMode: Flow<String> = dataStore.data.map { it[themeModeKey] ?: DEFAULT_THEME }
    val accentName: Flow<String> = dataStore.data.map { it[accentKey] ?: DEFAULT_ACCENT }
    val periodCount: Flow<Int> = dataStore.data.map { (it[periodCountKey] ?: DEFAULT_PERIOD_COUNT).coerceIn(1, 15) }
    val dutySchedule: Flow<DutySchedule> = dataStore.data.map { decodeDutySchedule(it) }.distinctUntilChanged()
    val lastScheduleResult: Flow<String?> = dataStore.data.map { it[lastScheduleResultKey] }

    /** One DataStore read for the boot gate instead of one collector per scalar. */
    suspend fun read(): Snapshot {
        val preferences = dataStore.data.first()
        return Snapshot(
            themeMode = preferences[themeModeKey] ?: DEFAULT_THEME,
            accentName = preferences[accentKey] ?: DEFAULT_ACCENT,
            periodCount = (preferences[periodCountKey] ?: DEFAULT_PERIOD_COUNT).coerceIn(1, 15),
            dutySchedule = decodeDutySchedule(preferences),
        )
    }

    suspend fun readDutySchedule(): DutySchedule = decodeDutySchedule(dataStore.data.first())

    suspend fun setDutySchedule(schedule: DutySchedule) {
        dataStore.edit { prefs ->
            val dates = schedule.offDates.mapTo(LinkedHashSet()) { it.toString() }
            if (dates.isEmpty()) prefs.remove(offDutyDatesKey) else prefs[offDutyDatesKey] = dates
            val weekdays = schedule.weeklyOffDays.mapTo(LinkedHashSet()) { it.key }
            if (weekdays.isEmpty()) prefs.remove(offDutyWeekdaysKey) else prefs[offDutyWeekdaysKey] = weekdays
        }
    }

    private fun decodeDutySchedule(prefs: Preferences): DutySchedule {
        val dates = prefs[offDutyDatesKey].orEmpty()
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .toSet()
        val weekdays = prefs[offDutyWeekdaysKey].orEmpty()
            .mapNotNull(DayKey::fromKey)
            .toSet()
        return DutySchedule(offDates = dates, weeklyOffDays = weekdays)
    }

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[themeModeKey] = mode }
    }

    suspend fun setAccentName(name: String) {
        dataStore.edit { it[accentKey] = name }
    }

    suspend fun setPeriodCount(count: Int) {
        dataStore.edit { it[periodCountKey] = count }
    }

    suspend fun readLastUpdateCheckTime(): Long? = dataStore.data.first()[lastUpdateCheckKey]

    suspend fun readLastScheduleResult(): String? = dataStore.data.first()[lastScheduleResultKey]

    suspend fun setLastScheduleResult(value: String) {
        dataStore.edit { it[lastScheduleResultKey] = value }
    }

    suspend fun readTimeTrustState(): TimeTrustState {
        val prefs = dataStore.data.first()
        return TimeTrustState(
            bootCount = prefs[timeTrustBootCountKey],
            bootEpochMillis = prefs[timeTrustBootEpochKey],
            elapsedMillis = prefs[timeTrustElapsedKey],
            tampered = prefs[timeTamperedKey] ?: false,
        )
    }

    suspend fun writeTimeTrustState(state: TimeTrustState) {
        dataStore.edit { prefs ->
            if (state.bootCount != null) prefs[timeTrustBootCountKey] = state.bootCount
            else prefs.remove(timeTrustBootCountKey)
            if (state.bootEpochMillis != null) prefs[timeTrustBootEpochKey] = state.bootEpochMillis
            else prefs.remove(timeTrustBootEpochKey)
            if (state.elapsedMillis != null) prefs[timeTrustElapsedKey] = state.elapsedMillis
            else prefs.remove(timeTrustElapsedKey)
            prefs[timeTamperedKey] = state.tampered
        }
    }

    suspend fun markUpdateChecked(epochMillis: Long) {
        dataStore.edit { it[lastUpdateCheckKey] = epochMillis }
    }

    suspend fun readPendingDownloadId(): Long? = dataStore.data.first()[pendingDownloadIdKey]

    suspend fun setPendingDownloadId(id: Long) {
        dataStore.edit { it[pendingDownloadIdKey] = id }
    }

    suspend fun clearPendingDownloadId(id: Long) {
        dataStore.edit { if (it[pendingDownloadIdKey] == id) it.remove(pendingDownloadIdKey) }
    }

    suspend fun readDismissedHashes(): List<String> =
        decodeHashes(dataStore.data.first()[dismissedHashesKey])

    suspend fun isClipboardDismissed(text: String): Boolean =
        sha256Hex(text) in readDismissedHashes()

    suspend fun markClipboardDismissed(text: String) {
        val hash = sha256Hex(text)
        dataStore.edit { preferences ->
            val hashes = decodeHashes(preferences[dismissedHashesKey]).toMutableList()
            if (hash in hashes) return@edit
            hashes += hash
            while (hashes.size > MAX_DISMISSED_HASHES) hashes.removeAt(0)
            // A JSON array keeps insertion order; a Preferences string set would not.
            preferences[dismissedHashesKey] = JSONArray(hashes).toString()
        }
    }

    private fun decodeHashes(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = try {
            JSONArray(raw)
        } catch (_: JSONException) {
            return emptyList()
        }
        val hashes = ArrayList<String>(array.length())
        for (index in 0 until array.length()) {
            (array.opt(index) as? String)?.let(hashes::add)
        }
        return hashes
    }

    private fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xFF
                append(HEX_DIGITS[value ushr 4])
                append(HEX_DIGITS[value and 0x0F])
            }
        }
    }

    private companion object {
        const val DEFAULT_THEME = "system"
        const val DEFAULT_ACCENT = "default"
        const val DEFAULT_PERIOD_COUNT = 9
        const val MAX_DISMISSED_HASHES = 50
        const val HEX_DIGITS = "0123456789abcdef"

        val themeModeKey = stringPreferencesKey(StoreKeys.THEME_MODE)
        val accentKey = stringPreferencesKey(StoreKeys.ACCENT_NAME)
        val lastUpdateCheckKey = longPreferencesKey(StoreKeys.LAST_GITHUB_UPDATE_CHECK_TIME)
        val pendingDownloadIdKey = longPreferencesKey(StoreKeys.PENDING_UPDATE_DOWNLOAD_ID)
        val lastScheduleResultKey = stringPreferencesKey(StoreKeys.LAST_SCHEDULE_RESULT)
        val timeTrustBootCountKey = intPreferencesKey(StoreKeys.TIME_TRUST_BOOT_COUNT)
        val timeTrustBootEpochKey = longPreferencesKey(StoreKeys.TIME_TRUST_BOOT_EPOCH_MS)
        val timeTrustElapsedKey = longPreferencesKey(StoreKeys.TIME_TRUST_ELAPSED_MS)
        val timeTamperedKey = booleanPreferencesKey(StoreKeys.TIME_TAMPERED)
        val dismissedHashesKey = stringPreferencesKey(StoreKeys.DISMISSED_CLIPBOARD_HASHES)
        val offDutyDatesKey = stringSetPreferencesKey(StoreKeys.OFF_DUTY_DATES)
        val offDutyWeekdaysKey = stringSetPreferencesKey(StoreKeys.OFF_DUTY_WEEKDAYS)
    }
}
