package com.example.jadwal.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Durations and curves from plan §2.4. Compose already scales these by the system
 * animator duration scale; [animationsEnabled] exists for the loops (sheen, wave,
 * breathing dot) that must be skipped entirely under reduced motion.
 */
object Motion {
    const val pressMs = 100
    const val chipMs = 200
    const val modeChipMs = 150
    const val progressFillMs = 600
    const val waveLoopMs = 2000
    const val sheenLoopMs = 4000
    const val breathingLoopMs = 3000
    const val setupTransitionMs = 350
    const val setupScrollMs = 400
    const val dayPageMs = 250
    const val statusTickMs = 15_000L

    const val pressScale = 0.98f
    const val sheenFrom = -0.3f
    const val sheenTo = 1.3f

    /** cubic-bezier(0.215, 0.61, 0.355, 1) — CSS ease-out-cubic. */
    val easeOutCubic: Easing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)

    /** cubic-bezier(0.645, 0.045, 0.355, 1) — CSS ease-in-out-cubic. */
    val easeInOutCubic: Easing = CubicBezierEasing(0.645f, 0.045f, 0.355f, 1f)
    val easeInOut: Easing = FastOutSlowInEasing

    // shortcut: animator scale is read once per composition and not observed;
    // upgrade if reduced motion ever becomes an in-app toggle.
    @Composable
    fun animationsEnabled(): Boolean {
        val context = LocalContext.current
        val scale = remember(context) {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }
        return scale > 0f
    }
}
