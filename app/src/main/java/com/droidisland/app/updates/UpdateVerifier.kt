package com.droidisland.app.updates

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

/** Result of inspecting a downloaded update APK before handing it to the installer. */
sealed interface ApkCheck {
    data object Valid : ApkCheck

    data class Invalid(
        val reason: String,
    ) : ApkCheck
}

/**
 * Verifies that a downloaded APK is safe to install as an update of this app:
 * optional SHA-256 digest match, same package name, strictly newer versionCode,
 * and the same signing certificate as the installed app.
 *
 * The certificate check is what prevents a third party from shipping an APK the
 * system would accept as a legitimate Droidisland upgrade.
 */
object UpdateVerifier {
    private const val DIGEST_LENGTH = 64

    /**
     * GitHub publishes asset digests as `sha256:<hex>`. Returns null for absent or
     * malformed/unsupported declarations. Verification permits an absent declaration
     * but must reject a non-null declaration that cannot be normalized.
     */
    fun normalizeDigest(declared: String?): String? {
        // Lowercase first: GitHub may emit "SHA256:" and the prefix must still be stripped.
        val value =
            declared
                ?.trim()
                ?.lowercase()
                ?.removePrefix("sha256:")
                ?.trim() ?: return null
        if (value.length != DIGEST_LENGTH) return null
        if (value.any { it !in '0'..'9' && it !in 'a'..'f' }) return null
        return value
    }

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun verify(
        context: Context,
        apkFile: File,
        declaredDigest: String?,
        expectedPackage: String = context.packageName,
    ): ApkCheck =
        verifyWithPackageMetadata(
            apkFile = apkFile,
            declaredDigest = declaredDigest,
            expectedPackage = expectedPackage,
            readInstalled = { installedPackage(context, expectedPackage) },
            readArchive = { archivePackage(context, apkFile) },
        )

    /** Isolates platform package inspection from the shared validation sequence. */
    internal fun verifyWithPackageMetadata(
        apkFile: File,
        declaredDigest: String?,
        expectedPackage: String,
        readInstalled: () -> PackageInfo?,
        readArchive: () -> PackageInfo?,
    ): ApkCheck {
        if (!apkFile.isFile || apkFile.length() == 0L) {
            return ApkCheck.Invalid("Downloaded file is empty")
        }

        val expectedDigest = normalizeDigest(declaredDigest)
        if (declaredDigest != null && expectedDigest == null) {
            return ApkCheck.Invalid("Invalid published APK checksum")
        }
        if (expectedDigest != null && sha256(apkFile) != expectedDigest) {
            return ApkCheck.Invalid("Checksum does not match the published digest")
        }

        val installed =
            readInstalled()
                ?: return ApkCheck.Invalid("Cannot read the installed package")
        val archive =
            readArchive()
                ?: return ApkCheck.Invalid("Downloaded file is not a valid APK")

        if (archive.packageName != expectedPackage) {
            return ApkCheck.Invalid("APK belongs to ${archive.packageName}, not $expectedPackage")
        }

        if (archive.longVersionCode <= installed.longVersionCode) {
            return ApkCheck.Invalid("APK version code ${archive.longVersionCode} is not newer than ${installed.longVersionCode}")
        }

        val installedCerts = certificates(installed)
        val archiveCerts = certificates(archive)
        if (installedCerts.isEmpty() || archiveCerts.isEmpty()) {
            return ApkCheck.Invalid("Missing signing certificate")
        }
        if (installedCerts != archiveCerts) {
            return ApkCheck.Invalid("APK is signed with a different certificate")
        }

        return ApkCheck.Valid
    }

    private fun installedPackage(
        context: Context,
        packageName: String,
    ): PackageInfo? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            }
        }.getOrNull()

    private fun archivePackage(
        context: Context,
        file: File,
    ): PackageInfo? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.GET_SIGNING_CERTIFICATES,
                )
            }
        }.getOrNull()

    private fun certificates(info: PackageInfo): Set<String> {
        val signatures =
            runCatching {
                info.signingInfo?.apkContentsSigners
            }.getOrNull() ?: run {
                @Suppress("DEPRECATION")
                info.signatures
            }

        return signatures
            ?.mapNotNull { signature -> runCatching { sha256(signature.toByteArray()) }.getOrNull() }
            ?.toSet()
            .orEmpty()
    }
}
