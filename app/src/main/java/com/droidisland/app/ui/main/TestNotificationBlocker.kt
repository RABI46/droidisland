package com.droidisland.app.ui.main

internal enum class TestNotificationBlocker { APP_NOTIFICATIONS, TEST_CHANNEL }

internal fun testNotificationBlocker(
    postingGranted: Boolean,
    appNotificationsEnabled: Boolean,
    testChannelBlocked: Boolean
): TestNotificationBlocker? = when {
    !postingGranted || !appNotificationsEnabled -> TestNotificationBlocker.APP_NOTIFICATIONS
    testChannelBlocked -> TestNotificationBlocker.TEST_CHANNEL
    else -> null
}
