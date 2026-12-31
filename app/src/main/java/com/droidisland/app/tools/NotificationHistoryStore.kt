package com.droidisland.app.tools

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

data class NotificationHistoryEntry(
    val id: String =
        java.util.UUID
            .randomUUID()
            .toString(),
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val autoDismissed: Boolean = false,
)

data class NotificationFilterConfig(
    val historyEnabled: Boolean = false,
    val keywordFilterEnabled: Boolean = false,
    val keywords: List<String> = emptyList(),
    val keywordsAvailable: Boolean = true,
)

internal enum class NotificationHistoryAvailability { DISABLED, PURGE_PENDING, WAITING_FOR_POLICY, READY, UNAVAILABLE }

/**
 * Owns notification filter preferences and private history. History is excluded from
 * backup and transfer; the listener supplies a hydrated package policy before reads.
 */
internal class NotificationHistoryStore(
    private val prefs: SharedPreferences,
    private val historyPrefs: SharedPreferences,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private val _notificationFilterConfig = MutableStateFlow(NotificationFilterConfig(keywordsAvailable = false))
    val notificationFilterConfig: StateFlow<NotificationFilterConfig> = _notificationFilterConfig.asStateFlow()

    private val keywordStorage = AutomationRuleStorage(
        read = { prefs.getString(KEY_NOTIF_FILTER_KEYWORDS, null)?.let(::decodeSpamKeywords) ?: emptyList() },
        write = { keywords: List<String> ->
            prefs.edit().putString(KEY_NOTIF_FILTER_KEYWORDS, serializeStringList(keywords)).apply()
        },
    )

    @Synchronized
    fun retrySpamKeywordsRead(): Boolean {
        val success = keywordStorage.retryRead()
        _notificationFilterConfig.value = _notificationFilterConfig.value.copy(
            keywords = keywordStorage.rules.value.orEmpty(),
            keywordsAvailable = success,
        )
        return success
    }

    private var notificationHistoryBlockedPackages: Set<String>? = null
    private var historyReadFailed = false
    private val _historyAvailability = MutableStateFlow(NotificationHistoryAvailability.DISABLED)
    val historyAvailability = _historyAvailability.asStateFlow()
    private val _notificationHistory = MutableStateFlow<List<NotificationHistoryEntry>>(emptyList())
    val notificationHistory: StateFlow<List<NotificationHistoryEntry>> = _notificationHistory.asStateFlow()

    @Synchronized
    fun loadFromPrefs() {
        // Load Notification Filter & History
        keywordStorage.retryRead()
        val pending = runCatching { historyPrefs.getBoolean(KEY_HISTORY_PURGE_PENDING, false) }.getOrNull()
        val optedIn = runCatching { prefs.getBoolean(KEY_NOTIF_HISTORY_ENABLED, false) }.getOrNull()
        _notificationFilterConfig.value =
            NotificationFilterConfig(
                historyEnabled = pending == false && optedIn == true,
                keywordFilterEnabled = prefs.getBoolean(KEY_NOTIF_FILTER_ENABLED, false),
                keywords = keywordStorage.rules.value.orEmpty(),
                keywordsAvailable = keywordStorage.rules.value != null,
            )
        _notificationHistory.value = emptyList()
        when {
            pending == true -> {
                // A former opt-out is known: do not read history or enable recording until deletion is confirmed.
                _historyAvailability.value = NotificationHistoryAvailability.PURGE_PENDING
            }
            pending == null || optedIn == null -> {
                // Unknown preference contents are not consent to read or erase private data.
                _historyAvailability.value = NotificationHistoryAvailability.UNAVAILABLE
            }
            !optedIn -> {
                // Prior opt-out/default-off still guarantees an explicit purge of any existing history.
                clearForOptOut()
            }
            else -> {
                // A previous release enabled history by default. Never import its private contents.
                if (prefs.contains(KEY_NOTIF_HISTORY_JSON)) prefs.edit().remove(KEY_NOTIF_HISTORY_JSON).apply()
                _historyAvailability.value = NotificationHistoryAvailability.WAITING_FOR_POLICY
            }
        }
    }

    /** Null hides history without erasing permitted records during transient settings I/O failure. */
    @Synchronized
    fun setNotificationHistoryPolicy(blockedPackages: Set<String>?) {
        notificationHistoryBlockedPackages = blockedPackages?.toSet()
        if (!_notificationFilterConfig.value.historyEnabled) {
            _notificationHistory.value = emptyList()
            // Do not turn a failed purge or unavailable consent read into an apparent success.
            return
        }
        if (blockedPackages == null) {
            _notificationHistory.value = emptyList()
            _historyAvailability.value = NotificationHistoryAvailability.WAITING_FOR_POLICY
            return
        }
        if (historyReadFailed) {
            markHistoryUnavailable()
            return
        }
        loadAuthorizedHistory(blockedPackages)
    }

    /** Retry only under the current, already-authorized package policy; never overwrite unread data. */
    @Synchronized
    fun retryNotificationHistoryRead(): Boolean {
        if (!_notificationFilterConfig.value.historyEnabled) {
            if (_historyAvailability.value != NotificationHistoryAvailability.UNAVAILABLE) return false
            loadFromPrefs()
            if (!_notificationFilterConfig.value.historyEnabled) {
                return _historyAvailability.value == NotificationHistoryAvailability.DISABLED
            }
            val blocked = notificationHistoryBlockedPackages
            return if (blocked != null) loadAuthorizedHistory(blocked) else true
        }
        val blockedPackages = notificationHistoryBlockedPackages ?: return false
        return loadAuthorizedHistory(blockedPackages)
    }

    private fun markHistoryUnavailable() {
        historyReadFailed = true
        _notificationHistory.value = emptyList()
        _historyAvailability.value = NotificationHistoryAvailability.UNAVAILABLE
    }

    private fun readCompleteHistory(): Result<List<NotificationHistoryEntry>> =
        runCatching {
            val raw = historyPrefs.getString(KEY_NOTIF_HISTORY_JSON, null)
            if (raw == null) emptyList() else decodeNotificationHistory(raw)
        }

    private fun loadAuthorizedHistory(blockedPackages: Set<String>): Boolean {
        val observed = readCompleteHistory().getOrElse {
            markHistoryUnavailable()
            return false
        }
        val allowed =
            observed
                .filter { it.packageName !in blockedPackages && it.timestampMs >= nowMs() - HISTORY_MAX_AGE_MS }
                .take(HISTORY_MAX_ENTRIES)
        // Apply existing retention/privacy policy only after the entire record is understood.
        if (allowed != observed && !writeHistory(allowed)) return false
        historyReadFailed = false
        _notificationHistory.value = allowed
        _historyAvailability.value = NotificationHistoryAvailability.READY
        return true
    }

    private fun canMutateHistory(): Boolean {
        if (!_notificationFilterConfig.value.historyEnabled ||
            notificationHistoryBlockedPackages == null ||
            historyReadFailed ||
            _historyAvailability.value != NotificationHistoryAvailability.READY
        ) return false
        // An unexpected or corrupt backing value must not be replaced from our old snapshot.
        val current = readCompleteHistory().getOrElse {
            markHistoryUnavailable()
            return false
        }
        if (current != _notificationHistory.value) {
            markHistoryUnavailable()
            return false
        }
        return true
    }

    private fun writeHistory(entries: List<NotificationHistoryEntry>): Boolean =
        runCatching {
            val editor = historyPrefs.edit()
            if (entries.isEmpty()) editor.remove(KEY_NOTIF_HISTORY_JSON)
            else editor.putString(KEY_NOTIF_HISTORY_JSON, serializeNotificationHistory(entries))
            editor.apply()
        }.fold(
            onSuccess = { true },
            onFailure = {
                markHistoryUnavailable()
                false
            },
        )

    @Synchronized
    fun updateNotificationFilterConfig(update: (NotificationFilterConfig) -> NotificationFilterConfig): Boolean {
        val previous = _notificationFilterConfig.value
        val requested = update(previous)
        val historyAccepted = when {
            requested.historyEnabled == previous.historyEnabled -> true
            !requested.historyEnabled -> clearForOptOut()
            _historyAvailability.value != NotificationHistoryAvailability.DISABLED -> false
            else -> {
                // Opt-in follows only confirmed deletion and a new explicit user change.
                val enabled = runCatching {
                    prefs.edit().putBoolean(KEY_NOTIF_HISTORY_ENABLED, true).commit() &&
                        prefs.getBoolean(KEY_NOTIF_HISTORY_ENABLED, false)
                }.getOrDefault(false)
                if (enabled) {
                    _notificationFilterConfig.value = previous.copy(historyEnabled = true)
                    setNotificationHistoryPolicy(notificationHistoryBlockedPackages)
                } else {
                    // A failed commit may have changed RAM; preserve the off state and retry privacy cleanup.
                    clearForOptOut()
                }
                enabled
            }
        }
        val accepted = if (requested.keywords != previous.keywords) {
            keywordStorage.update { requested.keywords }
        } else true
        val next = requested.copy(
            historyEnabled = _notificationFilterConfig.value.historyEnabled,
            keywords = keywordStorage.rules.value.orEmpty(),
            keywordsAvailable = keywordStorage.rules.value != null,
        )
        _notificationFilterConfig.value = next
        // Never allow an unrelated asynchronous keyword preference write to re-enable history.
        prefs.edit().putBoolean(KEY_NOTIF_FILTER_ENABLED, next.keywordFilterEnabled).apply()
        return accepted && historyAccepted
    }

    @Synchronized
    fun addSpamKeyword(keyword: String): Boolean {
        val trimmed = keyword.trim()
        if (trimmed.isBlank() || !_notificationFilterConfig.value.keywordsAvailable) return false
        return updateNotificationFilterConfig { cfg ->
            if (cfg.keywords.any { it.equals(trimmed, ignoreCase = true) }) {
                cfg
            } else {
                cfg.copy(keywords = cfg.keywords + trimmed)
            }
        }
    }

    @Synchronized
    fun removeSpamKeyword(keyword: String): Boolean {
        if (!_notificationFilterConfig.value.keywordsAvailable) return false
        return updateNotificationFilterConfig { cfg ->
            cfg.copy(keywords = cfg.keywords.filterNot { it == keyword })
        }
    }

    fun matchesSpamKeyword(
        title: String?,
        text: String?,
        appName: String?,
    ): Boolean {
        val cfg = _notificationFilterConfig.value
        if (!cfg.keywordFilterEnabled || !cfg.keywordsAvailable || cfg.keywords.isEmpty()) return false
        val haystack = "${title.orEmpty()} ${text.orEmpty()} ${appName.orEmpty()}".lowercase()
        return cfg.keywords.any { kw ->
            val t = kw.trim().lowercase()
            t.isNotEmpty() && haystack.contains(t)
        }
    }

    @Synchronized
    fun recordNotificationHistory(
        packageName: String,
        appName: String,
        title: String,
        text: String,
        autoDismissed: Boolean,
    ): String? {
        val blockedPackages = notificationHistoryBlockedPackages ?: return null
        if (packageName in blockedPackages || !canMutateHistory()) return null
        val now = nowMs()
        val current = _notificationHistory.value
        val top = current.firstOrNull()
        if (top != null &&
            top.packageName == packageName &&
            top.title == title &&
            top.text == text &&
            (now - top.timestampMs) < 2500L
        ) {
            return null
        }
        val entry =
            NotificationHistoryEntry(
                packageName = packageName,
                appName = appName,
                title = title,
                text = text,
                timestampMs = now,
                autoDismissed = autoDismissed,
            )
        val cutoff = now - HISTORY_MAX_AGE_MS
        val updated =
            (listOf(entry) + current)
                .filter { it.timestampMs >= cutoff }
                .take(HISTORY_MAX_ENTRIES)
        if (!writeHistory(updated)) return null
        _notificationHistory.value = updated
        return entry.id
    }

    /** A cancellation request alone is not proof of dismissal. Update only the exact existing row. */
    @Synchronized
    fun markNotificationAutoDismissed(id: String, packageName: String) {
        val blockedPackages = notificationHistoryBlockedPackages ?: return
        if (packageName in blockedPackages || !canMutateHistory()) return
        val current = _notificationHistory.value
        if (current.none { it.id == id && it.packageName == packageName && !it.autoDismissed }) return
        val updated = current.map {
            if (it.id == id && it.packageName == packageName) it.copy(autoDismissed = true) else it
        }
        if (writeHistory(updated)) _notificationHistory.value = updated
    }

    @Synchronized
    fun clearNotificationHistory() {
        if (!canMutateHistory()) return
        if (writeHistory(emptyList())) _notificationHistory.value = emptyList()
    }

    /** Retry only a known opt-out; no read permission or history content is required. */
    @Synchronized
    fun retryNotificationHistoryPurge(): Boolean {
        if (_notificationFilterConfig.value.historyEnabled ||
            _historyAvailability.value != NotificationHistoryAvailability.PURGE_PENDING
        ) return false
        return clearForOptOut()
    }

    /** Existing explicit history opt-out is a privacy deletion, even when a read failed. */
    private fun clearForOptOut(): Boolean {
        _notificationFilterConfig.value = _notificationFilterConfig.value.copy(historyEnabled = false)
        _notificationHistory.value = emptyList()
        _historyAvailability.value = NotificationHistoryAvailability.PURGE_PENDING
        // The private pending marker blocks opt-in after restart if persisting the disabled flag fails.
        val confirmed = confirmHistoryPurge(
            markPending = {
                historyPrefs.edit().putBoolean(KEY_HISTORY_PURGE_PENDING, true).commit() &&
                    historyPrefs.getBoolean(KEY_HISTORY_PURGE_PENDING, false)
            },
            disableRecording = {
                prefs.edit().putBoolean(KEY_NOTIF_HISTORY_ENABLED, false).remove(KEY_NOTIF_HISTORY_JSON).commit() &&
                    !prefs.getBoolean(KEY_NOTIF_HISTORY_ENABLED, true) && !prefs.contains(KEY_NOTIF_HISTORY_JSON)
            },
            purge = { keepPending ->
                val editor = historyPrefs.edit().remove(KEY_NOTIF_HISTORY_JSON)
                if (keepPending) editor.putBoolean(KEY_HISTORY_PURGE_PENDING, true)
                else editor.remove(KEY_HISTORY_PURGE_PENDING)
                editor.commit() && !historyPrefs.contains(KEY_NOTIF_HISTORY_JSON) &&
                    (if (keepPending) historyPrefs.getBoolean(KEY_HISTORY_PURGE_PENDING, false)
                     else !historyPrefs.contains(KEY_HISTORY_PURGE_PENDING))
            },
        )
        historyReadFailed = !confirmed
        if (confirmed) _historyAvailability.value = NotificationHistoryAvailability.DISABLED
        return confirmed
    }

    @Synchronized
    fun deleteNotificationHistoryItem(id: String) {
        if (!canMutateHistory()) return
        val updated = _notificationHistory.value.filterNot { it.id == id }
        if (updated != _notificationHistory.value && writeHistory(updated)) _notificationHistory.value = updated
    }

    private fun serializeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun serializeNotificationHistory(list: List<NotificationHistoryEntry>): String {
        val arr = JSONArray()
        for (e in list) {
            val o = JSONObject()
            o.put("id", e.id)
            o.put("packageName", e.packageName)
            o.put("appName", e.appName)
            o.put("title", e.title)
            o.put("text", e.text)
            o.put("timestampMs", e.timestampMs)
            o.put("autoDismissed", e.autoDismissed)
            arr.put(o)
        }
        return arr.toString()
    }

    companion object {
        private const val KEY_NOTIF_HISTORY_ENABLED = "notif_history_opt_in_v2"
        private const val KEY_NOTIF_FILTER_ENABLED = "notif_filter_enabled"
        private const val KEY_NOTIF_FILTER_KEYWORDS = "notif_filter_keywords"
        private const val KEY_NOTIF_HISTORY_JSON = "notif_history_json"
        private const val KEY_HISTORY_PURGE_PENDING = "notif_history_purge_pending_v1"
        private const val HISTORY_MAX_ENTRIES = 50
        private const val HISTORY_MAX_AGE_MS = 24L * 60 * 60 * 1000
    }
}

/** No partial or coercive decode: a single malformed record invalidates the complete snapshot. */
internal fun decodeNotificationHistory(raw: String): List<NotificationHistoryEntry> {
    val parser = JSONTokener(raw)
    val array = parser.nextValue() as? JSONArray ?: error("Invalid history array")
    require(parser.nextClean() == '\u0000')
    val ids = mutableSetOf<String>()
    return List(array.length()) { index ->
        val entry = array.getJSONObject(index)
        fun text(key: String): String = entry.get(key) as? String ?: error("Invalid history text")
        val id = text("id")
        val packageName = text("packageName")
        require(id.isNotBlank() && packageName.isNotBlank() && ids.add(id))
        val timestamp = entry.get("timestampMs")
        require(timestamp is Int || timestamp is Long)
        val timestampMs = (timestamp as Number).toLong()
        require(timestampMs > 0L)
        val autoDismissed = entry.get("autoDismissed") as? Boolean ?: error("Invalid history flag")
        NotificationHistoryEntry(
            id = id,
            packageName = packageName,
            appName = text("appName"),
            title = text("title"),
            text = text("text"),
            timestampMs = timestampMs,
            autoDismissed = autoDismissed,
        )
    }
}
