package com.droidisland.app.ui.main

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeUtilityCardsTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun eachUtilityCardOpensItsOwnDestination() {
        val clicks = mutableListOf<String>()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.setContent {
            MaterialTheme {
                HomeUtilityCards(
                    onDroidIsland = { clicks.add("island") },
                    onDroidbar = { clicks.add("bar") },
                    onTasks = { clicks.add("tasks") },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.home_island_description)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.nav_droidbar)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.nav_tasks)).performClick()

        composeRule.runOnIdle {
            assertEquals(listOf("island", "bar", "tasks"), clicks)
        }
    }
}
