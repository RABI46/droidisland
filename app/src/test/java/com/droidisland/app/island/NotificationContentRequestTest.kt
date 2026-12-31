package com.droidisland.app.island

import com.droidisland.app.island.quicktools.displayIslandNotification
import com.droidisland.app.model.NotificationInfo
import org.junit.Assert.*
import org.junit.Test

class NotificationContentRequestTest {
    private val source = NotificationInfo(
        key = "source",
        packageName = "fixture.package",
        appName = "Fixture",
        title = "Synthetic",
        text = "",
        listenerActionToken = Any(),
    )
    private val other = source.copy(key = "other", listenerActionToken = Any())
    private val request = notificationContentRequest(
        source, NotificationCardKind.NOTIFICATION, NotificationOpenOrder.APP_FIRST, dismissOnAccepted = true,
    )!!

    @Test fun exactSelectedPublicationAndKindAreRequired() {
        assertSame(source, currentNotificationContentCard(request, listOf(other, source), emptyList()))
        assertNull(currentNotificationContentCard(request, listOf(other), emptyList()))
        assertNull(currentNotificationContentCard(request, listOf(source.copy(listenerActionToken = Any())), emptyList()))
        assertNull(currentNotificationContentCard(request, listOf(source.copy(packageName = "other.package")), emptyList()))
        assertNull(currentNotificationContentCard(request, emptyList(), listOf(source)))
        assertSame(source, currentNotificationContentCard(request.copy(kind = NotificationCardKind.PROGRESS), emptyList(), listOf(source)))
    }

    @Test fun redactedPreviewAndUnidentifiedLocalContentCannotLaunch() {
        val privateCard = displayIslandNotification(source, discreet = true, placeholder = "Private")
        assertNull(notificationContentRequest(privateCard, NotificationCardKind.NOTIFICATION, NotificationOpenOrder.CONTENT_FIRST))
        assertNull(notificationContentRequest(source.copy(listenerActionToken = null), NotificationCardKind.NOTIFICATION, NotificationOpenOrder.APP_FIRST))
        assertNull(notificationContentRequest(source.copy(packageName = "", listenerActionToken = null), NotificationCardKind.NOTIFICATION, NotificationOpenOrder.APP_FIRST))
    }

    @Test fun localTaskUsesExactProgressPublicationWithoutListenerIdentity() {
        val local = source.copy(listenerActionToken = null, taskProgressPublication = "task-v1")
        val localRequest = notificationContentRequest(local, NotificationCardKind.PROGRESS, NotificationOpenOrder.CONTENT_FIRST, dismissOnAccepted = true)!!
        assertTrue(localRequest.publication is NotificationContentPublication.LocalTask)
        assertFalse(localRequest.dismissOnAccepted)
        assertSame(local, currentNotificationContentCard(localRequest, emptyList(), listOf(local)))
        assertNull(currentNotificationContentCard(localRequest, emptyList(), listOf(local.copy(taskProgressPublication = "task-v2"))))
        assertNull(currentNotificationContentCard(localRequest, emptyList(), listOf(local.copy(listenerActionToken = Any()))))
        assertNull(notificationContentRequest(local, NotificationCardKind.NOTIFICATION, NotificationOpenOrder.APP_FIRST))
    }

    @Test fun acceptedOpenDismissesOnlyItsSelectedPublication() {
        val cards = mutableListOf(other, source)
        var sends = 0
        val accepted = completeNotificationContentOpen(
            request, source, allowed = { true },
            current = { currentNotificationContentCard(request, cards, emptyList()) },
            launch = { sends++; true },
            dismiss = { cards.remove(source) },
        )
        assertTrue(accepted)
        assertEquals(1, sends)
        assertEquals(listOf(other), cards)
    }

    @Test fun replacementOrRevocationBeforeDispatchPreventsLaunchAndDismissal() {
        var current = source.copy(listenerActionToken = Any())
        var sent = 0
        var dismissed = 0
        assertFalse(completeNotificationContentOpen(
            request, source, allowed = { true }, current = { current },
            launch = { sent++; true }, dismiss = { dismissed++ },
        ))
        current = source
        assertFalse(completeNotificationContentOpen(
            request, source, allowed = { false }, current = { current },
            launch = { sent++; true }, dismiss = { dismissed++ },
        ))
        assertEquals(0, sent)
        assertEquals(0, dismissed)
    }

    @Test fun rejectedSendOrReplacementDuringAcceptedSendNeverDismissesAnotherCard() {
        var current = source
        var dismissed = 0
        assertFalse(completeNotificationContentOpen(
            request, source, allowed = { true }, current = { current },
            launch = { false }, dismiss = { dismissed++ },
        ))
        assertTrue(completeNotificationContentOpen(
            request, source, allowed = { true }, current = { current },
            launch = { current = source.copy(listenerActionToken = Any()); true },
            dismiss = { dismissed++ },
        ))
        assertEquals(0, dismissed)
    }
}
