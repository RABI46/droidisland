package com.droidisland.app.util

import com.droidisland.app.tools.cellularConnectionLabel
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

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

    @Test
    fun unknownCellularTypeIsNotMisrepresentedAs4G() {
        assertEquals("Mobile", cellularConnectionLabel(isCellular = true))
        assertNull(cellularConnectionLabel(isCellular = false))
    }

    @Test
    fun literalPercentIsNotTreatedAsFormatSpecifier() {
        val factory =
            DocumentBuilderFactory.newInstance().apply {
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "")
                setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "")
            }
        for (locale in listOf("de", "es", "it", "pt-rBR")) {
            val relative = "src/main/res/values-$locale/strings.xml"
            val file = listOf(File(relative), File("app/$relative")).first { it.isFile }
            val strings = factory.newDocumentBuilder().parse(file).documentElement.getElementsByTagName("string")
            val mathSubtitles =
                (0 until strings.length)
                    .map { strings.item(it) as Element }
                    .filter { it.getAttribute("name") == "action_math_sub" }
            assertEquals("$locale must define exactly one math subtitle", 1, mathSubtitles.size)
            val subtitle = mathSubtitles.single()
            assertTrue("$locale must include the literal percent operator", subtitle.textContent.contains('%'))
            assertEquals("$locale must disable format parsing", "false", subtitle.getAttribute("formatted"))
        }
    }
}
