package com.droidisland.app.updates

import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class SelfUpdateCheckPolicyTest {
    private val release = AppReleaseInfo("v2.0", "2.0", "Release", "", false, "fixture", 0)

    @Test fun unavailableInstalledVersionNeverReadsCacheOrFetchesUpdates() {
        for (installed in listOf(null, "", "unknown", "1.x", "999999999999.0")) {
            var attempts = 0
            val result = resolveSelfUpdateCheck(installed, { attempts++; null }, { attempts++; UpdateCheckResult.UpToDate }, { attempts++; UpdateCheckResult.UpToDate })
            assertTrue(result is UpdateCheckResult.Error)
            assertEquals(0, attempts)
            assertTrue(compareSelfRelease(installed, release) is UpdateCheckResult.Error)
        }
    }

    @Test fun comparesValidVersionsWithoutChangingReleaseOrdering() {
        assertEquals(UpdateCheckResult.UpdateAvailable(release), compareSelfRelease("1.7.0", release))
        assertEquals(UpdateCheckResult.UpToDate, compareSelfRelease("2.0", release))
        assertEquals(UpdateCheckResult.UpdateAvailable(release), compareSelfRelease("2.0-beta.2", release))
        assertTrue(compareSelfRelease("1.7.0", release.copy(version = "unknown")) is UpdateCheckResult.Error)
    }

    @Test fun cacheReadFailureIsAnExplicitErrorAndNeverPostsAnUpdate() {
        var requests = 0
        val result = resolveSelfUpdateCheck(
            "1.7.0",
            { throw ClassCastException("wrong cache preference type") },
            { requests++; UpdateCheckResult.UpdateAvailable(release) },
            { requests++; UpdateCheckResult.UpdateAvailable(release) },
        )
        assertTrue(result is UpdateCheckResult.Error)
        assertEquals(0, requests)
    }

    @Test fun stillUsesFreshMetadataForCacheMissAndFallsBackFromApiToAtom() {
        var calls = 0
        val result = resolveSelfUpdateCheck(
            "1.7.0", { null },
            { calls++; UpdateCheckResult.Error("HTTP Error: 403") },
            { version -> calls++; compareSelfRelease(version, release) },
        )
        assertEquals(UpdateCheckResult.UpdateAvailable(release), result)
        assertEquals(2, calls)
        val cached = resolveSelfUpdateCheck("1.7.0", { UpdateCheckResult.UpToDate }, { error("unused") }, { error("unused") })
        assertEquals(UpdateCheckResult.UpToDate, cached)
    }

    @Test fun cancellationIsNeverConvertedIntoAnotherRequest() {
        var atomCalls = 0
        assertThrows(CancellationException::class.java) {
            resolveSelfUpdateCheck("1.7.0", { null }, { throw CancellationException() }, { atomCalls++; UpdateCheckResult.UpToDate })
        }
        assertEquals(0, atomCalls)
    }
}
