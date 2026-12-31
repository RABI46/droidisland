package com.droidisland.app.util

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class NativeSettingsBackupRulesTest {
    private val settingCheckpoints = setOf(
        "droidtools_battery_leases_v1.xml",
        "shizuku_statusbar_backup_prefs.xml",
    )

    private fun rules(name: String): Element {
        val relative = "src/main/res/xml/$name.xml"
        val file = listOf(File(relative), File("app/$relative")).first { it.isFile }
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
    }

    private fun excludedSharedPreferences(section: Element): Set<String> {
        val elements = section.getElementsByTagName("exclude")
        return (0 until elements.length).map { elements.item(it) as Element }
            .filter { it.getAttribute("domain") == "sharedpref" }
            .map { it.getAttribute("path") }.toSet()
    }

    @Test
    fun legacyBackupExcludesNativeSettingCheckpoints() {
        assertTrue(excludedSharedPreferences(rules("private_backup_rules")).containsAll(settingCheckpoints))
    }

    @Test
    fun modernCloudAndDeviceTransferExcludeNativeSettingCheckpoints() {
        val document = rules("private_data_extraction_rules")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val child = document.getElementsByTagName(section).item(0) as Element
            assertTrue(section, excludedSharedPreferences(child).containsAll(settingCheckpoints))
        }
    }
}
