package com.droidisland.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationRemovalScopeTest {
    @Test
    fun emptyOrWhitespaceTargetNeverWidensRemoval() {
        for (target in listOf("", " ", "\n\t")) {
            assertEquals(NotificationRemovalScope.INVALID_TARGET, notificationRemovalScope(target, false))
        }
    }

    @Test
    fun allRequiresExplicitOptIn() {
        assertEquals(NotificationRemovalScope.ALL, notificationRemovalScope("", true))
        assertEquals(NotificationRemovalScope.ALL, notificationRemovalScope("mail", true))
        assertEquals(NotificationRemovalScope.MATCHING, notificationRemovalScope("mail", false))
    }
}
