package com.droidisland.app.updates

import java.io.File
import java.util.concurrent.CancellationException

internal sealed interface InstallerOwner {
    data class Self(val release: AppReleaseInfo) : InstallerOwner
    data class Tracked(val appId: String) : InstallerOwner
}

/** Identity, not a release ID, distinguishes a newer user request from an older download. */
internal class InstallerRequest internal constructor(val owner: InstallerOwner) {
    internal var handedOffFile: File? = null
}

internal data class ResumedInstaller(val owner: InstallerOwner, val outcome: InstallRequestResult)

/**
 * The most recent explicit install request is the only one eligible to launch or resume.
 * Only an accepted Settings handoff retains a pending file; all attempts revalidate it.
 * A file accepted by the installer is no longer owned by this coordinator.
 */
internal class PendingInstallerOwnership(
    private val discard: (File) -> Unit = { it.delete() },
) {
    private data class Pending(
        val request: InstallerRequest,
        val file: File,
        val allowed: () -> Boolean,
        val verify: () -> ApkCheck,
        val launch: () -> InstallRequestResult,
    )

    private var active: InstallerRequest? = null
    private var pending: Pending? = null

    @Synchronized
    fun begin(owner: InstallerOwner): InstallerRequest {
        clearActive()
        return InstallerRequest(owner).also { active = it }
    }

    @Synchronized
    fun cancel(request: InstallerRequest) {
        if (active === request) clearActive()
    }

    @Synchronized
    fun cancelSelf() {
        if (active?.owner is InstallerOwner.Self) clearActive()
    }

    @Synchronized
    fun cancelTracked(appId: String) {
        if ((active?.owner as? InstallerOwner.Tracked)?.appId == appId) clearActive()
    }

    @Synchronized
    fun submit(
        request: InstallerRequest,
        file: File,
        allowed: () -> Boolean,
        verify: () -> ApkCheck,
        launch: () -> InstallRequestResult,
    ): InstallRequestResult {
        if (active !== request || pending != null) {
            // A stale download owns only its own output, never the active pending file.
            if (pending?.file != file && request.handedOffFile != file) discardQuietly(file)
            return InstallRequestResult.Failed("Update request was superseded")
        }
        return dispatch(Pending(request, file, allowed, verify, launch))
    }

    @Synchronized
    fun resume(canInstall: () -> Boolean): ResumedInstaller? {
        val candidate = pending ?: return null
        if (!candidate.file.isFile || !allowed(candidate)) {
            clearActive()
            return ResumedInstaller(candidate.request.owner, InstallRequestResult.Failed("Update request is no longer available"))
        }
        val permitted = try {
            canInstall()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (!permitted) return null
        pending = null
        return ResumedInstaller(candidate.request.owner, dispatch(candidate))
    }

    private fun allowed(candidate: Pending): Boolean = try {
        candidate.allowed()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    private fun dispatch(candidate: Pending): InstallRequestResult {
        val outcome = try {
            if (!allowed(candidate)) {
                InstallRequestResult.Failed("Update request is no longer available")
            } else {
                when (val verified = candidate.verify()) {
                    is ApkCheck.Invalid -> InstallRequestResult.Failed(verified.reason)
                    ApkCheck.Valid -> if (allowed(candidate)) candidate.launch() else {
                        InstallRequestResult.Failed("Update request is no longer available")
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            discardQuietly(candidate.file)
            clearActive()
            throw cancelled
        } catch (failure: Exception) {
            InstallRequestResult.Failed(failure.message)
        }
        if (outcome == InstallRequestResult.PermissionRequired) {
            pending = candidate
        } else {
            if (outcome is InstallRequestResult.Failed) {
                discardQuietly(candidate.file)
            } else {
                candidate.request.handedOffFile = candidate.file
            }
            active = null
            pending = null
        }
        return outcome
    }

    private fun discardQuietly(file: File) {
        runCatching { discard(file) }
    }

    private fun clearActive() {
        pending?.let { discardQuietly(it.file) }
        pending = null
        active = null
    }
}

internal val pendingInstallerOwnership = PendingInstallerOwnership()
