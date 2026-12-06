package com.example.jadwal.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.jadwal.domain.DayKey

/**
 * DataStore keys for the legacy `SharedPreferences` blobs (sketch §4.4).
 *
 * `timetable_loaded` and `widget_data` are dropped: the timetable's presence is
 * the loaded flag, and the widget now reads this store at render time (D6).
 * Clipboard dismissals are re-based from Dart `String.hashCode` to SHA-256.
 */
object StoreKeys {
    const val TIMETABLE_JSON = "timetable_json"
    const val THEME_MODE = "theme_mode"
    const val ACCENT_NAME = "accent_name"
    const val PERIOD_COUNT = "period_count"
    const val TIMING_PROFILES = "timing_profiles"
    const val ACTIVE_TIMING_PROFILE_ID = "active_timing_profile_id"
    const val SAVED_TIMETABLES_LIBRARY = "saved_timetables_library"
    const val ACTIVE_SAVED_TIMETABLE_ID = "active_saved_timetable_id"
    const val LAST_GITHUB_UPDATE_CHECK_TIME = "last_github_update_check_time"
    const val PENDING_UPDATE_DOWNLOAD_ID = "pending_update_download_id"
    const val LAST_SCHEDULE_RESULT = "last_schedule_result"
    const val TIME_TRUST_BOOT_COUNT = "time_trust_boot_count"
    const val TIME_TRUST_BOOT_EPOCH_MS = "time_trust_boot_epoch_ms"
    const val TIME_TRUST_ELAPSED_MS = "time_trust_elapsed_ms"
    const val TIME_TAMPERED = "time_tampered"
    const val DISMISSED_CLIPBOARD_HASHES = "dismissed_clipboard_hashes"
    const val OFF_DUTY_DATES = "off_duty_dates"
    const val OFF_DUTY_WEEKDAYS = "off_duty_weekdays"
    const val LEGACY_PREFS_V1 = "legacy_prefs_v1"

    fun finishedOverrides(day: DayKey): String = "finished_overrides_${day.key}"

    /** Raw backup of a blob that could not be parsed before a write replaced it. */
    fun quarantineOf(key: String): String = "quarantine_$key"
}

/**
 * The single Preferences file. `edit {}` commits every key it touches atomically,
 * which fixes the non-atomic three-key save of sketch §7.8-3.
 */
val Context.jadwalDataStore: DataStore<Preferences> by preferencesDataStore(name = "jadwal")
