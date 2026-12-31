package com.droidisland.app.updates

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection

data class AppReleaseInfo(
    val tagName: String,
    val version: String,
    val name: String,
    val changelog: String,
    val isBeta: Boolean,
    val downloadUrl: String,
    val apkSize: Long,
    /** `sha256:<hex>` as published by the GitHub releases API, when available. */
    val apkDigest: String? = null,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(
        val release: AppReleaseInfo,
    ) : UpdateCheckResult

    data object UpToDate : UpdateCheckResult

    data class Error(
        val message: String,
    ) : UpdateCheckResult
}

object UpdateManager {
    private const val GITHUB_OWNER = "RABI46"
    private const val GITHUB_REPO = "droidisland"
    private const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Droidisland) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private const val CACHE_PREFS = "update_check_cache"
    private const val KEY_ETAG = "etag"
    private const val KEY_BODY = "body"
    private const val KEY_CHECKED_AT = "checked_at"
    private const val CACHE_TTL_MS = 24 * 60 * 60 * 1000L

    fun getCurrentVersion(context: Context): String? =
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName?.trim()?.takeIf { it.isNotBlank() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    /**
     * @param force when true, ignores the 24 h cache (manual "check now").
     */
    suspend fun checkGithubUpdates(
        context: Context,
        force: Boolean = false,
    ): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val cache by lazy { context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE) }
            resolveSelfUpdateCheck(
                installed = getCurrentVersion(context),
                cached = { current -> if (force) null else cachedResult(current, cache) },
                api = { current -> fetchFromApi(current, cache) },
                atom = { current -> fetchFromAtom(current) },
            )
        }

    private fun cachedResult(
        installedVersion: String,
        cache: SharedPreferences,
    ): UpdateCheckResult? {
        val body = cache.getString(KEY_BODY, null) ?: return null
        val checkedAt = cache.getLong(KEY_CHECKED_AT, 0L)
        if (System.currentTimeMillis() - checkedAt > CACHE_TTL_MS) return null
        return try {
            parseReleases(installedVersion, JSONArray(body))
        } catch (_: org.json.JSONException) {
            // A malformed cached body is not a successful check; fetch fresh metadata.
            null
        }
    }

    private fun fetchFromApi(
        installedVersion: String,
        cache: SharedPreferences,
    ): UpdateCheckResult =
        withGithubReleaseConnection(
            url = githubReleaseApiUrl(GITHUB_OWNER, GITHUB_REPO),
            timeoutMs = 8000,
            userAgent = DEFAULT_USER_AGENT,
            accept = "application/vnd.github.v3+json",
            etag = cache.getString(KEY_ETAG, null),
        ) { connection ->
            val responseCode = connection.responseCode
            val responseText =
                when {
                    responseCode == HttpURLConnection.HTTP_NOT_MODIFIED -> {
                        cache.getString(KEY_BODY, null)
                            ?: return@withGithubReleaseConnection UpdateCheckResult.Error("HTTP Error: $responseCode")
                    }

                    responseCode in 200..299 -> {
                        connection.inputStream.bufferedReader().use { it.readText() }.also { text ->
                            cache
                                .edit()
                                .putString(KEY_BODY, text)
                                .putString(KEY_ETAG, connection.getHeaderField("ETag"))
                                .putLong(KEY_CHECKED_AT, System.currentTimeMillis())
                                .apply()
                        }
                    }

                    else -> return@withGithubReleaseConnection UpdateCheckResult.Error("HTTP Error: $responseCode")
                }

            cache.edit().putLong(KEY_CHECKED_AT, System.currentTimeMillis()).apply()
            parseReleases(installedVersion, JSONArray(responseText))
        }

    private fun parseReleases(
        installedVersion: String,
        releasesArray: JSONArray,
    ): UpdateCheckResult {
        // Self update deliberately uses the first release and first APK, even when tracked-app policy differs.
        val metadata = parseGithubReleases(releasesArray).firstOrNull() ?: return UpdateCheckResult.UpToDate
        val asset = metadata.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
        val releaseName = metadata.name ?: metadata.tag
        val release =
            AppReleaseInfo(
                tagName = metadata.tag,
                version = releaseVersion(metadata.tag).trim(),
                name = releaseName,
                changelog = metadata.body ?: "No changelog provided.",
                isBeta = metadata.prerelease || metadata.tag.contains("beta", ignoreCase = true) || releaseName.contains("beta", ignoreCase = true),
                downloadUrl = asset?.downloadUrl ?: selfReleaseAssetUrl(metadata.tag),
                apkSize = asset?.sizeBytes ?: 0L,
                apkDigest = asset?.declaredDigest,
            )
        return compareSelfRelease(installedVersion, release)
    }

    private fun fetchFromAtom(installedVersion: String): UpdateCheckResult =
        withGithubReleaseConnection(
            url = githubReleaseAtomUrl(GITHUB_OWNER, GITHUB_REPO),
            timeoutMs = 8000,
            userAgent = DEFAULT_USER_AGENT,
            accept = "application/atom+xml, text/xml, */*",
        ) { connection ->
            if (connection.responseCode !in 200..299) {
                return@withGithubReleaseConnection UpdateCheckResult.Error("HTTP Error: ${connection.responseCode}")
            }
            val xml = connection.inputStream.bufferedReader().use { it.readText() }
            val release = parseGithubAtomEntries(xml)
                .mapNotNull { entry ->
                    val tag = entry.links.firstNotNullOfOrNull { link ->
                        link.substringAfter("releases/tag/", "").trim().takeIf { it.isNotBlank() }
                    } ?: return@mapNotNull null
                    val title = entry.title.ifBlank { tag }
                    AppReleaseInfo(
                        tagName = tag,
                        version = releaseVersion(tag).trim(),
                        name = title,
                        changelog = multilineReleaseNotes(entry.content).ifBlank { "No changelog provided." },
                        isBeta = tag.contains("beta", ignoreCase = true) || title.contains("beta", ignoreCase = true),
                        downloadUrl = selfReleaseAssetUrl(tag),
                        apkSize = 0L,
                    )
                }.firstOrNull() ?: return@withGithubReleaseConnection UpdateCheckResult.UpToDate
            compareSelfRelease(installedVersion, release)
        }

    private fun selfReleaseAssetUrl(tag: String): String =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/download/$tag/Droidisland.apk"


    fun isNewerVersion(
        newVer: String,
        currentVer: String,
    ): Boolean = isNewerReleaseVersion(newVer, currentVer)

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (Float) -> Unit,
    ): ApkDownloadResult {
        // Keep ownership local to this invocation, including cancellation at the IO handoff.
        var output: File? = null
        return try {
            withContext(Dispatchers.IO) {
                verifiedApkDownload(
                    createOutput = {
                        require(TrustedApkDownload.isReleaseUrl(release.downloadUrl, "RABI46", "droidisland")) {
                            "Untrusted DroidIsland release URL"
                        }
                        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
                        File.createTempFile("Droidisland-", ".apk", directory).also { output = it }
                    },
                    transfer = { file ->
                        TrustedApkDownload.download(release.downloadUrl, file, release.apkSize) {
                            coroutineContext.ensureActive()
                            onProgress(it)
                        }
                        coroutineContext.ensureActive()
                    },
                    verify = { file ->
                        UpdateVerifier.verify(context, file, release.apkDigest).also { coroutineContext.ensureActive() }
                    },
                )
            }
        } catch (cancelled: CancellationException) {
            // withContext may reject a completed result if the caller cancelled during dispatch.
            output?.delete()
            throw cancelled
        }
    }

    fun cancelPendingSelfUpdate() = pendingInstallerOwnership.cancelSelf()

    internal fun beginSelfInstall(release: AppReleaseInfo): InstallerRequest =
        pendingInstallerOwnership.begin(InstallerOwner.Self(release))

    internal fun installApk(
        context: Context,
        apkFile: File,
        release: AppReleaseInfo,
        request: InstallerRequest,
    ): InstallRequestResult {
        val app = context.applicationContext
        return pendingInstallerOwnership.submit(
            request = request,
            file = apkFile,
            allowed = { request.owner == InstallerOwner.Self(release) },
            verify = { UpdateVerifier.verify(app, apkFile, release.apkDigest) },
            launch = { requestInstallerForVerifiedApk(app, apkFile) },
        )
    }

}
