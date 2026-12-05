package com.droidisland.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TestNotificationBlockerTest {
    @Test
    fun appBlockersTakePriorityOverChannel() {
        assertEquals(
            TestNotificationBlocker.APP_NOTIFICATIONS,
            testNotificationBlocker(postingGranted = false, appNotificationsEnabled = true, testChannelBlocked = true)
        )
        assertEquals(
            TestNotificationBlocker.APP_NOTIFICATIONS,
            testNotificationBlocker(postingGranted = true, appNotificationsEnabled = false, testChannelBlocked = false)
        )
    }

    @Test
    fun blockedChannelAndReadyStateAreDistinct() {
        assertEquals(
            TestNotificationBlocker.TEST_CHANNEL,
            testNotificationBlocker(postingGranted = true, appNotificationsEnabled = true, testChannelBlocked = true)
        )
        assertNull(testNotificationBlocker(postingGranted = true, appNotificationsEnabled = true, testChannelBlocked = false))
    }
}
