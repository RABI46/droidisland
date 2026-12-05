package com.droidisland.app.ui.main

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import com.droidisland.app.MainActivity
import com.droidisland.app.R
import org.junit.Rule
import org.junit.Test

class MainScreenTest {

    @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainScreenShowsAppName() {
        val appName = composeTestRule.activity.getString(R.string.app_name)
        composeTestRule.onAllNodesWithText(appName).onFirst().assertExists()
    }
}
