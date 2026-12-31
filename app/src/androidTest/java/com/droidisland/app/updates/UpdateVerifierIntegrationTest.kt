package com.droidisland.app.updates

import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * Local fixture verification, never an update operation. The only genuine archives inspected are
 * the Android test runner's own TEST target and instrumentation APKs supplied by the test harness.
 */
@RunWith(AndroidJUnit4::class)
class UpdateVerifierIntegrationTest {
    @get:Rule val folder = TemporaryFolder()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val target = instrumentation.targetContext
    private val expected = "example.fixture"
    private val signer = byteArrayOf(1, 2, 3, 4)
    private val otherSigner = byteArrayOf(5, 6, 7, 8)

    @Suppress("DEPRECATION")
    private fun metadata(
        packageName: String = expected,
        version: Long = 2L,
        signatures: List<ByteArray> = listOf(signer),
    ): PackageInfo = PackageInfo().apply {
        this.packageName = packageName
        setLongVersionCode(version)
        // Android's PackageInfo/Signature objects are real; these bytes are synthetic fixture identities.
        this.signatures = signatures.map { Signature(it) }.toTypedArray()
    }

    private fun assertRejected(result: ApkCheck, reasonFragment: String) {
        assertTrue("Expected rejection, got $result", result is ApkCheck.Invalid)
        assertTrue(
            "Expected '$reasonFragment' in rejection, got $result",
            (result as ApkCheck.Invalid).reason.contains(reasonFragment, ignoreCase = true),
        )
    }

    @Test
    fun productionPackageManagerAdapterRejectsSameVersionAndForeignTestArchive() {
        val targetArchive = File(target.applicationInfo.sourceDir)
        val testArchive = File(instrumentation.context.applicationInfo.sourceDir)
        assertTrue(targetArchive.isFile)
        assertTrue(testArchive.isFile)
        assertNotEquals(target.packageName, instrumentation.context.packageName)

        // No package is installed or changed by this test: inspect only the runner's existing fixtures.
        assertRejected(
            UpdateVerifier.verify(target, targetArchive, UpdateVerifier.sha256(targetArchive)),
            "not newer",
        )
        assertRejected(
            UpdateVerifier.verify(target, testArchive, UpdateVerifier.sha256(testArchive)),
            "not ${target.packageName}",
        )
    }

    @Test
    fun verifierRequiresMatchingPackageStrictlyNewerVersionAndNonemptyEqualSigners() {
        val file = folder.newFile("archive.fixture").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val digest = UpdateVerifier.sha256(file)
        val installed = metadata(version = 1L)

        fun verify(archive: PackageInfo?, installedInfo: PackageInfo? = installed) =
            UpdateVerifier.verifyWithPackageMetadata(file, digest, expected, { installedInfo }, { archive })

        assertEquals(ApkCheck.Valid, verify(metadata()))
        assertRejected(verify(null), "not a valid APK")
        assertRejected(verify(metadata(), installedInfo = null), "installed package")
        assertRejected(verify(metadata(packageName = "example.other")), "belongs to")
        assertRejected(verify(metadata(version = 1L)), "not newer")
        assertRejected(verify(metadata(version = 0L)), "not newer")
        assertRejected(verify(metadata(signatures = emptyList())), "missing signing certificate")
        assertRejected(verify(metadata(signatures = listOf(otherSigner))), "different certificate")
        assertRejected(verify(metadata(signatures = listOf(signer, otherSigner))), "different certificate")
        assertRejected(verify(metadata(), installedInfo = metadata(version = 1L, signatures = emptyList())), "missing signing certificate")
    }

    @Test
    fun digestAndFileFailuresStopBeforeAnyPackageInspection() {
        val file = folder.newFile("payload.fixture").apply { writeBytes(byteArrayOf(10, 20, 30)) }
        val digest = UpdateVerifier.sha256(file)
        file.writeBytes(byteArrayOf(30, 20, 10)) // same length, changed bytes
        fun verify(expectedDigest: String?) = UpdateVerifier.verifyWithPackageMetadata(
            apkFile = file,
            declaredDigest = expectedDigest,
            expectedPackage = expected,
            readInstalled = { fail("Unexpected installed-package inspection"); null },
            readArchive = { fail("Unexpected archive inspection"); null },
        )
        assertRejected(verify(digest), "checksum does not match")
        assertRejected(verify("sha256:invalid"), "invalid published APK checksum")
        file.writeBytes(byteArrayOf())
        assertRejected(verify(null), "empty")
    }

    @Test
    fun actualHandoffAdapterBuildsOnlyTheAllowedIntentWithoutLaunchingAnything() {
        // No file creation needed: FileProvider resolves a scoped path to its content URI.
        val fixture = File(target.cacheDir, "updates/instrumentation-handoff-fixture.apk")
        val launched = mutableListOf<Intent>()
        val recordingContext = object : ContextWrapper(target) {
            override fun startActivity(intent: Intent) {
                launched += Intent(intent)
            }
        }
        val canInstall = target.packageManager.canRequestPackageInstalls()
        val outcome = requestInstallerForVerifiedApk(recordingContext, fixture)
        val intent = launched.single()
        if (canInstall) {
            assertEquals(InstallRequestResult.InstallerLaunched, outcome)
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals("application/vnd.android.package-archive", intent.type)
            assertEquals("content", intent.data?.scheme)
            assertEquals("${target.packageName}.fileprovider", intent.data?.authority)
            assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        } else {
            assertEquals(InstallRequestResult.PermissionRequired, outcome)
            assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.action)
            assertEquals("package:${target.packageName}", intent.data.toString())
        }
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }
}
