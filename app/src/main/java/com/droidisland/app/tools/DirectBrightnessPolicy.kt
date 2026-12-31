package com.droidisland.app.tools

/** Direct-only callers differ in rounding and whether changing adaptive mode is allowed. */
internal sealed interface DirectBrightnessRequest {
    data class TaskPercent(val percent: Int) : DirectBrightnessRequest
    data class QuickSliderRaw(val raw: Int) : DirectBrightnessRequest
}

internal enum class BrightnessRequestOutcome { CONFIRMED, UNVERIFIED, REJECTED }

internal data class DirectBrightnessPlan(
    val target: Int,
    val expected: Int?,
    val preserveManualMode: Boolean,
)

internal fun directBrightnessPlan(request: DirectBrightnessRequest, observed: Int?): DirectBrightnessPlan? =
    when (request) {
        is DirectBrightnessRequest.TaskPercent -> {
            val raw = request.percent.coerceIn(0, 100) * 255 / 100
            DirectBrightnessPlan(checkNotNull(brightnessSetting(raw, 0)), null, false)
        }

        is DirectBrightnessRequest.QuickSliderRaw -> {
            if (observed == null || brightnessMode(observed) != 0) null
            else DirectBrightnessPlan(
                checkNotNull(brightnessSetting(request.raw.coerceIn(1, 255), 0)),
                observed,
                true,
            )
        }
    }

internal fun manualBrightnessMayStart(manualPending: Boolean, routinePending: Boolean, batteryIdle: Boolean): Boolean =
    !manualPending && !routinePending && batteryIdle

internal fun brightnessRequestOutcome(accepted: Boolean, confirmed: Boolean): BrightnessRequestOutcome =
    when {
        !accepted -> BrightnessRequestOutcome.REJECTED
        confirmed -> BrightnessRequestOutcome.CONFIRMED
        else -> BrightnessRequestOutcome.UNVERIFIED
    }
