package com.droidisland.app.island.quicktools

import com.droidisland.app.island.quicktools.time.PomodoroTool
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import com.droidisland.app.theme.DroidislandTheme
import org.junit.Rule
import org.junit.Test

class QuickToolsSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun quickToolsOpensPauseWithThreeDurationsAndCanReturn() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { DroidislandTheme { QuickToolsSheet(onClose = {}) } }
        compose.onNodeWithText(ctx.getString(R.string.quick_tools_pause)).performClick()
        for (minutes in listOf(15, 30, 60)) {
            compose.onNodeWithText(ctx.getString(R.string.quick_tools_pause_minutes, minutes)).assertIsDisplayed()
        }
        compose.onNodeWithText(ctx.getString(R.string.quick_tools_back)).performClick()
        compose.onNodeWithText(ctx.getString(R.string.quick_tools_pause)).assertIsDisplayed()
    }

    @Test fun pomodoroCanStartPauseAndResetFromQuickTools() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        PomodoroTool.reset(ctx)
        compose.setContent {
            DroidislandTheme { QuickToolsSheet(onClose = {}, requestedTool = QuickTool.POMODORO) }
        }
        try {
            compose.onNodeWithText(ctx.getString(R.string.pomodoro_start)).performScrollTo().performClick()
            compose.onNodeWithText(ctx.getString(R.string.pomodoro_pause)).assertIsDisplayed().performClick()
            compose.onNodeWithText(ctx.getString(R.string.quick_tools_resume)).assertIsDisplayed()
            compose.onNodeWithText(ctx.getString(R.string.pomodoro_reset)).performClick()
            compose.onNodeWithText(ctx.getString(R.string.pomodoro_start)).performScrollTo().assertIsDisplayed()
        } finally {
            PomodoroTool.reset(ctx)
        }
    }
}
