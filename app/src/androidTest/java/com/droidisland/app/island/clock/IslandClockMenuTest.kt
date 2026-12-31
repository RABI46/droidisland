package com.droidisland.app.island.clock

import com.droidisland.app.island.IslandStateManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import com.droidisland.app.model.IslandSettings
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IslandClockMenuTest {
    @get:Rule val ui = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After fun resetTools() {
        IslandClockTools.resetStopwatch(context)
        IslandClockTools.stopTimer(context)
    }

    @Test fun startAndPauseStopwatchFromMenu() {
        ui.setContent { MaterialTheme { IslandClockMenu(IslandSettings()) {} } }
        ui.onAllNodesWithText(context.getString(R.string.island_clock_start))[0].performClick()
        ui.onNodeWithText(context.getString(R.string.island_clock_lap)).assertIsEnabled()
        ui.onNodeWithText(context.getString(R.string.island_clock_pause)).performClick()
        ui.onNodeWithText(context.getString(R.string.island_clock_lap)).assertIsNotEnabled()
    }

    @Test fun startFiveMinutePresetDoesNotTouchExternalTimer() {
        val settings = mutableStateOf(IslandSettings())
        val external = IslandStateManager.activeTimerState.value
        ui.setContent { MaterialTheme { IslandClockMenu(settings.value) { settings.value = it(settings.value) } } }
        ui.onNodeWithText(context.getString(R.string.island_clock_duration_minutes, 5)).performClick()
        ui.runOnIdle {
            assertEquals(5, settings.value.lastIslandTimerMinutes)
            assertEquals(300000L, IslandClockTools.countdown.value.lastDurationMs)
            assertEquals(external, IslandStateManager.activeTimerState.value)
        }
    }
}
