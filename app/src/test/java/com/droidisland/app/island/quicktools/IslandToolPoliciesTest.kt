package com.droidisland.app.island.quicktools

import com.droidisland.app.model.ActiveCallState
import com.droidisland.app.model.LiveActivityDetails
import com.droidisland.app.model.NotificationAction
import com.droidisland.app.model.NotificationInfo
import org.junit.Assert.*
import org.junit.Test

class IslandToolPoliciesTest {
    @Test fun onlyPresetPauseDurationsAreAccepted() {
        assertEquals(901_000L, islandPauseDeadline(1_000L, 15))
        assertEquals(1_801_000L, islandPauseDeadline(1_000L, 30))
        assertEquals(3_601_000L, islandPauseDeadline(1_000L, 60))
        assertNull(islandPauseDeadline(1_000L, 0))
        assertNull(islandPauseDeadline(1_000L, 90))
    }

    @Test fun pauseResumesAtDeadlineAndCannotPersistBeyondAnHour() {
        assertEquals(1L, islandPauseRemaining(999L, 1_000L))
        assertEquals(0L, islandPauseRemaining(1_000L, 1_000L))
        assertEquals(3_600_000L, islandPauseRemaining(1_000L, 999_999_999L))
    }

    private val personal =
        NotificationInfo(
            key = "alpha",
            packageName = "example",
            appName = "Private App",
            title = "Camille",
            text = "Private message",
            actions = listOf(NotificationAction("Reply as Camille", null, "key")),
            conversationId = "camille",
            liveActivityDetails =
                LiveActivityDetails.parse(
                    "com.dhl.exp",
                    "status",
                    false,
                    false,
                    -1,
                    0,
                    false,
                    "Votre colis",
                    "Colis en transit",
                    "",
                    "",
                    "",
                ),
        )

    @Test fun discreetNotificationDropsPreviewsAndReplyActions() {
        val safe = displayIslandNotification(personal, true, "Notification")!!
        assertEquals("Notification", safe.title)
        assertEquals("", safe.text)
        assertEquals("", safe.appName)
        assertEquals("", safe.packageName)
        assertTrue(safe.actions.isEmpty())
        assertNull(safe.iconBitmap)
        assertNull(safe.conversationId)
        assertNotNull(personal.liveActivityDetails)
        assertNull(safe.liveActivityDetails)
    }

    @Test fun normalModeLeavesOriginalDataIntact() {
        assertSame(personal, displayIslandNotification(personal, false, "Notification"))
        assertNull(displayIslandNotification(null, true, "Notification"))
    }

    @Test fun discreetCallKeepsCallStateButDoesNotDisplayCallerName() {
        val call = ActiveCallState(isActive = true, callerName = "Camille", durationSeconds = 12L)
        val safe = displayIslandCall(call, true, "Call")
        assertTrue(safe.isActive)
        assertEquals(12L, safe.durationSeconds)
        assertEquals("Call", safe.callerName)
        assertSame(call, displayIslandCall(call, false, "Call"))
    }
}
