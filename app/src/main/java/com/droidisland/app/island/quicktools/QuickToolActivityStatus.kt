package com.droidisland.app.island.quicktools

import com.droidisland.app.island.quicktools.power.ChargeSleepUiState
import com.droidisland.app.island.quicktools.time.DateCountdownState
import com.droidisland.app.island.quicktools.time.PomodoroStatus

internal data class QuickToolActivityStatus(
    val pauseRemainingMs: Long = 0L,
    val sleepRemainingMs: Long = 0L,
    val chargeThreshold: Int? = null,
    val discreet: Boolean = false,
    val pomodoro: PomodoroStatus? = null,
    val dateCountdown: DateCountdownState = DateCountdownState(),
)

internal fun quickToolActivityStatus(
    modes: IslandToolModeState,
    power: ChargeSleepUiState,
    now: Long,
    canPostChargeAlert: Boolean,
): QuickToolActivityStatus =
    QuickToolActivityStatus(
        pauseRemainingMs = modes.remaining(now),
        sleepRemainingMs =
            power.remainingDeadline
                ?.takeIf { power.serviceRunning && now >= 0L && it > now }
                ?.let { it - now } ?: 0L,
        chargeThreshold =
            power.threshold.takeIf {
                power.serviceRunning && power.chargeAlertEnabled && canPostChargeAlert
            },
        discreet = modes.discreet,
    )
