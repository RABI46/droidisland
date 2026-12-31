package com.droidisland.app.updates

import java.io.File
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal object TrustedApkDownload {
    private const val MAX_BYTES = 192L * 1024 * 1024
    private const val MAX_REDIRECTS = 6
    private val redirectCodes = setOf(301, 302, 303, 307, 308)
    private val downloadHosts =
        setOf(
            "github.com",
            "release-assets.githubusercontent.com",
            "objects.githubusercontent.com",
            "github-releases.githubusercontent.com",
        )

    fun isReleaseUrl(
        value: String,
        owner: String,
        repo: String,
    ): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return isTrusted(uri) && uri.host.equals("github.com", ignoreCase = true) &&
            uri.path.startsWith("/$owner/$repo/releases/download/", ignoreCase = true) &&
            uri.path.endsWith(".apk", ignoreCase = true)
    }

    fun isTrusted(uri: URI): Boolean =
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host?.lowercase() in downloadHosts &&
            uri.userInfo == null && (uri.port == -1 || uri.port == 443) && uri.fragment == null

    /** Writes only into the caller-selected private cache file. Closes every response. */
    fun download(
        initial: String,
        output: File,
        advertisedSize: Long,
        onProgress: (Float) -> Unit,
    ) {
        require(advertisedSize in 0..MAX_BYTES) { "APK exceeds download limit" }
        var url = URL(initial)
        repeat(MAX_REDIRECTS + 1) {
            require(isTrusted(url.toURI())) { "Untrusted APK download host" }
            val connection =
                (url.openConnection() as HttpsURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("User-Agent", "Droidisland")
                    connectTimeout = 15_000
                    readTimeout = 30_000
                }
            try {
                val status = connection.responseCode
                if (status in redirectCodes) {
                    val location = checkNotNull(connection.getHeaderField("Location")) { "Missing redirect" }
                    url = URL(url, location)
                } else {
                    check(status == 200) { "APK download was not accepted" }
                    val declared = connection.contentLengthLong
                    require(declared <= MAX_BYTES) { "APK exceeds download limit" }
                    if (declared > 0 && advertisedSize > 0) require(declared == advertisedSize) { "APK size mismatch" }
                    var copied = 0L
                    connection.inputStream.use { input ->
                        output.outputStream().use { out ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                val size = input.read(buffer)
                                if (size == -1) break
                                copied += size
                                require(copied <= MAX_BYTES) { "APK exceeds download limit" }
                                out.write(buffer, 0, size)
                                val total = if (declared > 0) declared else advertisedSize
                                onProgress(if (total > 0) (copied.toFloat() / total).coerceIn(0f, 1f) else 0f)
                            }
                        }
                    }
                    val expected = if (advertisedSize > 0) advertisedSize else declared
                    require(copied > 0 && (expected <= 0 || copied == expected)) { "Incomplete APK download" }
                    return
                }
            } finally {
                connection.disconnect()
            }
        }
        error("Too many APK redirects")
    }
}
