package com.droidisland.app.updates

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class GithubReleaseDiscoveryTest {
    @Test
    fun keepsReleaseOrderDraftFlagAndDeclaredDigestWithoutSelectingForEitherCaller() {
        val fixtures = JSONArray(
            """
            [
              {"tag_name":" v2.1-beta.1 ","name":"Beta","body":" Notes ","prerelease":true,"draft":true,
               "assets":[{"name":"universal.apk","size":12,"browser_download_url":"https://github.com/x/y/releases/download/v2.1/universal.apk",
                          "digest":"sha256:example"},{"name":"arm64-v8a.apk","size":13,"browser_download_url":"https://github.com/x/y/releases/download/v2.1/arm64-v8a.apk"}]},
              {"tag_name":"v2.0","assets":[]}
            ]
            """.trimIndent(),
        )
        val releases = parseGithubReleases(fixtures).toList()
        assertEquals(listOf("v2.1-beta.1", "v2.0"), releases.map { it.tag })
        assertTrue(releases.first().draft)
        assertTrue(releases.first().prerelease)
        assertEquals(" Notes ", releases.first().body)
        assertNull(releases.last().name)
        val assets = releases.first().assets.toList()
        assertEquals(listOf("universal.apk", "arm64-v8a.apk"), assets.map { it.name })
        assertEquals("sha256:example", assets.first().declaredDigest)
        assertEquals(12L, assets.first().sizeBytes)
        assertNull(assets.last().declaredDigest)
        assertEquals("arm64-v8a.apk", bestTrackedApk(assets.asSequence(), listOf("arm64-v8a"))?.name)
    }

    @Test
    fun trackedSelectionRejectsBlankUrlsAndPrefersMatchingNonDebugApk() {
        fun asset(name: String, url: String = "fixture") = GithubReleaseAsset(name, url, 0, null)
        val assets = sequenceOf(
            asset("readme.txt"),
            asset("arm64-v8a.apk", ""),
            asset("universal.apk"),
            asset("arm64-v8a-debug.apk"),
            asset("arm64-v8a-release.apk"),
        )
        assertEquals("arm64-v8a-release.apk", bestTrackedApk(assets, listOf("arm64-v8a", "armeabi-v7a"))?.name)
        assertNull(bestTrackedApk(sequenceOf(asset("readme.txt")), emptyList()))
    }

    @Test
    fun keepsExistingVersionComparisonAndDiscoveryUrls() {
        assertEquals("2.0", releaseVersion("v2.0"))
        assertTrue(isNewerReleaseVersion("v1.10", "1.9"))
        assertFalse(isNewerReleaseVersion("1.2.0-beta.3", "1.2.0"))
        assertTrue(isNewerReleaseVersion("1.2.0", "1.2.0-beta.3"))
        assertEquals("https://api.github.com/repos/RABI46/droidisland/releases", githubReleaseApiUrl("RABI46", "droidisland"))
        assertEquals("https://api.github.com/repos/x/y/releases?per_page=10", githubReleaseApiUrl("x", "y", 10))
        assertEquals("https://github.com/x/y/releases.atom", githubReleaseAtomUrl("x", "y"))
    }

    @Test
    fun preservesDifferentNotesPresentations() {
        val html = "<p>Fix &amp; verify</p><ul><li>Second</li></ul>"
        assertEquals("Fix & verify\n• Second", multilineReleaseNotes(html))
        assertEquals("Fix & verify Second", singleLineReleaseNotes(html))
    }
}
