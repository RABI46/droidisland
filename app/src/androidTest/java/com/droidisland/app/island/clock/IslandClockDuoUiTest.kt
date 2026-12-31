package com.droidisland.app.island.clock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IslandClockDuoUiTest {
    @get:Rule val ui = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before @After
    fun resetTools() {
        IslandClockTools.resetStopwatch(context)
        IslandClockTools.stopTimer(context)
    }

    @Test fun eitherClockCanBeControlledWithoutResettingTheOther() {
        IslandClockTools.toggleStopwatch(context)
        IslandClockTools.startTimer(context, 60_000L)
        var collapsed = false
        ui.setContent {
            MaterialTheme {
                val stopwatch by IslandClockTools.stopwatch.collectAsState()
                val timer by IslandClockTools.countdown.collectAsState()
                val selected = clockTarget(true, false, timer.active, stopwatch.active)
                if (selected != null) {
                    Box(Modifier.size(295.dp, 175.dp)) {
                        LocalClockFace(
                            selected,
                            { collapsed = true },
                            glassEnabled = false,
                            showDuo = showExpandedClockDuo(selected, stopwatch.active, enabled = true),
                        )
                    }
                }
            }
        }
        val timer = context.getString(R.string.island_clock_timer)
        val stopwatch = context.getString(R.string.island_clock_stopwatch)
        val pause = context.getString(R.string.island_clock_pause)
        ui.onNodeWithText(stopwatch).assertIsDisplayed()
        ui.onNodeWithText(timer).assertIsDisplayed()
        ui.onNodeWithContentDescription("$timer: $pause").performClick()
        ui.runOnIdle {
            assertNotNull(IslandClockTools.countdown.value.pausedMs)
            assertNotNull(IslandClockTools.stopwatch.value.startedAt)
        }
        ui.onNodeWithContentDescription(context.getString(R.string.island_clock_stop)).performClick()
        ui.onNodeWithText(stopwatch).assertIsDisplayed()
        ui.onNodeWithText(timer).assertDoesNotExist()
        ui.runOnIdle {
            assertFalse(IslandClockTools.countdown.value.active)
            assertTrue(IslandClockTools.stopwatch.value.active)
            assertFalse(collapsed)
        }
    }
}
