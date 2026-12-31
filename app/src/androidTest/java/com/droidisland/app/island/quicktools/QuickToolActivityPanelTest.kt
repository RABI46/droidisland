package com.droidisland.app.island.quicktools

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import com.droidisland.app.theme.DroidislandTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QuickToolActivityPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun activeToolsAppearAndCanBeOpenedFromIslandActivity() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        var opened: QuickTool? = null
        compose.setContent {
            DroidislandTheme {
                QuickToolActivityPanel(
                    QuickToolActivityStatus(sleepRemainingMs = 60_000, chargeThreshold = 90, discreet = true),
                ) { opened = it }
            }
        }
        compose.onNodeWithText(ctx.getString(R.string.island_sleep_timer_remaining, "01:00")).assertIsDisplayed()
        compose.onNodeWithText(ctx.getString(R.string.quick_tools_charge_alert_armed, 90)).assertIsDisplayed()
        compose.onNodeWithText(ctx.getString(R.string.quick_tools_active)).assertIsDisplayed()
        compose.onNodeWithText(ctx.getString(R.string.quick_tools_sleep)).performClick()
        compose.runOnIdle { assertEquals(QuickTool.SLEEP, opened) }
    }
}
