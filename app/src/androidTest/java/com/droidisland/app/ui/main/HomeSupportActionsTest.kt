package com.droidisland.app.ui.main

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeSupportActionsTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun donationAndPreviewAreSeparateAndPreviewExplicitlyHasNoPurchases() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        var donationClicks = 0
        composeRule.setContent {
            MaterialTheme {
                var storeOpen by remember { mutableStateOf(false) }
                HomeSupportActions({ donationClicks++ }, { storeOpen = true })
                if (storeOpen) PlusPreviewDialog { storeOpen = false }
            }
        }
        composeRule.onNodeWithText(ctx.getString(R.string.about_support_button)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.home_plus_button)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.home_plus_status)).assertExists()
        composeRule.onNodeWithText(ctx.getString(R.string.home_plus_close)).performClick()
        composeRule.onNodeWithText(ctx.getString(R.string.home_plus_status)).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(1, donationClicks) }
    }
}
