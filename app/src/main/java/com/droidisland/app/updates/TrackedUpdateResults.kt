package com.droidisland.app.updates

sealed interface GithubReleaseFetchResult {
    data class Found(
        val tagName: String,
        val version: String,
        val releaseName: String,
        val changelog: String,
        val apkDownloadUrl: String,
        val apkFileName: String,
        val apkSizeBytes: Long,
    ) : GithubReleaseFetchResult {
        init {
            require(tagName.isNotBlank() && version.isNotBlank())
            require(apkFileName.endsWith(".apk", ignoreCase = true) && apkDownloadUrl.isNotBlank())
            require(apkSizeBytes >= 0L)
        }
    }

    /** Discovery did not complete; a negative APK assertion would be misleading. */
    data class Error(val reason: String) : GithubReleaseFetchResult {
        init {
            require(reason.isNotBlank())
        }
    }

    /** Discovery completed with no eligible release (or a definitive repository rejection). */
    data class Rejected(val reason: String) : GithubReleaseFetchResult {
        init {
            require(reason.isNotBlank())
        }
    }
}

/** A discovered release is metadata, not trusted installation authorization. */
internal fun trackedReleaseFromApi(release: GithubRelease, deviceAbis: List<String>): GithubReleaseFetchResult.Found? {
    if (release.draft || release.tag.isBlank()) return null
    val asset = bestTrackedApk(release.assets, deviceAbis) ?: return null
    if (asset.sizeBytes < 0L) return null
    return GithubReleaseFetchResult.Found(
        tagName = release.tag,
        version = releaseVersion(release.tag).ifBlank { release.tag },
        releaseName = release.name.orEmpty().ifBlank { release.tag },
        changelog = release.body.orEmpty().trim(),
        apkDownloadUrl = asset.downloadUrl,
        apkFileName = asset.name,
        apkSizeBytes = asset.sizeBytes,
    )
}

internal sealed interface ExpandedAssetsLookup {
    data class Found(val url: String, val filename: String) : ExpandedAssetsLookup
    data object NoApk : ExpandedAssetsLookup
    data object Unavailable : ExpandedAssetsLookup
}

/** Preserve existing ordered candidate search; only a complete negative search proves no APK. */
internal fun trackedReleaseFromAtom(
    entries: Sequence<GithubAtomEntry>,
    lookup: (String) -> ExpandedAssetsLookup,
    noApk: GithubReleaseFetchResult.Rejected,
    unavailable: GithubReleaseFetchResult.Error,
): GithubReleaseFetchResult {
    var incomplete = false
    for (entry in entries) {
        val tag = entry.links.lastOrNull().orEmpty().substringAfterLast("/tag/", "").trim()
        if (tag.isBlank()) {
            incomplete = true
            continue
        }
        when (val apk = lookup(tag)) {
            ExpandedAssetsLookup.Unavailable -> incomplete = true
            ExpandedAssetsLookup.NoApk -> Unit
            is ExpandedAssetsLookup.Found -> return GithubReleaseFetchResult.Found(
                tagName = tag,
                version = releaseVersion(tag).ifBlank { tag },
                releaseName = entry.title.ifBlank { tag },
                changelog = singleLineReleaseNotes(entry.content),
                apkDownloadUrl = apk.url,
                apkFileName = apk.filename,
                apkSizeBytes = 0L,
            )
        }
    }
    return if (incomplete) unavailable else noApk
}

enum class TrackedRefreshStatus { COMPLETE, PARTIAL, FAILED, NOTHING_TO_CHECK, STORAGE_UNAVAILABLE }

data class TrackedRefreshResult(
    val checked: Int = 0,
    val failed: Int = 0,
    val skipped: Int = 0,
    val notAttempted: Int = 0,
    val storageUnavailable: Boolean = false,
) {
    val status: TrackedRefreshStatus
        get() = when {
            storageUnavailable -> TrackedRefreshStatus.STORAGE_UNAVAILABLE
            checked > 0 && (failed > 0 || skipped > 0 || notAttempted > 0) -> TrackedRefreshStatus.PARTIAL
            failed > 0 || notAttempted > 0 -> TrackedRefreshStatus.FAILED
            checked > 0 -> TrackedRefreshStatus.COMPLETE
            else -> TrackedRefreshStatus.NOTHING_TO_CHECK
        }
}
