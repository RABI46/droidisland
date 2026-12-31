package com.droidisland.app.service

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiveProgressRestoreContractTest {
    @Test fun restoredProgressUsesSameActionExtractionAsNewNotifications() {
        val path = "src/main/java/com/droidisland/app/service/NotificationReceiverService.kt"
        val source = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
        val restore =
            source
                .substringAfter("private fun restoreLiveProgress()")
                .substringBefore("override fun onNotificationPosted")
        val posted =
            source
                .substringAfter("override fun onNotificationPosted")
                .substringBefore("override fun onNotificationRemoved")
        assertTrue(
            "Restored notification must retain its source action buttons",
            restore.contains("buildNotificationInfo("),
        )
        assertTrue(
            "New and restored notifications must share action extraction",
            posted.contains("buildNotificationInfo("),
        )
        val builder = source.substringAfter("private fun buildNotificationInfo(")
            .substringBefore("private fun restoreLiveProgress()")
        assertTrue(builder.contains("actions = readNotificationActions(notification)"))
        assertTrue(builder.contains("ongoing = notificationOngoing(sbn, notification)"))
        assertTrue(source.contains("sbn.isOngoing || (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0"))
        assertTrue(!restore.contains("recordNotificationHistory("))
        assertTrue(!restore.contains("triggerNotificationLighting("))
        assertTrue(!restore.contains("cancelNotification("))
    }
}
