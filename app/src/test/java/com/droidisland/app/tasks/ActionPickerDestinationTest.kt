package com.droidisland.app.tasks

import org.junit.Assert.*
import org.junit.Test

class ActionPickerDestinationTest {
    @Test
    fun eachToggleFamilyOffersAllThreeOperationsWithCorrectActionType() {
        for (operation in ToggleActionType.entries) {
            val expected = listOf(
                TaskAction.Wifi(operation),
                TaskAction.MobileData(operation),
                TaskAction.Flashlight(operation),
                TaskAction.LowPower(operation),
                TaskAction.AirplaneMode(operation),
                TaskAction.Bluetooth(operation),
            )
            assertEquals(expected, ToggleActionFamily.entries.map { it.create(operation) })
        }
        ToggleActionFamily.entries.forEach { family ->
            assertEquals(
                ToggleActionType.entries.map { family.create(it) },
                ActionPickerDestination.Toggle(family).options().map { it.action },
            )
        }
    }

    @Test
    fun ringerAndMediaOptionsRetainTheirOriginalOrderAndLabels() {
        val ringer = ActionPickerDestination.Ringer.options()
        assertEquals(
            listOf(TaskAction.RingerMode(RingerActionType.SET_RING), TaskAction.RingerMode(RingerActionType.SET_VIBRATE), TaskAction.RingerMode(RingerActionType.TOGGLE)),
            ringer.map { it.action },
        )
        assertEquals(listOf("Set Ring Mode", "Set Vibrate Mode", "Toggle Ring / Vibrate"), ringer.map { it.label })
        val media = ActionPickerDestination.Media.options()
        assertEquals(MediaActionType.entries.map { TaskAction.MediaControls(it) }, media.map { it.action })
        assertEquals(listOf("Play", "Pause", "Toggle Playback", "Skip Next"), media.map { it.label })
    }

    @Test
    fun searchMatchesTitleSubtitleCategoryWithoutCaseOrWhitespaceSensitivity() {
        assertTrue(matchesActionCatalogSearch("  WIFI ", "Wi-Fi WIFI", "Connect", "System"))
        assertTrue(matchesActionCatalogSearch("connect", "Wi-Fi", "Connect", "System"))
        assertTrue(matchesActionCatalogSearch("SYSTEM", "Wi-Fi", "Connect", "System"))
        assertTrue(matchesActionCatalogSearch("   ", "Wi-Fi", "Connect", "System"))
        assertFalse(matchesActionCatalogSearch("battery", "Wi-Fi", "Connect", "System"))
    }
}
