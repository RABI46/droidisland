package com.droidisland.app.updates

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

class InstallRequestResultTest {
    @Test
    fun permissionSettingsIsNotInstallerHandoff() {
        var settings = 0
        var installer = 0
        val outcome =
            requestInstallerHandoff(
                canInstall = { false },
                openPermissionSettings = { settings++ },
                openInstaller = { installer++ },
            )
        assertEquals(InstallRequestResult.PermissionRequired, outcome)
        assertEquals(1, settings)
        assertEquals(0, installer)
    }

    @Test
    fun grantedPermissionLaunchesInstallerWithoutClaimingInstallation() {
        var settings = 0
        var installer = 0
        val outcome =
            requestInstallerHandoff(
                canInstall = { true },
                openPermissionSettings = { settings++ },
                openInstaller = { installer++ },
            )
        assertEquals(InstallRequestResult.InstallerLaunched, outcome)
        assertEquals(0, settings)
        assertEquals(1, installer)
    }

    @Test
    fun aRejectedHandoffIsExplicitFailure() {
        for (canInstall in listOf(false, true)) {
            val outcome =
                requestInstallerHandoff(
                    canInstall = { canInstall },
                    openPermissionSettings = { throw SecurityException("settings denied") },
                    openInstaller = { throw IllegalStateException("installer missing") },
                )
            assertEquals(
                InstallRequestResult.Failed(if (canInstall) "installer missing" else "settings denied"),
                outcome,
            )
        }
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsNotConvertedToFailure() {
        requestInstallerHandoff(
            canInstall = { true },
            openPermissionSettings = { error("unexpected") },
            openInstaller = { throw CancellationException() },
        )
    }
}
