package com.droidisland.app.updates

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CancellationException

class ApkDownloadResultTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun verifiedOutputIsRetainedForExplicitInstallerHandoff() {
        val file = folder.newFile()
        val result = verifiedApkDownload({ file }, { it.writeText("fixture") }, { ApkCheck.Valid })
        assertEquals(ApkDownloadResult.Verified(file), result)
        assertTrue(file.exists())
    }

    @Test
    fun verificationFailureIsPerOperationAndDeletesOutput() {
        val first = folder.newFile()
        val second = folder.newFile()
        val result1 = verifiedApkDownload({ first }, {}, { ApkCheck.Invalid("digest mismatch") })
        val result2 = verifiedApkDownload({ second }, {}, { ApkCheck.Invalid("signature mismatch") })
        assertEquals(ApkDownloadResult.Failed("digest mismatch"), result1)
        assertEquals(ApkDownloadResult.Failed("signature mismatch"), result2)
        assertFalse(first.exists())
        assertFalse(second.exists())
    }

    @Test
    fun transferFailureDeletesPartialFileAndNeverVerifies() {
        val file = folder.newFile()
        val result = verifiedApkDownload(
            { file },
            { it.writeText("partial"); error("transfer failed") },
            { fail("Rejected transfer must not verify"); ApkCheck.Valid },
        )
        assertEquals(ApkDownloadResult.Failed("transfer failed"), result)
        assertFalse(file.exists())
    }

    @Test
    fun cancellationIsNotAFailureAndDeletesPartialFile() {
        val file = folder.newFile()
        assertThrows(CancellationException::class.java) {
            verifiedApkDownload({ file }, { throw CancellationException() }, { ApkCheck.Valid })
        }
        assertFalse(file.exists())
    }
}
