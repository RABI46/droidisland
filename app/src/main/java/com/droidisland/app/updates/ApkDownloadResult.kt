package com.droidisland.app.updates

import java.io.File
import java.util.concurrent.CancellationException

/** Verification of a cached download is not an installer handoff or a completed installation. */
sealed interface ApkDownloadResult {
    data class Verified(val file: File) : ApkDownloadResult
    data class Failed(val reason: String?) : ApkDownloadResult
}

/** One operation owns its own file and result. Cancellation propagates; rejected output is discarded. */
internal fun verifiedApkDownload(
    createOutput: () -> File,
    transfer: (File) -> Unit,
    verify: (File) -> ApkCheck,
): ApkDownloadResult {
    var output: File? = null
    var keep = false
    return try {
        val file = createOutput().also { output = it }
        transfer(file)
        when (val check = verify(file)) {
            ApkCheck.Valid -> ApkDownloadResult.Verified(file).also { keep = true }
            is ApkCheck.Invalid -> ApkDownloadResult.Failed(check.reason)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        ApkDownloadResult.Failed(failure.message)
    } finally {
        if (!keep) output?.delete()
    }
}
