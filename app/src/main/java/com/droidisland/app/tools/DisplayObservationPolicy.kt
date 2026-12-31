package com.droidisland.app.tools

import android.provider.Settings
import androidx.annotation.StringRes
import com.droidisland.app.R
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun observedBrightnessPercent(raw: Int?): Int? =
    raw?.takeIf { it in 0..255 }?.let { ((it / 255f) * 100f).roundToInt() }

internal fun observedAnimationScale(raw: Float?): Float? =
    raw?.takeIf { it.isFinite() && it >= 0f }

internal enum class AnimationScaleSetting(val platformKey: String, @StringRes val label: Int) {
    WINDOW(Settings.Global.WINDOW_ANIMATION_SCALE, R.string.display_window_anim),
    TRANSITION(Settings.Global.TRANSITION_ANIMATION_SCALE, R.string.display_transition_anim),
    ANIMATOR(Settings.Global.ANIMATOR_DURATION_SCALE, R.string.display_animator_anim),
}

internal fun requestedAnimationScale(scale: Float): Float? =
    scale.takeIf { it.isFinite() }?.let { ((it * 10f).roundToInt() / 10f).coerceIn(0f, 5f) }

internal fun observedScreenTimeout(raw: Int?): Int? = raw?.takeIf { it > 0 }

internal fun closestTimeoutIndex(steps: List<Int>, observedMs: Int?): Int? =
    observedScreenTimeout(observedMs)?.let { ms ->
        steps.indices.minByOrNull { abs(steps[it].toLong() - ms.toLong()) }
    }

internal fun timeoutValueAtIndex(steps: List<Int>, index: Int): Int? = steps.getOrNull(index)

internal enum class AodAuthority(val namespace: String, val key: String) {
    SECURE("secure", "doze_always_on"),
    OEM("system", "aod_mode"),
}

internal data class AodObservation(val authority: AodAuthority, val enabled: Boolean)

/** An OEM setting is authoritative only when the primary is genuinely absent/unsupported. */
internal fun observeAod(primary: String?, fallback: () -> String?): AodObservation? {
    val authority = if (primary == null || primary == "-1") AodAuthority.OEM else AodAuthority.SECURE
    val enabled = when (if (authority == AodAuthority.OEM) fallback() else primary) {
        "0" -> false
        "1" -> true
        else -> return null
    }
    return AodObservation(authority, enabled)
}

internal fun confirmsAodWrite(authority: AodAuthority, enabled: Boolean, observed: AodObservation?): Boolean =
    observed?.authority == authority && observed.enabled == enabled

internal fun observedNightLightActivation(raw: Int?): Boolean? =
    when (raw) {
        0 -> false
        1 -> true
        else -> null
    }
