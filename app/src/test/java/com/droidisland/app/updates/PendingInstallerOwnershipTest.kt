package com.droidisland.app.updates

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PendingInstallerOwnershipTest {
    @get:Rule val folder = TemporaryFolder()

    private val ownership = PendingInstallerOwnership()
    private val self = InstallerOwner.Self(AppReleaseInfo("v2", "2", "Two", "", false, "fixture", 0))
    private val tracked = InstallerOwner.Tracked("example_repo")

    @Test
    fun onlyNewestExplicitRequestCanFinishDownloadOrResume() {
        val older = ownership.begin(self)
        val oldFile = folder.newFile()
        val newer = ownership.begin(tracked)
        val newFile = folder.newFile()
        assertTrue(ownership.submit(older, oldFile, { true }, { error("stale request verified") }, { error("stale request launched") }) is InstallRequestResult.Failed)
        assertFalse(oldFile.exists())
        var launches = 0
        assertEquals(InstallRequestResult.PermissionRequired,
            ownership.submit(newer, newFile, { true }, { ApkCheck.Valid }) {
                launches++
                if (launches == 1) InstallRequestResult.PermissionRequired else InstallRequestResult.InstallerLaunched
            })
        assertNull(ownership.resume { false })
        assertEquals(1, launches)
        assertEquals(ResumedInstaller(tracked, InstallRequestResult.InstallerLaunched), ownership.resume { true })
        assertNull(ownership.resume { true })
        assertEquals(2, launches)
        assertTrue(newFile.exists())
    }

    @Test
    fun supersedingPendingSettingsHandoffDeletesOnlyOwnedFile() {
        val first = ownership.begin(self)
        val old = folder.newFile()
        assertEquals(InstallRequestResult.PermissionRequired,
            ownership.submit(first, old, { true }, { ApkCheck.Valid }, { InstallRequestResult.PermissionRequired }))
        val latest = ownership.begin(tracked)
        assertFalse(old.exists())
        ownership.cancel(first)
        val current = folder.newFile()
        assertEquals(InstallRequestResult.InstallerLaunched,
            ownership.submit(latest, current, { true }, { ApkCheck.Valid }, { InstallRequestResult.InstallerLaunched }))
        assertTrue(current.exists())
        assertNull(ownership.resume { true })
    }

    @Test
    fun removingTrackedAppCancelsPermissionReturnAndInFlightDownload() {
        val request = ownership.begin(tracked)
        val file = folder.newFile()
        assertEquals(InstallRequestResult.PermissionRequired,
            ownership.submit(request, file, { true }, { ApkCheck.Valid }, { InstallRequestResult.PermissionRequired }))
        ownership.cancelTracked("unrelated")
        assertTrue(file.exists())
        ownership.cancelTracked(tracked.appId)
        assertFalse(file.exists())
        assertNull(ownership.resume { true })

        val inFlight = ownership.begin(tracked)
        ownership.cancelTracked(tracked.appId)
        val later = folder.newFile()
        assertTrue(ownership.submit(inFlight, later, { true }, { ApkCheck.Valid }, { error("removed app dispatched") }) is InstallRequestResult.Failed)
        assertFalse(later.exists())
    }

    @Test
    fun permissionReturnRevalidatesAndRejectsChangedOrNoLongerAllowedFile() {
        for (revoked in listOf(false, true)) {
            val request = ownership.begin(self)
            val file = folder.newFile()
            var allowed = true
            var verify: ApkCheck = ApkCheck.Valid
            var launches = 0
            ownership.submit(request, file, { allowed }, { verify }) {
                launches++
                InstallRequestResult.PermissionRequired
            }
            if (revoked) allowed = false else verify = ApkCheck.Invalid("changed file")
            val resumed = ownership.resume { true }
            assertTrue(resumed?.outcome is InstallRequestResult.Failed)
            assertFalse(file.exists())
            assertEquals(1, launches)
            assertNull(ownership.resume { true })
        }
    }

    @Test
    fun unrelatedSelfCancelDoesNotClearTrackedPendingAndDuplicateSubmitCannotDeleteHandedOffFile() {
        val request = ownership.begin(tracked)
        val file = folder.newFile()
        var launches = 0
        ownership.submit(request, file, { true }, { ApkCheck.Valid }) {
            launches++
            if (launches == 1) InstallRequestResult.PermissionRequired else InstallRequestResult.InstallerLaunched
        }
        ownership.cancelSelf()
        assertEquals(ResumedInstaller(tracked, InstallRequestResult.InstallerLaunched), ownership.resume { true })
        assertTrue(ownership.submit(request, file, { true }, { ApkCheck.Valid }, { error("duplicate handoff") }) is InstallRequestResult.Failed)
        assertTrue(file.exists())
        assertEquals(2, launches)
    }
}
