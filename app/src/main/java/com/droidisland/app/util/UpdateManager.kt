package com.droidisland.app.util

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
    val tagName: String,
    val version: String,
    val name: String,
    val changelog: String,
    val isBeta: Boolean,
    val downloadUrl: String,
    val apkSize: Long,
    /** `sha256:<hex>` as published by the GitHub releases API, when available. */
    val apkDigest: String? = null
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object UpdateManager {

    private const val GITHUB_RELEASES_API = "https://api.github.com/repos/RABI46/droidisland/releases"
    private const val GITHUB_RELEASES_ATOM = "https://github.com/RABI46/droidisland/releases.atom"
    private const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Droidisland) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private const val CACHE_PREFS = "update_check_cache"
    private const val KEY_ETAG = "etag"
    private const val KEY_BODY = "body"
    private const val KEY_CHECKED_AT = "checked_at"
    private const val CACHE_TTL_MS = 24 * 60 * 60 * 1000L

    /** Last human-readable reason an update APK was rejected, for the UI. */
    @Volatile
    var lastDownloadError: String? = null
        private set

    fun getCurrentVersion(context: Context): String {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "0.0"
        } catch (_: Exception) {
            "0.0"
        }
    }

    /**
     * @param force when true, ignores the 24 h cache (manual "check now").
     */
    suspend fun checkGithubUpdates(context: Context, force: Boolean = false): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val cache = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)

            if (!force) {
                cachedResult(context, cache)?.let { return@withContext it }
            }

            val apiResult = runCatching { fetchFromApi(context, cache) }.getOrNull()
            if (apiResult != null && apiResult !is UpdateCheckResult.Error) {
                return@withContext apiResult
            }

            // If the API returned 403 (unauthenticated rate limit), non-200, or failed,
            // fall back to the public Atom feed (no rate limits, no asset digests).
            val atomResult = runCatching { fetchFromAtom(context) }.getOrNull()
            if (atomResult != null) {
                return@withContext atomResult
            }

            apiResult ?: UpdateCheckResult.Error("Unable to reach GitHub. Please check connection.")
        }

    private fun cachedResult(context: Context, cache: SharedPreferences): UpdateCheckResult? {
        val body = cache.getString(KEY_BODY, null) ?: return null
        val checkedAt = cache.getLong(KEY_CHECKED_AT, 0L)
        if (System.currentTimeMillis() - checkedAt > CACHE_TTL_MS) return null
        return runCatching { parseReleases(context, JSONArray(body)) }.getOrNull()
    }

    private fun fetchFromApi(context: Context, cache: SharedPreferences): UpdateCheckResult {
        val url = URL(GITHUB_RELEASES_API)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github.v3+json")
            setRequestProperty("User-Agent", DEFAULT_USER_AGENT)
            connectTimeout = 8000
            readTimeout = 8000
        }

        val cachedEtag = cache.getString(KEY_ETAG, null)
        if (!cachedEtag.isNullOrBlank()) {
            connection.setRequestProperty("If-None-Match", cachedEtag)
        }

        val responseCode = connection.responseCode
        val responseText = when {
            responseCode == HttpURLConnection.HTTP_NOT_MODIFIED -> {
                cache.getString(KEY_BODY, null)
                    ?: return UpdateCheckResult.Error("HTTP Error: $responseCode")
            }
            responseCode in 200..299 -> {
                connection.inputStream.bufferedReader().use { it.readText() }.also { text ->
                    cache.edit()
                        .putString(KEY_BODY, text)
                        .putString(KEY_ETAG, connection.getHeaderField("ETag"))
                        .putLong(KEY_CHECKED_AT, System.currentTimeMillis())
                        .apply()
                }
            }
            else -> return UpdateCheckResult.Error("HTTP Error: $responseCode")
        }

        cache.edit().putLong(KEY_CHECKED_AT, System.currentTimeMillis()).apply()

        val releasesArray = JSONArray(responseText)
        if (releasesArray.length() == 0) {
            return UpdateCheckResult.UpToDate
        }
        return parseReleases(context, releasesArray)
    }

    private fun parseReleases(context: Context, releasesArray: JSONArray): UpdateCheckResult {
        var targetRelease: AppReleaseInfo? = null

        for (i in 0 until releasesArray.length()) {
            val relObj = releasesArray.getJSONObject(i)
            val tagName = relObj.optString("tag_name", "").trim()
            val name = relObj.optString("name", tagName)
            val body = relObj.optString("body", "No changelog provided.")
            val prerelease = relObj.optBoolean("prerelease", false)
            val isBeta = prerelease || tagName.contains("beta", ignoreCase = true) || name.contains("beta", ignoreCase = true)

            var apkUrl: String? = null
            var apkSize: Long = 0L
            var apkDigest: String? = null
            val assets = relObj.optJSONArray("assets")
            if (assets != null) {
                for (j in 0 until assets.length()) {
                    val asset = assets.getJSONObject(j)
                    val aName = asset.optString("name", "").lowercase()
                    if (aName.endsWith(".apk")) {
                        apkUrl = asset.optString("browser_download_url")
                        apkSize = asset.optLong("size", 0L)
                        apkDigest = asset.optString("digest", "").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }

            val finalUrl = apkUrl
                ?: "https://github.com/RABI46/droidisland/releases/download/$tagName/Droidisland.apk"

            val cleanVersion = tagName.removePrefix("v").removePrefix("V").trim()
            targetRelease = AppReleaseInfo(
                tagName = tagName,
                version = cleanVersion,
                name = name,
                changelog = body,
                isBeta = isBeta,
                downloadUrl = finalUrl,
                apkSize = apkSize,
                apkDigest = apkDigest
            )
            break
        }

        val release = targetRelease ?: return UpdateCheckResult.UpToDate
        val current = getCurrentVersion(context)
        return if (isNewerVersion(release.version, current)) {
            UpdateCheckResult.UpdateAvailable(release)
        } else {
            UpdateCheckResult.UpToDate
        }
    }

    private fun fetchFromAtom(context: Context): UpdateCheckResult {
        val url = URL(GITHUB_RELEASES_ATOM)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/atom+xml, text/xml, */*")
            setRequestProperty("User-Agent", DEFAULT_USER_AGENT)
            connectTimeout = 8000
            readTimeout = 8000
        }

        if (connection.responseCode !in 200..299) {
            return UpdateCheckResult.Error("HTTP Error: ${connection.responseCode}")
        }

        val atomXml = connection.inputStream.bufferedReader().use { it.readText() }
        val releases = parseAtomFeed(atomXml)
        if (releases.isEmpty()) {
            return UpdateCheckResult.UpToDate
        }

        val latest = releases.first()
        val current = getCurrentVersion(context)
        return if (isNewerVersion(latest.version, current)) {
            UpdateCheckResult.UpdateAvailable(latest)
        } else {
            UpdateCheckResult.UpToDate
        }
    }

    private fun parseAtomFeed(atomXml: String): List<AppReleaseInfo> {
        val releases = mutableListOf<AppReleaseInfo>()
        val entryRegex = Regex("<entry>([\\s\\S]*?)</entry>")
        val tagRegex = Regex("""releases/tag/([^"'\s>]+)""")
        val titleRegex = Regex("""<title>([^<]+)</title>""")
        val contentRegex = Regex("""<content type="html">([\s\S]*?)</content>""")

        for (match in entryRegex.findAll(atomXml)) {
            val entryText = match.groupValues[1]
            val tag = tagRegex.find(entryText)?.groupValues?.get(1)?.trim() ?: continue
            val title = titleRegex.find(entryText)?.groupValues?.get(1)?.trim() ?: tag
            val rawContent = contentRegex.find(entryText)?.groupValues?.get(1) ?: ""

            val changelog = rawContent
                .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<li>", RegexOption.IGNORE_CASE), "• ")
                .replace(Regex("</li>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .trim()

            val isBeta = tag.contains("beta", ignoreCase = true) || title.contains("beta", ignoreCase = true)
            val cleanVersion = tag.removePrefix("v").removePrefix("V").trim()
            val downloadUrl = "https://github.com/RABI46/droidisland/releases/download/$tag/Droidisland.apk"

            releases.add(
                AppReleaseInfo(
                    tagName = tag,
                    version = cleanVersion,
                    name = title,
                    changelog = changelog.ifBlank { "No changelog provided." },
                    isBeta = isBeta,
                    downloadUrl = downloadUrl,
                    apkSize = 0L
                )
            )
        }
        return releases
    }

    fun isNewerVersion(newVer: String, currentVer: String): Boolean =
        UpdateVerifier.isNewerVersion(newVer, currentVer)

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        lastDownloadError = null
        try {
            var targetUrl = release.downloadUrl
            var connection: HttpURLConnection? = null
            var redirectCount = 0

            while (redirectCount < 8) {
                val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", DEFAULT_USER_AGENT)
                    connectTimeout = 15000
                    readTimeout = 30000
                }

                val code = conn.responseCode
                if (code in 301..308) {
                    val location = conn.getHeaderField("Location") ?: break
                    conn.disconnect()
                    targetUrl = location
                    redirectCount++
                } else if (code in 200..299) {
                    connection = conn
                    break
                } else {
                    conn.disconnect()
                    break
                }
            }

            val actualConn = connection ?: return@withContext null
            val totalBytes = actualConn.contentLengthLong.coerceAtLeast(1L)
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outputFile = File(updatesDir, "Droidisland-update.apk")
            if (outputFile.exists()) outputFile.delete()

            actualConn.inputStream.use { input ->
                FileOutputStream(outputFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var totalDownloaded = 0L

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        totalDownloaded += bytesRead
                        onProgress((totalDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f))
                    }
                }
            }

            when (val check = UpdateVerifier.verify(context, outputFile, release.apkDigest)) {
                is ApkCheck.Valid -> outputFile
                is ApkCheck.Invalid -> {
                    lastDownloadError = check.reason
                    outputFile.delete()
                    null
                }
            }
        } catch (e: Exception) {
            lastDownloadError = e.message
            e.printStackTrace()
            null
        }
    }

    @Volatile
    private var pendingSelfUpdateApkFile: File? = null

    fun resumePendingSelfUpdateIfPermitted(context: Context): Boolean {
        val pending = pendingSelfUpdateApkFile ?: return false
        if (!pending.exists()) {
            pendingSelfUpdateApkFile = null
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            return false
        }
        pendingSelfUpdateApkFile = null
        return installApk(context, pending)
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        return try {
            // Re-check the cached file right before installing: the signature, package
            // and versionCode checks are the last line of defence against a tampered file.
            when (val check = UpdateVerifier.verify(context, apkFile, null)) {
                is ApkCheck.Invalid -> {
                    lastDownloadError = check.reason
                    apkFile.delete()
                    return false
                }
                is ApkCheck.Valid -> Unit
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    pendingSelfUpdateApkFile = apkFile
                    val manageIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(manageIntent)
                    return false
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        } catch (e: Exception) {
            lastDownloadError = e.message
            e.printStackTrace()
            false
        }
    }
}
