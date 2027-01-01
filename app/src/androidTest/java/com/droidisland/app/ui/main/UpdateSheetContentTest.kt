package com.droidisland.app.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.R
import com.droidisland.app.updates.AppReleaseInfo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UpdateSheetContentTest {
    @get:Rule val ui = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val release = AppReleaseInfo(
        tagName = "v1.7.2",
        version = "1.7.2",
        name = "Correctif",
        changelog = (1..80).joinToString("\n") { "Note de mise à jour $it : description détaillée." },
        isBeta = false,
        downloadUrl = "https://github.com/RABI46/droidisland/releases/download/v1.7.2/Droidisland.apk",
        apkSize = 8_000_000L,
    )

    @Test fun longNotesInSmallViewportKeepInstallActionVisibleAndClickable() {
        var installations = 0
        ui.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 320.dp, height = 360.dp)) {
                    UpdateSheetContent(release, null, null, {}, { installations++ })
                }
            }
        }
        val install = ui.onNodeWithText(context.getString(R.string.action_install_update))
        install.assertIsDisplayed()
        ui.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        install.assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals(1, installations) }
    }

    @Test fun downloadingKeepsProgressAndPreventsRepeatedInstallation() {
        ui.setContent {
            MaterialTheme {
                Box(Modifier.size(width = 320.dp, height = 360.dp)) {
                    UpdateSheetContent(release, .52f, null, {}, { error("Duplicate install") })
                }
            }
        }
        ui.onNodeWithText(context.getString(R.string.update_downloading)).assertIsDisplayed().assertIsNotEnabled()
    }
}
