package com.droidisland.app.tools

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class NotificationHistoryStoreTest {
    private fun withStore(
        test: (
            NotificationHistoryStore,
            () -> NotificationHistoryStore,
            (Long) -> Unit,
        ) -> Unit,
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "synthetic_notification_history_test_" + UUID.randomUUID()
        val config = context.getSharedPreferences(prefix + "_config", Context.MODE_PRIVATE)
        val history = context.getSharedPreferences(prefix + "_history", Context.MODE_PRIVATE)
        var now = 1_800_000_000_000L
        fun create() = NotificationHistoryStore(config, history) { now }.also { it.loadFromPrefs() }
        try {
            test(create(), ::create) { now += it }
        } finally {
            context.deleteSharedPreferences(prefix + "_config")
            context.deleteSharedPreferences(prefix + "_history")
        }
    }

    private fun NotificationHistoryStore.record(packageName: String, title: String = "fixture") =
        recordNotificationHistory(packageName, "Synthetic app", title, "Synthetic text", false)

    @Test
    fun onlyAuthorizedOptedInHistoryIsVisibleAndPersisted() = withStore { store, recreate, _ ->
        store.setNotificationHistoryPolicy(emptySet())
        store.record("fixture.a")
        assertTrue(store.notificationHistory.value.isEmpty())

        store.updateNotificationFilterConfig { it.copy(historyEnabled = true) }
        store.setNotificationHistoryPolicy(null)
        store.record("fixture.a")
        assertTrue(store.notificationHistory.value.isEmpty())
        store.setNotificationHistoryPolicy(setOf("fixture.blocked"))
        store.record("fixture.a")
        store.record("fixture.blocked")
        assertEquals(listOf("fixture.a"), store.notificationHistory.value.map { it.packageName })

        val recovered = recreate()
        assertTrue(recovered.notificationHistory.value.isEmpty())
        recovered.setNotificationHistoryPolicy(emptySet())
        assertEquals(listOf("fixture.a"), recovered.notificationHistory.value.map { it.packageName })
        recovered.setNotificationHistoryPolicy(null)
        assertTrue(recovered.notificationHistory.value.isEmpty())
        recovered.setNotificationHistoryPolicy(emptySet())
        assertEquals(1, recovered.notificationHistory.value.size)
        recovered.setNotificationHistoryPolicy(setOf("fixture.a"))
        assertTrue(recovered.notificationHistory.value.isEmpty())
        recovered.setNotificationHistoryPolicy(emptySet())
        assertTrue(recovered.notificationHistory.value.isEmpty())
    }

    @Test
    fun historyDeduplicatesBoundsExpiresAndPurges() = withStore { store, recreate, advance ->
        store.updateNotificationFilterConfig { it.copy(historyEnabled = true) }
        store.setNotificationHistoryPolicy(emptySet())
        store.record("fixture.a")
        store.record("fixture.a")
        assertEquals(1, store.notificationHistory.value.size)
        repeat(55) { store.record("fixture.a", "fixture-$it") }
        assertEquals(50, store.notificationHistory.value.size)
        val first = store.notificationHistory.value.first()
        store.deleteNotificationHistoryItem(first.id)
        assertEquals(49, store.notificationHistory.value.size)
        assertFalse(store.notificationHistory.value.any { it.id == first.id })
        advance(24L * 60L * 60L * 1000L + 1L)
        store.setNotificationHistoryPolicy(emptySet())
        assertTrue(store.notificationHistory.value.isEmpty())
        store.record("fixture.b")
        store.updateNotificationFilterConfig { it.copy(historyEnabled = false) }
        assertTrue(store.notificationHistory.value.isEmpty())
        val recovered = recreate()
        recovered.updateNotificationFilterConfig { it.copy(historyEnabled = true) }
        recovered.setNotificationHistoryPolicy(emptySet())
        assertTrue(recovered.notificationHistory.value.isEmpty())
    }

    @Test
    fun dismissalFlagRequiresExactAuthorizedHistoryRow() = withStore { store, recreate, _ ->
        store.updateNotificationFilterConfig { it.copy(historyEnabled = true) }
        store.setNotificationHistoryPolicy(emptySet())
        val id = requireNotNull(store.record("fixture.a"))
        assertFalse(store.notificationHistory.value.single().autoDismissed)
        store.markNotificationAutoDismissed(id, "fixture.b")
        assertFalse(store.notificationHistory.value.single().autoDismissed)
        store.markNotificationAutoDismissed(id, "fixture.a")
        assertTrue(store.notificationHistory.value.single().autoDismissed)
        val recovered = recreate()
        recovered.setNotificationHistoryPolicy(emptySet())
        assertTrue(recovered.notificationHistory.value.single().autoDismissed)
        recovered.setNotificationHistoryPolicy(setOf("fixture.a"))
        recovered.markNotificationAutoDismissed(id, "fixture.a")
        assertTrue(recovered.notificationHistory.value.isEmpty())
    }

    @Test
    fun keywordFilteringRetainsIndependentOptInAndNormalization() = withStore { store, recreate, _ ->
        store.addSpamKeyword("  Promo ")
        store.addSpamKeyword("PROMO")
        store.addSpamKeyword(" ")
        assertEquals(listOf("Promo"), store.notificationFilterConfig.value.keywords)
        assertFalse(store.matchesSpamKeyword("PROMO", null, null))
        store.updateNotificationFilterConfig { it.copy(keywordFilterEnabled = true) }
        val recovered = recreate()
        assertTrue(recovered.matchesSpamKeyword(null, "New promo offer", null))
        assertTrue(recovered.matchesSpamKeyword(null, null, "Promo App"))
        assertFalse(recovered.matchesSpamKeyword("ordinary", null, null))
        assertFalse(recovered.notificationFilterConfig.value.historyEnabled)
        recovered.removeSpamKeyword("Promo")
        assertFalse(recovered.matchesSpamKeyword("Promo", null, null))
    }
}
