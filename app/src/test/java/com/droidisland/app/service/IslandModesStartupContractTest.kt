package com.droidisland.app.service

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class IslandModesStartupContractTest {
    private fun source(path: String): String {
        val relative = "src/main/java/com/droidisland/app/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }

    @Test fun applicationInitializesModesBeforeServicesAndActivityConsumers() {
        assertTrue(source("DroidIslandApplication.kt").contains("IslandToolModes.initialize(this)"))
        assertFalse(source("service/IslandOverlayService.kt").contains("IslandToolModes.initialize"))
        assertFalse(source("island/quicktools/QuickToolsActivity.kt").contains("IslandToolModes.initialize"))
        assertFalse(source("island/quicktools/QuickToolActivityPanel.kt").contains("IslandToolModes.initialize"))
        val modes = source("island/quicktools/IslandToolModes.kt")
        assertFalse(modes.contains("prefs?.edit()"))
        assertTrue(modes.contains("checkNotNull(prefs)"))
    }
}
