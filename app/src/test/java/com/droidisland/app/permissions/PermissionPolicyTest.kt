package com.droidisland.app.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionPolicyTest {
    @Test
    fun postingRequiresRuntimeGrantAppEnablementAndUnblockedChannel() {
        for (granted in listOf(false, true)) {
            for (enabled in listOf(false, true)) {
                for (blocked in listOf(false, true)) {
                    assertEquals(granted && enabled && !blocked, notificationPostingAllowed(granted, enabled, blocked))
                }
            }
        }
    }

    @Test
    fun bluetoothDirectRequestsStopAtAndroid13EvenWithGrant() {
        assertTrue(bluetoothDirectToggleAllowed(29, true))
        assertTrue(bluetoothDirectToggleAllowed(30, true))
        assertTrue(bluetoothDirectToggleAllowed(31, true))
        assertTrue(bluetoothDirectToggleAllowed(32, true))
        assertFalse(bluetoothDirectToggleAllowed(31, false))
        assertFalse(bluetoothDirectToggleAllowed(32, false))
        assertFalse(bluetoothDirectToggleAllowed(33, true))
        assertFalse(bluetoothDirectToggleAllowed(36, true))
    }
}
