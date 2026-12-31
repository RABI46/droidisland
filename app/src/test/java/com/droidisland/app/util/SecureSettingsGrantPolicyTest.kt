package com.droidisland.app.util

import org.junit.Assert.*
import org.junit.Test

class SecureSettingsGrantPolicyTest {
    @Test
    fun directPermissionRevocationLeavesTheExplicitGrantActionVisible() {
        val granted = SecureSettingsGrantState(directGranted = true, shizukuAvailable = true, shizukuGranted = true)
        assertFalse(granted.showAuthorizationBanner)
        assertEquals(SecureSettingsGrantAction.NONE, granted.explicitAction())

        val revoked = granted.copy(directGranted = false)
        assertTrue(revoked.showAuthorizationBanner)
        assertEquals(SecureSettingsGrantAction.GRANT_DIRECT, revoked.explicitAction())
        assertFalse(revoked.directGranted)
    }

    @Test
    fun binderConnectionAndAuthorizationAreSeparateFromDirectGrant() {
        val disconnected = SecureSettingsGrantState(directGranted = false, shizukuAvailable = false, shizukuGranted = false)
        assertEquals(SecureSettingsGrantAction.OPEN_SHIZUKU, disconnected.explicitAction())
        assertEquals(
            SecureSettingsGrantAction.REQUEST_SHIZUKU,
            disconnected.copy(shizukuAvailable = true).explicitAction(),
        )
    }

    @Test
    fun staleConnectButtonCannotTurnIntoDirectPermissionGrant() {
        val state = SecureSettingsGrantState(directGranted = false, shizukuAvailable = true, shizukuGranted = true)
        assertEquals(SecureSettingsGrantAction.NONE, state.actionAtTap(SecureSettingsGrantAction.REQUEST_SHIZUKU))
        assertEquals(SecureSettingsGrantAction.GRANT_DIRECT, state.actionAtTap(SecureSettingsGrantAction.GRANT_DIRECT))
    }

    @Test
    fun permissionRevokedBeforeExecutionDoesNotCallGrant() {
        val state = SecureSettingsGrantState(directGranted = false, shizukuAvailable = true, shizukuGranted = false)
        var calls = 0
        assertFalse(confirmUserRequestedSecureSettingsGrant({ state }) { calls++; true })
        assertEquals(0, calls)
    }

    @Test
    fun successfulCommandWithoutObservedPermissionIsNotConfirmed() {
        val state = SecureSettingsGrantState(directGranted = false, shizukuAvailable = true, shizukuGranted = true)
        var calls = 0
        assertFalse(confirmUserRequestedSecureSettingsGrant({ state }) { calls++; true })
        assertEquals(1, calls)
    }

    @Test
    fun explicitGrantIsConfirmedByReadbackAndNotRepeatedWhenAlreadyGranted() {
        var state = SecureSettingsGrantState(directGranted = false, shizukuAvailable = true, shizukuGranted = true)
        var calls = 0
        assertTrue(
            confirmUserRequestedSecureSettingsGrant({ state }) {
                calls++
                state = state.copy(directGranted = true)
                true
            },
        )
        assertTrue(confirmUserRequestedSecureSettingsGrant({ state }) { calls++; true })
        assertEquals(1, calls)
    }
}
