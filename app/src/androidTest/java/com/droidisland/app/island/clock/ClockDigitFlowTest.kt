package com.droidisland.app.island.clock

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Rule
import org.junit.Test

class ClockDigitFlowTest {
    @get:Rule val ui = createComposeRule()

    @Test fun wholeClockRemainsAccessibleWhenDigitsChange() {
        val value = mutableStateOf("01:00")
        ui.setContent { MaterialTheme { ClockDigitFlow(value.value, MaterialTheme.typography.titleMedium) } }
        ui.onNodeWithContentDescription("01:00").assertIsDisplayed()
        ui.runOnIdle { value.value = "00:59" }
        ui.waitForIdle()
        ui.onNodeWithContentDescription("00:59").assertIsDisplayed()
    }
}
