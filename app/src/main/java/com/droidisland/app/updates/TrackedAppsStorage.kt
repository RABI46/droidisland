package com.droidisland.app.updates

import org.json.JSONArray
import org.json.JSONObject

internal enum class TrackedAppsStorageFailure {
    READ, MALFORMED, WRITE,
}

internal sealed interface TrackedAppsStorageState {
    data class Ready(val apps: List<TrackedGithubApp>) : TrackedAppsStorageState
    data class Unavailable(val reason: TrackedAppsStorageFailure) : TrackedAppsStorageState
}

/** A read failure is not an empty writable store. Explicit retry is required before writing again. */
internal class TrackedAppsStorage(
    private val read: () -> String?,
    private val write: (String) -> Boolean,
) {
    private data class FailedWrite(
        val before: TrackedAppsStorageState.Ready,
        val candidate: TrackedAppsStorageState.Ready,
    )

    private var failedWrite: FailedWrite? = null

    var state: TrackedAppsStorageState = load()
        private set

    fun retry(): TrackedAppsStorageState {
        val observed = load()
        // SharedPreferences can expose a failed commit's candidate in its RAM cache.
        // Reading it again cannot establish that the candidate reached persistent storage.
        state = if (failedWrite != null && observed is TrackedAppsStorageState.Ready) {
            TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE)
        } else {
            observed
        }
        return state
    }

    /** Explicitly retry the previous save, but never overwrite an unexpected list. */
    fun retryFailedWrite(): Boolean {
        val pending = failedWrite ?: return false
        val observed = load()
        if (observed !is TrackedAppsStorageState.Ready) {
            state = observed
            return false
        }
        if (observed != pending.before && observed != pending.candidate) {
            state = TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE)
            return false
        }
        return commit(pending)
    }

    fun verifyCurrent(): Boolean {
        if (state !is TrackedAppsStorageState.Ready) return false
        // Check the persisted data again before replacing it, including a wrong preference type.
        val current = load()
        if (current !is TrackedAppsStorageState.Ready) {
            state = current
            return false
        }
        // Do not overwrite storage changed since our last successful read/write.
        if (current != state) {
            state = current
            return false
        }
        return true
    }

    fun replace(apps: List<TrackedGithubApp>): Boolean {
        if (!verifyCurrent()) return false
        val before = state as? TrackedAppsStorageState.Ready ?: return false
        return commit(FailedWrite(before, TrackedAppsStorageState.Ready(apps.toList())))
    }

    private fun commit(attempt: FailedWrite): Boolean {
        return try {
            if (!write(encodeTrackedApps(attempt.candidate.apps))) {
                failedWrite = attempt
                state = TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE)
                return false
            }
            failedWrite = null
            state = attempt.candidate
            true
        } catch (_: Exception) {
            failedWrite = attempt
            state = TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.WRITE)
            false
        }
    }

    private fun load(): TrackedAppsStorageState {
        val raw = try {
            read()
        } catch (_: Exception) {
            return TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.READ)
        }
        if (raw == null) return TrackedAppsStorageState.Ready(emptyList())
        return try {
            TrackedAppsStorageState.Ready(decodeTrackedApps(raw))
        } catch (_: Exception) {
            TrackedAppsStorageState.Unavailable(TrackedAppsStorageFailure.MALFORMED)
        }
    }
}

private fun validateTrackedAppRecord(obj: JSONObject) {
    for (key in listOf("id", "owner", "repo")) {
        require((obj.get(key) as? String)?.isNotBlank() == true)
    }
    for (key in listOf(
        "displayName", "detectedPackageName", "latestTag", "latestVersion", "latestReleaseName",
        "latestChangelog", "apkDownloadUrl", "apkFileName", "lastNotifiedTag", "pendingNotificationTag",
    )) {
        require(!obj.has(key) || obj.get(key) is String)
    }
    require(!obj.has("notifyNewReleases") || obj.get("notifyNewReleases") is Boolean)
    require(!obj.has("packageLinkedExplicitly") || obj.get("packageLinkedExplicitly") is Boolean)
    for (key in listOf("apkSizeBytes", "lastCheckedTimeMs")) {
        if (obj.has(key)) {
            val value = obj.get(key)
            require(value is Int || value is Long)
            require((value as Number).toLong() >= 0)
        }
    }
}

internal fun decodeTrackedApps(raw: String): List<TrackedGithubApp> {
    val tokener = org.json.JSONTokener(raw)
    val arr = tokener.nextValue() as? JSONArray ?: error("Expected array")
    require(tokener.nextClean() == 0.toChar())
    val list = mutableListOf<TrackedGithubApp>()
    for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        validateTrackedAppRecord(obj)
        list.add(
            TrackedGithubApp(
                id = obj.optString("id"),
                owner = obj.optString("owner"),
                repo = obj.optString("repo"),
                displayName = obj.optString("displayName").ifBlank { obj.optString("repo") },
                notifyNewReleases = obj.optBoolean("notifyNewReleases", true),
                detectedPackageName = obj.optString("detectedPackageName", ""),
                latestTag = obj.optString("latestTag", ""),
                latestVersion = obj.optString("latestVersion", ""),
                latestReleaseName = obj.optString("latestReleaseName", ""),
                latestChangelog = obj.optString("latestChangelog", ""),
                apkDownloadUrl = obj.optString("apkDownloadUrl", ""),
                apkFileName = obj.optString("apkFileName", ""),
                apkSizeBytes = obj.optLong("apkSizeBytes", 0L),
                lastNotifiedTag = obj.optString("lastNotifiedTag", ""),
                lastCheckedTimeMs = obj.optLong("lastCheckedTimeMs", 0L),
                pendingNotificationTag = obj.optString("pendingNotificationTag", ""),
                packageLinkedExplicitly = obj.optBoolean("packageLinkedExplicitly", false),
            ),
        )
    }
    require(list.map { it.id }.distinct().size == list.size)
    require(list.map { it.owner.lowercase() to it.repo.lowercase() }.distinct().size == list.size)
    return list
}

internal fun encodeTrackedApps(list: List<TrackedGithubApp>): String {
    val arr = JSONArray()
    list.forEach { app ->
        arr.put(
            JSONObject().apply {
                put("id", app.id)
                put("owner", app.owner)
                put("repo", app.repo)
                put("displayName", app.displayName)
                put("notifyNewReleases", app.notifyNewReleases)
                put("detectedPackageName", app.detectedPackageName)
                put("latestTag", app.latestTag)
                put("latestVersion", app.latestVersion)
                put("latestReleaseName", app.latestReleaseName)
                put("latestChangelog", app.latestChangelog)
                put("apkDownloadUrl", app.apkDownloadUrl)
                put("apkFileName", app.apkFileName)
                put("apkSizeBytes", app.apkSizeBytes)
                put("lastNotifiedTag", app.lastNotifiedTag)
                put("lastCheckedTimeMs", app.lastCheckedTimeMs)
                put("pendingNotificationTag", app.pendingNotificationTag)
                put("packageLinkedExplicitly", app.packageLinkedExplicitly)
            },
        )
    }
    return arr.toString()
}
