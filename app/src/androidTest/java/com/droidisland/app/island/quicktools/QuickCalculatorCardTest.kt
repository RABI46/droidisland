package com.droidisland.app.island.quicktools

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.text.NumberFormat

@RunWith(AndroidJUnit4::class)
class QuickCalculatorCardTest {
    @get:Rule val ui = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun splitCardShowsBothGroupsWhenCentsDoNotDivideExactly() {
        val format =
            NumberFormat.getNumberInstance(context.resources.configuration.locales[0]).apply {
                minimumFractionDigits = 2
                maximumFractionDigits = 2
            }
        ui.setContent { MaterialTheme { QuickCalculatorCard() } }
        ui.onNodeWithText(context.getString(R.string.quick_calc_split)).performClick()
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("10,00")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("3")
        ui.onNodeWithText(context.getString(R.string.quick_calc_rounded_group, 1, format.format(BigDecimal("3.34")))).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.quick_calc_rounded_group, 2, format.format(BigDecimal("3.33")))).assertIsDisplayed()
    }
}
