package com.droidisland.app.island

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.droidisland.app.model.IslandPriority
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.theme.DroidislandTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MultiCompactPagingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fourActivitiesHaveTwoVisibleAndCanBeSwipedAndOpened() {
        var opened: String? = null
        val entries = listOf("A", "B", "C", "D").map {
            MultiActivityEntry(it, IslandPriority.WEATHER)
        }
        compose.setContent {
            DroidislandTheme {
                MultiCompactPanel(
                    entries = entries,
                    anchor = 0.dp,
                    top = 0.dp,
                    height = 36.dp,
                    physicalSpan = 320.dp,
                    settings = IslandSettings(widthDp = 180, swapActivitiesOnSwipe = false),
                    cutoutSide = MultiActivitySlots.CameraSide.CENTER,
                    pinnedCount = 0,
                    onBounds = {},
                    onOpen = { opened = it.id },
                    onLongOpen = {},
                ) { Text(it.id) }
            }
        }
        compose.onNodeWithText("A").assertIsDisplayed()
        compose.onNodeWithText("B").assertIsDisplayed()
        compose.onNodeWithText("C").assertDoesNotExist()
        compose.onNodeWithText("D").assertDoesNotExist()
        compose.onNodeWithText("A").performTouchInput { swipeLeft() }
        compose.onNodeWithText("C").assertIsDisplayed()
        compose.onNodeWithText("D").assertIsDisplayed()
        compose.onNodeWithText("A").assertDoesNotExist()
        compose.onNodeWithText("C").performClick()
        compose.runOnIdle { assertEquals("C", opened) }
        compose.onNodeWithText("D").performTouchInput { swipeRight() }
        compose.onNodeWithText("A").assertIsDisplayed()
        compose.onNodeWithText("B").assertIsDisplayed()
    }
}
