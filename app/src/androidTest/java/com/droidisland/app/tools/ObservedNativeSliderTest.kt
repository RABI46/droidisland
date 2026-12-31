package com.droidisland.app.tools

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ObservedNativeSliderTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun unknownReadingRequiresExplicitManualSelectionRatherThanInventingAValue() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var requested: Float? = null
        compose.setContent {
            MaterialTheme {
                ObservedNativeSlider(
                    label = "Fixture brightness",
                    value = null,
                    unit = "%",
                    valueRange = 0f..100f,
                    onValueChange = { requested = it },
                )
            }
        }
        compose.onNodeWithText(context.getString(R.string.system_setting_unknown)).assertExists()
        compose.onNodeWithText("50 %").assertDoesNotExist()
        compose.runOnIdle { assertEquals(null, requested) }
        compose.onNodeWithText(context.getString(R.string.system_setting_set_value)).performClick()
        compose.runOnIdle { assertEquals(null, requested) }
        compose.onNodeWithText(context.getString(R.string.system_setting_new_value, "50 %")).assertExists()
        compose.onNodeWithText(context.getString(R.string.cd_apply_now)).performClick()
        compose.runOnIdle { assertEquals(50f, requested) }
        compose.onNodeWithText(context.getString(R.string.system_setting_unknown)).assertExists()
    }
}
