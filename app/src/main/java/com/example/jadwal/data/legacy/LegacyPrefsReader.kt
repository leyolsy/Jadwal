package com.example.jadwal.data.legacy

import android.content.Context
import com.example.jadwal.data.StoreKeys
import com.example.jadwal.domain.DayKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reader for the Flutter `shared_preferences` file left by a previous Jadwal
 * build (sketch §4.4). Every key there is `flutter.`-prefixed; this snapshot
 * exposes the stripped names. [read] never writes.
 */
class LegacyPrefsReader(context: Context) {
    private val appContext = context.applicationContext

    data class Snapshot(
        val values: Map<String, Any?>,
        val ignored: Set<String>,
        val unknown: Set<String>,
    )

    suspend fun read(): Snapshot = withContext(Dispatchers.IO) {
        val all = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).all
        val values = linkedMapOf<String, Any?>()
        val ignored = linkedSetOf<String>()
        val unknown = linkedSetOf<String>()
        for ((rawKey, value) in all) {
            if (!rawKey.startsWith(PREFIX)) continue
            val key = rawKey.substring(PREFIX.length)
            when (key) {
                in migratedKeys -> values[key] = value
                in ignoredKeys -> ignored += key
                else -> unknown += key
            }
        }
        Snapshot(values, ignored, unknown)
    }

    /** Removes the `flutter.`-prefixed form of [keys] only. */
    suspend fun clear(keys: Collection<String>) {
        withContext(Dispatchers.IO) {
            val editor = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            for (key in keys) editor.remove(PREFIX + key)
            editor.commit()
        }
    }

    internal companion object {
        const val PREFS_NAME = "FlutterSharedPreferences"
        private const val PREFIX = "flutter."

        /** Insertion-ordered so migration reports keys deterministically. */
        val migratedKeys: Set<String> = linkedSetOf(
            StoreKeys.TIMETABLE_JSON,
            StoreKeys.THEME_MODE,
            StoreKeys.ACCENT_NAME,
            StoreKeys.PERIOD_COUNT,
            StoreKeys.TIMING_PROFILES,
            StoreKeys.ACTIVE_TIMING_PROFILE_ID,
            StoreKeys.SAVED_TIMETABLES_LIBRARY,
            StoreKeys.ACTIVE_SAVED_TIMETABLE_ID,
            StoreKeys.LAST_GITHUB_UPDATE_CHECK_TIME,
        ).apply {
            DayKey.entries.mapTo(this) { StoreKeys.finishedOverrides(it) }
        }

        /** Dropped by design: presence of the timetable replaces the flag (D6). */
        val ignoredKeys: Set<String> = setOf(
            "timetable_loaded",
            "widget_data",
            StoreKeys.DISMISSED_CLIPBOARD_HASHES,
        )
    }
}
