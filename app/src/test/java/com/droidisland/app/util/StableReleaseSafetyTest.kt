package com.droidisland.app.util

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class StableReleaseSafetyTest {
    private fun source(path: String): String {
        val relative = "src/main/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }

    @Test fun feedbackDoesNotAddressOriginalUpstreamDeveloper() {
        val text = source("java/com/droidisland/app/ui/main/MainScreen.kt")
        assertFalse("Feedback must not target an unrelated email account", text.contains("velocityniele@gmail.com"))
        assertTrue("Feedback must open the maintained project issue tracker", text.contains("AppLinks.ISSUES"))
    }

    @Test fun unknownCellularTypeIsNotMisrepresentedAs4G() {
        val text = source("java/com/droidisland/app/tools/DuoStatusOverlay.kt")
        assertFalse("Unknown cellular network type cannot be shown as 4G", text.contains("else -> \"4G\""))
    }

    @Test fun literalPercentIsNotTreatedAsFormatSpecifier() {
        for (locale in listOf("de", "es", "it", "pt-rBR")) {
            val text = source("res/values-$locale/strings.xml")
            assertTrue(locale, text.contains("<string name=\"action_math_sub\" formatted=\"false\">"))
        }
    }
}
