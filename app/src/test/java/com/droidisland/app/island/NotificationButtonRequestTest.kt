package com.droidisland.app.island

import com.droidisland.app.island.quicktools.displayIslandNotification
import com.droidisland.app.model.NotificationAction
import com.droidisland.app.model.NotificationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationButtonRequestTest {
    private val action = NotificationAction("Synthetic action", null)
    private val token = Any()
    private val card = NotificationInfo(
        key = "fixture",
        packageName = "fixture.package",
        appName = "Fixture",
        title = "Synthetic",
        text = "",
        actions = listOf(action),
        listenerActionToken = token,
    )
    private val ordinaryRequest =
        NotificationButtonRequest(card.key, card.packageName, token, 0, NotificationCardKind.NOTIFICATION)

    @Test
    fun exactKeyPackagePublicationAndCardKindAreRequired() {
        assertSame(card, currentNotificationButtonCard(ordinaryRequest, listOf(card), emptyList()))
        assertNull(currentNotificationButtonCard(ordinaryRequest.copy(key = "other"), listOf(card), emptyList()))
        assertNull(currentNotificationButtonCard(ordinaryRequest.copy(packageName = "other"), listOf(card), emptyList()))
        assertNull(currentNotificationButtonCard(ordinaryRequest, listOf(card.copy(listenerActionToken = Any())), emptyList()))
        assertNull(currentNotificationButtonCard(ordinaryRequest, emptyList(), listOf(card)))
        val progress = ordinaryRequest.copy(kind = NotificationCardKind.PROGRESS)
        assertSame(card, currentNotificationButtonCard(progress, emptyList(), listOf(card)))
        assertNull(currentNotificationButtonCard(progress.copy(actionIndex = 1), emptyList(), listOf(card)))
        assertNull(currentNotificationButtonCard(progress, emptyList(), listOf(card.copy(actions = listOf(action.copy(remoteInputKey = "reply"))))))
    }

    @Test
    fun localAndDiscreetCardsDoNotExposeListenerButtonTokens() {
        val local = card.copy(listenerActionToken = null)
        assertNull(notificationButtonRequest(local, action, NotificationCardKind.NOTIFICATION))
        val privateCard = displayIslandNotification(card, discreet = true, placeholder = "Private")!!
        assertNull(privateCard.listenerActionToken)
        assertTrue(privateCard.actions.isEmpty())
        assertNull(notificationButtonRequest(privateCard, action, NotificationCardKind.NOTIFICATION))
        // Null PendingIntent and remote input do not enter the ordinary button seam.
        assertNull(notificationButtonRequest(card, action, NotificationCardKind.NOTIFICATION))
        assertNull(notificationButtonRequest(card, action.copy(remoteInputKey = "reply"), NotificationCardKind.NOTIFICATION))
    }

    @Test
    fun repliesRequireExactOrdinaryPublicationAndNonblankText() {
        val replyCard = card.copy(actions = listOf(action.copy(remoteInputKey = "input")))
        val request = ordinaryRequest.copy(replyText = "Agreed")
        assertSame(replyCard, currentNotificationButtonCard(request, listOf(replyCard), emptyList()))
        assertNull(currentNotificationButtonCard(ordinaryRequest, listOf(replyCard), emptyList()))
        assertNull(currentNotificationButtonCard(request, listOf(card), emptyList()))
        assertNull(currentNotificationButtonCard(request.copy(replyText = " "), listOf(replyCard), emptyList()))
        assertNull(currentNotificationButtonCard(request.copy(kind = NotificationCardKind.PROGRESS), emptyList(), listOf(replyCard)))
        assertNull(currentNotificationButtonCard(request, listOf(replyCard.copy(listenerActionToken = Any())), emptyList()))
        assertNull(currentNotificationButtonCard(request, emptyList(), emptyList()))
    }

    @Test
    fun ownerReplacementAndRevocationRejectStaleDispatch() {
        val slot = OwnedActionSlot<(NotificationButtonRequest) -> Boolean>()
        val firstOwner = Any()
        val secondOwner = Any()
        var sends = 0
        var latest = card
        fun bind(owner: Any) {
            slot.bind(owner) { request ->
                if (!slot.isOwner(owner) || currentNotificationButtonCard(request, listOf(latest), emptyList()) == null) {
                    false
                } else {
                    sends++
                    true
                }
            }
        }
        bind(firstOwner)
        val oldClosure = slot.actions!!
        assertTrue(oldClosure(ordinaryRequest))
        latest = card.copy(listenerActionToken = Any())
        bind(secondOwner)
        assertFalse(oldClosure(ordinaryRequest))
        assertFalse(slot.actions!!(ordinaryRequest))
        assertFalse(slot.release(firstOwner))
        assertEquals(1, sends)
        assertTrue(slot.release(secondOwner))
        assertNull(slot.actions)
    }
}
