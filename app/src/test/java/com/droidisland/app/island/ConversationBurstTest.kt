package com.droidisland.app.island

import com.droidisland.app.model.NotificationInfo
import org.junit.Assert.*
import org.junit.Test

class ConversationBurstTest {
    private fun message(
        key: String,
        thread: String?,
    ) = NotificationInfo(key, "app", "App", key, "message", conversationId = thread)

    @Test fun updatesReplaceTheRightConversationAndRemovalsUseAndroidKeys() {
        val burst = ConversationBurst()
        val bob = message("b", "bob")
        val anna = message("a2", "anna")
        burst.post(message("a1", "anna"), 50)
        burst.post(bob, 70)
        burst.post(anna, 90)
        assertEquals(listOf(anna, bob), burst.entries)
        burst.remove("a1")
        assertEquals(2, burst.entries.size)
        burst.remove("b")
        assertEquals(listOf(anna), burst.entries)
    }

    @Test fun activityOutsideTheBurstAndOrdinaryAlertsStartFresh() {
        val burst = ConversationBurst()
        repeat(12) { burst.post(message("key$it", "thread$it"), it.toLong()) }
        assertEquals(8, burst.entries.size)
        val late = message("late", "late")
        burst.post(late, 13_000)
        assertEquals(listOf(late), burst.entries)
        burst.post(message("regular", null), 13_005)
        assertTrue(burst.entries.isEmpty())
    }
}
