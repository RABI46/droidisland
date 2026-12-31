package com.droidisland.app.updates

import java.util.concurrent.CancellationException

private const val INSTALLED_VERSION_UNAVAILABLE = "Unable to determine installed DroidIsland version."

/** Self-update needs a comparable numeric base; tracked third-party version policy is unchanged. */
internal fun isComparableSelfVersion(version: String?): Boolean {
    val base = version?.let { releaseVersion(it.trim()) }
        ?.substringBefore("-")?.substringBefore("_")?.substringBefore(" ")?.trim()
        ?: return false
    return base.isNotBlank() && base.split(".").all { part ->
        part.isNotEmpty() && part.all(Char::isDigit) && part.toIntOrNull() != null
    }
}

internal fun compareSelfRelease(installed: String?, release: AppReleaseInfo): UpdateCheckResult =
    when {
        !isComparableSelfVersion(installed) -> UpdateCheckResult.Error(INSTALLED_VERSION_UNAVAILABLE)
        !isComparableSelfVersion(release.version) -> UpdateCheckResult.Error("GitHub release version is not comparable.")
        isNewerReleaseVersion(release.version, checkNotNull(installed)) -> UpdateCheckResult.UpdateAvailable(release)
        else -> UpdateCheckResult.UpToDate
    }

/** Preserve cache/API/Atom ordering while making unavailable observations explicit. */
internal fun resolveSelfUpdateCheck(
    installed: String?,
    cached: (String) -> UpdateCheckResult?,
    api: (String) -> UpdateCheckResult,
    atom: (String) -> UpdateCheckResult,
): UpdateCheckResult {
    if (!isComparableSelfVersion(installed)) return UpdateCheckResult.Error(INSTALLED_VERSION_UNAVAILABLE)
    val version = checkNotNull(installed)
    val cacheResult = try {
        cached(version)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        return UpdateCheckResult.Error("Unable to read the update-check cache.")
    }
    if (cacheResult != null && cacheResult !is UpdateCheckResult.Error) return cacheResult
    val apiResult = updateSourceAttempt { api(version) }
    if (apiResult != null && apiResult !is UpdateCheckResult.Error) return apiResult
    return updateSourceAttempt { atom(version) }
        ?: apiResult
        ?: UpdateCheckResult.Error("Unable to reach GitHub. Please check connection.")
}

private fun updateSourceAttempt(attempt: () -> UpdateCheckResult): UpdateCheckResult? =
    try {
        attempt()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
