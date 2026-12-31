package com.droidisland.app.tools

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy

class NotificationHistoryStoreTest {
    private class SyntheticPrefs(initial: Map<String, Any> = emptyMap()) {
        val values = initial.toMutableMap()
        var historyReads = 0
        var writes = 0
        var failCommitWhen: (Map<String, Any?>) -> Boolean = { false }
        var updateRamOnFailedCommit = false

        private fun editor(): SharedPreferences.Editor {
            val pending = mutableMapOf<String, Any?>()
            return Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SharedPreferences.Editor::class.java)) { proxy, method, args ->
                when (method.name) {
                    "putString", "putBoolean" -> {
                        pending[args[0] as String] = args[1]
                        proxy
                    }

                    "remove" -> {
                        pending[args[0] as String] = null
                        proxy
                    }

                    "apply", "commit" -> {
                        writes++
                        val fail = method.name == "commit" && failCommitWhen(pending)
                        if (!fail || updateRamOnFailedCommit) {
                            pending.forEach { (key, value) ->
                                if (value == null) values.remove(key) else values[key] = value
                            }
                        }
                        if (method.name == "commit") !fail else null
                    }

                    else -> error("Unexpected synthetic editor call: ${method.name}")
                }
            } as SharedPreferences.Editor
        }

        val prefs: SharedPreferences =
            Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
                when (method.name) {
                    "getString" -> {
                        if (args[0] == HISTORY) historyReads++
                        (values[args[0] as String] ?: args[1]) as String?
                    }

                    "getBoolean" -> (values[args[0] as String] ?: args[1]) as Boolean
                    "contains" -> values.containsKey(args[0])
                    "edit" -> editor()
                    else -> error("Unexpected synthetic preferences call: ${method.name}")
                }
            } as SharedPreferences
    }

    private fun entry(id: String, pkg: String = "fixture.app"): JSONObject =
        JSONObject()
            .put("id", id).put("packageName", pkg).put("appName", "Fixture")
            .put("title", "Test").put("text", "Synthetic")
            .put("timestampMs", NOW).put("autoDismissed", false)

    private fun makeStore(history: SyntheticPrefs): NotificationHistoryStore =
        NotificationHistoryStore(SyntheticPrefs(mapOf(ENABLED to true)).prefs, history.prefs, nowMs = { NOW }).apply {
            loadFromPrefs()
        }

    @Test
    fun missingHistoryIsOnlyEmptySuccessAndCanRecordAfterAuthorization() {
        val history = SyntheticPrefs()
        val store = makeStore(history)
        assertEquals(0, history.historyReads)
        assertEquals(NotificationHistoryAvailability.WAITING_FOR_POLICY, store.historyAvailability.value)
        assertNull(store.recordNotificationHistory("fixture.app", "Fixture", "Test", "Synthetic", false))
        assertFalse(store.retryNotificationHistoryRead())
        store.setNotificationHistoryPolicy(emptySet())
        assertEquals(NotificationHistoryAvailability.READY, store.historyAvailability.value)
        assertNotNull(store.recordNotificationHistory("fixture.app", "Fixture", "Test", "Synthetic", false))
        assertEquals(1, store.notificationHistory.value.size)
    }

    @Test
    fun malformedMiddleEntryNeverBecomesWritablePartialListAndRequiresExplicitRetry() {
        val original = JSONArray().put(entry("good")).put("broken").put(entry("last")).toString()
        val history = SyntheticPrefs(mapOf(HISTORY to original))
        val store = makeStore(history)
        store.setNotificationHistoryPolicy(emptySet())
        assertEquals(NotificationHistoryAvailability.UNAVAILABLE, store.historyAvailability.value)
        assertTrue(store.notificationHistory.value.isEmpty())
        assertNull(store.recordNotificationHistory("fixture.app", "Fixture", "New", "Synthetic", false))
        store.deleteNotificationHistoryItem("good")
        store.clearNotificationHistory()
        store.markNotificationAutoDismissed("good", "fixture.app")
        assertEquals(0, history.writes)
        assertEquals(original, history.values[HISTORY])
        history.values[HISTORY] = JSONArray().put(entry("good")).put(entry("blocked", "fixture.blocked")).toString()
        store.setNotificationHistoryPolicy(setOf("fixture.blocked"))
        assertEquals(NotificationHistoryAvailability.UNAVAILABLE, store.historyAvailability.value)
        assertTrue(store.retryNotificationHistoryRead())
        assertEquals(NotificationHistoryAvailability.READY, store.historyAvailability.value)
        assertEquals(listOf("good"), store.notificationHistory.value.map { it.id })
        assertEquals(1, JSONArray(history.values[HISTORY] as String).length())
    }

    @Test
    fun malformedOrWrongTypeBackingReadFailsClosedAndNoAutomaticRetryAfterPolicyLoss() {
        for (raw in listOf<Any>("", "not-json", "[] trailing data", 42, JSONArray().put(entry("bad").put("timestampMs", "now")).toString())) {
            val history = SyntheticPrefs(mapOf(HISTORY to raw))
            val store = makeStore(history)
            store.setNotificationHistoryPolicy(emptySet())
            assertEquals(NotificationHistoryAvailability.UNAVAILABLE, store.historyAvailability.value)
            val reads = history.historyReads
            store.setNotificationHistoryPolicy(null)
            assertFalse(store.retryNotificationHistoryRead())
            store.setNotificationHistoryPolicy(emptySet())
            assertEquals(reads, history.historyReads)
            assertEquals(0, history.writes)
            assertEquals(raw, history.values[HISTORY])
        }
    }

    @Test
    fun corruptionAfterReadyDoesNotGetOverwrittenByNextRecord() {
        val history = SyntheticPrefs(mapOf(HISTORY to JSONArray().put(entry("good")).toString()))
        val store = makeStore(history)
        store.setNotificationHistoryPolicy(emptySet())
        history.values[HISTORY] = "malformed"
        assertNull(store.recordNotificationHistory("fixture.app", "Fixture", "New", "Synthetic", false))
        assertEquals(NotificationHistoryAvailability.UNAVAILABLE, store.historyAvailability.value)
        assertEquals("malformed", history.values[HISTORY])
        assertEquals(0, history.writes)
    }

    @Test
    fun explicitHistoryOptOutStillDeletesUnreadablePrivateData() {
        val history = SyntheticPrefs(mapOf(HISTORY to "malformed"))
        val store = makeStore(history)
        store.setNotificationHistoryPolicy(emptySet())
        store.updateNotificationFilterConfig { it.copy(historyEnabled = false) }
        assertEquals(NotificationHistoryAvailability.DISABLED, store.historyAvailability.value)
        assertFalse(history.values.containsKey(HISTORY))
        store.updateNotificationFilterConfig { it.copy(historyEnabled = true) }
        assertEquals(NotificationHistoryAvailability.READY, store.historyAvailability.value)
        assertTrue(store.notificationHistory.value.isEmpty())
    }

    @Test
    fun failedDeletionRemainsDisabledPendingAndRequiresExplicitRetry() {
        val history = SyntheticPrefs(mapOf(HISTORY to "malformed synthetic fixture"))
        val store = makeStore(history)
        store.setNotificationHistoryPolicy(emptySet())
        val reads = history.historyReads
        history.failCommitWhen = { HISTORY in it }
        assertFalse(store.updateNotificationFilterConfig { it.copy(historyEnabled = false) })
        assertEquals(NotificationHistoryAvailability.PURGE_PENDING, store.historyAvailability.value)
        assertFalse(store.notificationFilterConfig.value.historyEnabled)
        store.setNotificationHistoryPolicy(emptySet())
        assertFalse(store.updateNotificationFilterConfig { it.copy(historyEnabled = true) })
        assertFalse(store.retryNotificationHistoryRead())
        assertNull(store.recordNotificationHistory("fixture.app", "Fixture", "Test", "Synthetic", false))
        assertEquals(reads, history.historyReads)
        assertTrue(store.notificationHistory.value.isEmpty())
        assertTrue(history.values.containsKey(HISTORY))
        history.failCommitWhen = { false }
        assertTrue(store.retryNotificationHistoryPurge())
        assertEquals(NotificationHistoryAvailability.DISABLED, store.historyAvailability.value)
        assertFalse(history.values.containsKey(HISTORY))
        assertFalse(history.values.containsKey(PURGE_PENDING))
        assertEquals(reads, history.historyReads)
    }

    @Test
    fun failedDisableFlagCannotResurrectHistoryAfterRecreation() {
        val config = SyntheticPrefs(mapOf(ENABLED to true))
        val history = SyntheticPrefs(mapOf(HISTORY to "malformed synthetic fixture"))
        fun create() = NotificationHistoryStore(config.prefs, history.prefs, nowMs = { NOW }).apply { loadFromPrefs() }
        val store = create()
        config.failCommitWhen = { it[ENABLED] == false }
        assertFalse(store.updateNotificationFilterConfig { it.copy(historyEnabled = false) })
        assertEquals(true, config.values[ENABLED])
        assertEquals(true, history.values[PURGE_PENDING])
        val recovered = create()
        assertFalse(recovered.notificationFilterConfig.value.historyEnabled)
        assertEquals(NotificationHistoryAvailability.PURGE_PENDING, recovered.historyAvailability.value)
        recovered.setNotificationHistoryPolicy(emptySet())
        assertEquals(0, history.historyReads)
        config.failCommitWhen = { false }
        assertTrue(recovered.retryNotificationHistoryPurge())
        assertEquals(false, config.values[ENABLED])
        assertFalse(history.values.containsKey(PURGE_PENDING))
        assertTrue(recovered.updateNotificationFilterConfig { it.copy(historyEnabled = true) })
        assertTrue(recovered.notificationHistory.value.isEmpty())
    }

    @Test
    fun failedCommitRamDeletionIsNotConfirmedByAbsenceAlone() {
        val history = SyntheticPrefs(mapOf(HISTORY to "malformed synthetic fixture"))
        val store = makeStore(history)
        history.failCommitWhen = { HISTORY in it }
        history.updateRamOnFailedCommit = true
        assertFalse(store.updateNotificationFilterConfig { it.copy(historyEnabled = false) })
        assertFalse(history.values.containsKey(HISTORY))
        assertEquals(NotificationHistoryAvailability.PURGE_PENDING, store.historyAvailability.value)
        assertFalse(store.retryNotificationHistoryPurge())
        history.failCommitWhen = { false }
        assertTrue(store.retryNotificationHistoryPurge())
        assertEquals(NotificationHistoryAvailability.DISABLED, store.historyAvailability.value)
    }

    companion object {
        private const val HISTORY = "notif_history_json"
        private const val ENABLED = "notif_history_opt_in_v2"
        private const val PURGE_PENDING = "notif_history_purge_pending_v1"
        private const val NOW = 100_000_000L
    }
}
