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

class HarmonyHomeTest {
    @get:Rule val ui = createComposeRule()

    @Test fun bottomNavigationUsesTheFourRealDestinations() {
        val clicks = mutableListOf<String>()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ui.setContent {
            MaterialTheme {
                HarmonyBottomNav(
                    onHome = { clicks.add("home") },
                    onIsland = { clicks.add("island") },
                    onTools = { clicks.add("tools") },
                    onSettings = { clicks.add("settings") },
                    homeSelected = true,
                )
            }
        }
        listOf(R.string.harmony_home, R.string.harmony_island, R.string.harmony_tools, R.string.harmony_settings).forEach {
            ui.onNodeWithText(context.getString(it)).performClick()
        }
        ui.runOnIdle { assertEquals(listOf("home", "island", "tools", "settings"), clicks) }
    }
}
