package com.droidisland.app.service

import com.droidisland.app.model.LiveActivityDetails
import com.droidisland.app.model.NotificationAction
import org.junit.Assert.*
import org.junit.Test

class ListenerNotificationInfoTest {
    private val actions = listOf(NotificationAction("Open", null))

    @Test fun liveAndRestoredPayloadShareOngoingMetadataAndActions() {
        val details = LiveActivityDetails.parse("transfer", "progress", true, false, 37, 100, false, "Download", "37%", "", "", "")
        val info = listenerNotificationInfo("k", "transfer", "Transfer", "Download", "source", 123L, true, details, actions, null, null, "ordinary", 500L)
        assertEquals(37, info.progress)
        assertEquals(100, info.maxProgress)
        assertTrue(info.isOngoing)
        assertEquals(actions, info.actions)
        assertEquals(details.details, info.text)
        assertNull(info.conversationId)
        assertNull(info.popupDurationMs)
        assertEquals(info, listenerNotificationInfo("k", "transfer", "Transfer", "Download", "source", 123L, true, details, actions, null, null, null, null))
    }

    @Test fun ordinaryNotificationsKeepTheirOwnPresentationFields() {
        val info = listenerNotificationInfo("k", "chat", "Chat", null, "body", 123L, false, null, actions, null, null, "thread", 500L)
        assertEquals("Chat", info.title)
        assertEquals("body", info.text)
        assertEquals("thread", info.conversationId)
        assertEquals(500L, info.popupDurationMs)
        assertFalse(info.hasProgress)
        assertFalse(info.isOngoing)
    }
}
