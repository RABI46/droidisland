package com.droidisland.app.util

import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileDataSettingsTest {
    @Test
    fun modernAndroidPrefersTheInternetPanel() {
        assertEquals(
            listOf(
                Settings.Panel.ACTION_INTERNET_CONNECTIVITY,
                Settings.ACTION_DATA_ROAMING_SETTINGS,
                Settings.ACTION_NETWORK_OPERATOR_SETTINGS,
            ),
            mobileDataSettingsActions(29),
        )
    }

    @Test
    fun legacyAndroidStartsWithRoamingSettings() {
        assertEquals(
            listOf(Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
            mobileDataSettingsActions(28),
        )
    }

    @Test
    fun unavailablePanelFallsBackOnce() {
        val attempts = mutableListOf<String>()
        val actions = mobileDataSettingsActions(36)
        assertTrue(
            trySettingsActions(actions) {
                attempts += it
                if (it == actions.first()) throw IllegalStateException("Unavailable panel")
            },
        )
        assertEquals(actions.take(2), attempts)
    }

    @Test
    fun failedLaunchesAreNeverReportedAsSuccess() {
        val attempts = mutableListOf<String>()
        val actions = mobileDataSettingsActions(36)
        assertFalse(
            trySettingsActions(actions) {
                attempts += it
                throw IllegalStateException("Unavailable settings")
            },
        )
        assertEquals(actions, attempts)
    }
    @Test
    fun wifiPanelFallsBackToSettingsWithoutDirectToggle() {
        val attempts = mutableListOf<String>()
        assertTrue(trySettingsActions(wifiSettingsActions()) {
            attempts += it
            if (it == Settings.Panel.ACTION_WIFI) throw IllegalStateException("No panel")
        })
        assertEquals(listOf(Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS), attempts)
    }
}
