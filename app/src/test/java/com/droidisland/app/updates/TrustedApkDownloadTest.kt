package com.droidisland.app.updates

import org.junit.Assert.*
import org.junit.Test
import java.net.URI

class TrustedApkDownloadTest {
    @Test fun releaseUrlBelongsToTheTrackedRepository() {
        val url = "https://github.com/RABI46/droidisland/releases/download/v1.3/Droidisland.apk"
        assertTrue(TrustedApkDownload.isReleaseUrl(url, "RABI46", "droidisland"))
        assertFalse(TrustedApkDownload.isReleaseUrl(url, "RABI46", "different"))
    }

    @Test fun aReleaseAssetMayUseAGitHubDownloadHost() {
        val url = URI("https://release-assets.githubusercontent.com/asset")
        assertTrue(TrustedApkDownload.isTrusted(url))
        assertFalse(TrustedApkDownload.isReleaseUrl(url.toString(), "RABI46", "droidisland"))
    }

    @Test fun onlyHttpsAndListedHostsAreAllowed() {
        val invalid =
            listOf(
                "https://example.org/Droidisland.apk",
                "http://github.com/",
                "https://github.com:8443/",
                "https://github.com/path#fragment",
            )
        invalid.forEach { assertFalse(TrustedApkDownload.isTrusted(URI(it))) }
    }
}
