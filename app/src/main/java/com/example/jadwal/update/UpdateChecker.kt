package com.example.jadwal.update

import com.example.jadwal.data.SettingsStore
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface UpdateCheckResult {
    data class Available(val release: AppRelease) : UpdateCheckResult
    data class UpToDate(val release: AppRelease) : UpdateCheckResult
    data object Cooldown : UpdateCheckResult
    data object Unreachable : UpdateCheckResult
}

/**
 * Offline-resilient GitHub release check (sketch §8.1): at most once per 24 h
 * unless forced, and the cooldown is written only after a successfully parsed release.
 */
class UpdateChecker(
    private val settingsStore: SettingsStore,
    private val currentVersion: () -> String = { APP_VERSION },
    private val fetch: suspend (url: String) -> String? = ::fetchReleaseJson,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend fun check(force: Boolean): UpdateCheckResult {
        if (!force) {
            val lastCheck = settingsStore.readLastUpdateCheckTime()
            if (lastCheck != null && now() - lastCheck < COOLDOWN_MILLIS) {
                return UpdateCheckResult.Cooldown
            }
        }

        val body = try {
            fetch(RELEASES_API_URL)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return UpdateCheckResult.Unreachable

        val release = try {
            ReleaseParser.parse(body, currentVersion())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return UpdateCheckResult.Unreachable
        }

        try {
            settingsStore.markUpdateChecked(now())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A failed cooldown write must not hide a release that was fetched.
        }

        return if (release.isNewer) {
            UpdateCheckResult.Available(release)
        } else {
            UpdateCheckResult.UpToDate(release)
        }
    }

    private companion object {
        const val RELEASES_API_URL = "https://api.github.com/repos/leyolsy/Jadwal/releases/latest"
        const val COOLDOWN_MILLIS = 24L * 60 * 60 * 1000

        /**
         * Mirrors `versionName` in app/build.gradle.kts, the same fallback the
         * source uses when the platform version is unavailable. Pass
         * `BuildConfig.VERSION_NAME` once buildConfig generation is enabled.
         */
        const val APP_VERSION = "3.0.0"
    }
}

/** Body only on HTTP 200; every other outcome is null. */
private suspend fun fetchReleaseJson(url: String): String? = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 6_000
            setRequestProperty("User-Agent", "Jadwal-Android-App")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}
