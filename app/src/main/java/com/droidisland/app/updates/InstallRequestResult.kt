package com.droidisland.app.updates

import java.util.concurrent.CancellationException

/** An installer handoff is never proof of installation. */
sealed interface InstallRequestResult {
    data object InstallerLaunched : InstallRequestResult

    data object PermissionRequired : InstallRequestResult

    data class Failed(
        val message: String?,
    ) : InstallRequestResult
}

/** Distinguish an accepted Settings/installer launch from an exception at either handoff. */
internal fun requestInstallerHandoff(
    canInstall: () -> Boolean,
    openPermissionSettings: () -> Unit,
    openInstaller: () -> Unit,
): InstallRequestResult =
    try {
        if (canInstall()) {
            openInstaller()
            InstallRequestResult.InstallerLaunched
        } else {
            openPermissionSettings()
            InstallRequestResult.PermissionRequired
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        InstallRequestResult.Failed(failure.message)
    }
