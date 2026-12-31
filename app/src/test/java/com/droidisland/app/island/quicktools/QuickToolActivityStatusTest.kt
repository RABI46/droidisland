package com.droidisland.app.island.quicktools

import com.droidisland.app.island.quicktools.power.ChargeSleepUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickToolActivityStatusTest {
    @Test fun reportsEveryRunningToolAtOnce() {
        val modes = IslandToolModeState(pauseDeadlineElapsed = 85_000, discreet = true)
        val power =
            ChargeSleepUiState(
                serviceRunning = true,
                threshold = 90,
                chargeAlertEnabled = true,
                remainingDeadline = 70_000,
            )
        assertEquals(
            QuickToolActivityStatus(75_000L, 60_000L, 90, discreet = true),
            quickToolActivityStatus(modes, power, 10_000, canPostChargeAlert = true),
        )
    }

    @Test fun oldDeadlinesDisappearAndDeniedChargeDoesNotLookActive() {
        val modes = IslandToolModeState(pauseDeadlineElapsed = 10_000, toolsVisible = true)
        val power = ChargeSleepUiState(serviceRunning = true, chargeAlertEnabled = true, remainingDeadline = 10_000)
        assertEquals(QuickToolActivityStatus(), quickToolActivityStatus(modes, power, 10_000, canPostChargeAlert = false))
    }

    @Test fun stoppedOverlayCannotMonitorChargeOrRunTheSleepTimer() {
        val power = ChargeSleepUiState(serviceRunning = false, chargeAlertEnabled = true, remainingDeadline = 70_000)
        assertEquals(
            QuickToolActivityStatus(discreet = true),
            quickToolActivityStatus(IslandToolModeState(discreet = true), power, 10_000, canPostChargeAlert = true),
        )
    }
}
