package com.droidisland.app.updates

import org.junit.Assert.*
import org.junit.Test

class TrackedUpdateResultsTest {
    private val asset = GithubReleaseAsset(
        name = "sample-arm64-v8a.apk",
        downloadUrl = "https://github.com/example/sample/releases/download/v2/sample-arm64-v8a.apk",
        sizeBytes = 20L,
        declaredDigest = null,
    )

    private fun release(tag: String, draft: Boolean = false, assets: List<GithubReleaseAsset> = listOf(asset)) =
        GithubRelease(tag, null, null, draft, false, assets.asSequence())

    @Test
    fun blankTagsAndDraftsCannotBecomeSuccessfulTrackedReleases() {
        assertNull(trackedReleaseFromApi(release(" "), listOf("arm64-v8a")))
        assertNull(trackedReleaseFromApi(release("v2", draft = true), listOf("arm64-v8a")))
    }

    @Test
    fun selectionRequiresAnApkWithUrlAndValidSize() {
        assertNull(trackedReleaseFromApi(release("v2", assets = listOf(asset.copy(name = "sample.zip"))), emptyList()))
        assertNull(trackedReleaseFromApi(release("v2", assets = listOf(asset.copy(downloadUrl = ""))), emptyList()))
        assertNull(trackedReleaseFromApi(release("v2", assets = listOf(asset.copy(sizeBytes = -1L))), emptyList()))
    }

    @Test
    fun foundContainsCompleteReleaseMetadataAndMayNotBeConstructedWithBlankTag() {
        val found = trackedReleaseFromApi(release("v2.0"), listOf("arm64-v8a"))!!
        assertEquals("v2.0", found.tagName)
        assertEquals(asset.downloadUrl, found.apkDownloadUrl)
        assertEquals(asset.sizeBytes, found.apkSizeBytes)
        assertTrue(runCatching { found.copy(tagName = "") }.isFailure)
        assertTrue(runCatching { GithubReleaseFetchResult.Rejected("") }.isFailure)
    }

    @Test
    fun unavailableExpandedAssetsDoNotBecomeDefinitiveNoApk() {
        val entries = sequenceOf(
            GithubAtomEntry("New", listOf("https://github.com/example/sample/releases/tag/v2"), ""),
            GithubAtomEntry("Old", listOf("https://github.com/example/sample/releases/tag/v1"), ""),
        )
        val noApk = GithubReleaseFetchResult.Rejected("No APK")
        val unavailable = GithubReleaseFetchResult.Error("Discovery unavailable")
        assertEquals(unavailable, trackedReleaseFromAtom(entries, {
            if (it == "v2") ExpandedAssetsLookup.Unavailable else ExpandedAssetsLookup.NoApk
        }, noApk, unavailable))
        assertEquals(noApk, trackedReleaseFromAtom(entries, { ExpandedAssetsLookup.NoApk }, noApk, unavailable))
        val found = trackedReleaseFromAtom(entries, {
            if (it == "v2") ExpandedAssetsLookup.Unavailable
            else ExpandedAssetsLookup.Found(asset.downloadUrl, asset.name)
        }, noApk, unavailable) as GithubReleaseFetchResult.Found
        assertEquals("v1", found.tagName)
        assertEquals(unavailable, trackedReleaseFromAtom(
            sequenceOf(GithubAtomEntry("Malformed", emptyList(), "")),
            { error("No tag to query") }, noApk, unavailable,
        ))
    }

    @Test
    fun malformedApiAssetsCannotBeTreatedAsAnEmptyList() {
        val missing = org.json.JSONArray("""[{"tag_name":"v2"}]""")
        val wrongType = org.json.JSONArray("""[{"tag_name":"v2","assets":{}}]""")
        val malformedApk = org.json.JSONArray("""[{"tag_name":"v2","assets":[{"name":"app.apk"}]}]""")
        for (invalid in listOf(missing, wrongType, malformedApk)) {
            assertTrue(runCatching {
                parseGithubReleases(invalid, requireCompleteAssets = true).forEach {
                    trackedReleaseFromApi(it, emptyList())
                }
            }.isFailure)
        }
        val empty = org.json.JSONArray("""[{"tag_name":"v2","assets":[]}]""")
        assertNull(trackedReleaseFromApi(parseGithubReleases(empty, requireCompleteAssets = true).first(), emptyList()))
    }

    @Test
    fun bulkOutcomesDoNotReportCompleteWhenAnyRepositoryFailedOrWasRemoved() {
        assertEquals(TrackedRefreshStatus.COMPLETE, TrackedRefreshResult(checked = 2).status)
        assertEquals(TrackedRefreshStatus.PARTIAL, TrackedRefreshResult(checked = 1, failed = 1).status)
        assertEquals(TrackedRefreshStatus.PARTIAL, TrackedRefreshResult(checked = 1, skipped = 1).status)
        assertEquals(TrackedRefreshStatus.FAILED, TrackedRefreshResult(failed = 2).status)
        assertEquals(TrackedRefreshStatus.NOTHING_TO_CHECK, TrackedRefreshResult(skipped = 1).status)
        assertEquals(TrackedRefreshStatus.STORAGE_UNAVAILABLE, TrackedRefreshResult(checked = 1, notAttempted = 2, storageUnavailable = true).status)
    }
}
