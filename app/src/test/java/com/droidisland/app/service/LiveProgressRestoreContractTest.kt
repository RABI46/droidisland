package com.droidisland.app.service

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiveProgressRestoreContractTest {
    @Test fun restoredProgressUsesSameActionExtractionAsNewNotifications() {
        val path = "src/main/java/com/droidisland/app/service/NotificationReceiverService.kt"
        val source = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
        val restore = source.substringAfter("private fun restoreLiveProgress()")
            .substringBefore("override fun onNotificationPosted")
        val posted = source.substringAfter("override fun onNotificationPosted")
            .substringBefore("override fun onNotificationRemoved")
        assertTrue("Restored notification must retain its source action buttons",
            restore.contains("actions = readNotificationActions(notification)"))
        assertTrue("New and restored notifications must share action extraction",
            posted.contains("actions = readNotificationActions(notification)"))
    }
}
