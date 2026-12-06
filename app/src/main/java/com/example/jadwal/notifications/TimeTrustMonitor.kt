package com.example.jadwal.notifications

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.example.jadwal.data.SettingsStore
import kotlin.math.abs

enum class TimeCheckTrigger { RECONCILE, ALARM_FIRE, TIME_CHANGE, BOOT }

interface SystemTimeProbe {
    fun isAutoTimeEnabled(): Boolean
    fun currentTimeMillis(): Long
    fun elapsedRealtimeMillis(): Long
    fun bootCount(): Int
}

internal class AndroidSystemTimeProbe(context: Context) : SystemTimeProbe {
    private val resolver = context.applicationContext.contentResolver

    override fun isAutoTimeEnabled(): Boolean =
        Settings.Global.getInt(resolver, Settings.Global.AUTO_TIME, 1) == 1

    override fun currentTimeMillis(): Long = System.currentTimeMillis()

    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int =
        Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1)
}

/**
 * Detects manual phone time changes under the hood using Android's automatic-time
 * flag plus monotonic boot-epoch drift (`currentTimeMillis - elapsedRealtime`).
 *
 * When manual time or an unexpected clock jump is detected, notifications remain
 * paused until automatic time is enabled and the clock is back in sync (or a clean
 * boot runs with automatic time enabled).
 */
class TimeTrustMonitor internal constructor(
    private val settingsStore: SettingsStore,
    private val probe: SystemTimeProbe,
) {
    suspend fun isTrusted(trigger: TimeCheckTrigger): Boolean {
        val autoTime = probe.isAutoTimeEnabled()
        val nowMs = probe.currentTimeMillis()
        val elapsedMs = probe.elapsedRealtimeMillis()
        val bootCount = probe.bootCount()
        val currentBootEpochMs = nowMs - elapsedMs
        val prev = settingsStore.readTimeTrustState()

        val isNewBoot = trigger == TimeCheckTrigger.BOOT ||
            (prev.bootCount != null && bootCount > 0 && prev.bootCount > 0 && bootCount != prev.bootCount) ||
            (prev.elapsedMillis != null && elapsedMs < prev.elapsedMillis)

        if (!autoTime) {
            settingsStore.writeTimeTrustState(
                SettingsStore.TimeTrustState(
                    bootCount = if (isNewBoot) bootCount.takeIf { it > 0 } else (prev.bootCount ?: bootCount.takeIf { it > 0 }),
                    bootEpochMillis = if (isNewBoot) null else prev.bootEpochMillis,
                    elapsedMillis = elapsedMs,
                    tampered = true,
                ),
            )
            return false
        }

        if (isNewBoot || prev.bootEpochMillis == null) {
            settingsStore.writeTimeTrustState(
                SettingsStore.TimeTrustState(
                    bootCount = bootCount.takeIf { it > 0 },
                    bootEpochMillis = currentBootEpochMs,
                    elapsedMillis = elapsedMs,
                    tampered = false,
                ),
            )
            return true
        }

        val drift = abs(currentBootEpochMs - prev.bootEpochMillis)
        val withinTolerance = drift <= DRIFT_TOLERANCE_MS

        if (prev.tampered) {
            if (withinTolerance) {
                settingsStore.writeTimeTrustState(
                    SettingsStore.TimeTrustState(
                        bootCount = bootCount.takeIf { it > 0 } ?: prev.bootCount,
                        bootEpochMillis = currentBootEpochMs,
                        elapsedMillis = elapsedMs,
                        tampered = false,
                    ),
                )
                return true
            }
            settingsStore.writeTimeTrustState(prev.copy(elapsedMillis = elapsedMs))
            return false
        }

        val prevWallMs = prev.bootEpochMillis + (prev.elapsedMillis ?: 0L)
        val rtcRecovered = prevWallMs < MIN_VALID_EPOCH_MS && nowMs >= MIN_VALID_EPOCH_MS

        if (withinTolerance || rtcRecovered) {
            settingsStore.writeTimeTrustState(
                SettingsStore.TimeTrustState(
                    bootCount = bootCount.takeIf { it > 0 } ?: prev.bootCount,
                    bootEpochMillis = if (rtcRecovered) currentBootEpochMs else prev.bootEpochMillis,
                    elapsedMillis = elapsedMs,
                    tampered = false,
                ),
            )
            return true
        }

        settingsStore.writeTimeTrustState(
            prev.copy(
                elapsedMillis = elapsedMs,
                tampered = true,
            ),
        )
        return false
    }

    companion object {
        internal const val DRIFT_TOLERANCE_MS = 2 * 60_000L

        // 2024-01-01T00:00:00Z: distinguishes an uninitialized 1970 RTC getting its first NTP fix.
        private const val MIN_VALID_EPOCH_MS = 1_704_067_200_000L
    }
}
