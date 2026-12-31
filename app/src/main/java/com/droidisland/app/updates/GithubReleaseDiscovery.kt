package com.droidisland.app.updates

import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

/** Public release metadata only. Selection, download and installation trust remain caller policies. */
internal data class GithubReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val declaredDigest: String?,
)

internal data class GithubRelease(
    val tag: String,
    val name: String?,
    val body: String?,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: Sequence<GithubReleaseAsset>,
)

private fun JSONObject.optionalText(key: String): String? =
    opt(key)?.takeUnless { it === JSONObject.NULL }?.toString()

/** Keep API order and parse lazily so either caller may stop at its chosen release or asset. */
internal fun parseGithubReleases(
    releases: JSONArray,
    requireCompleteAssets: Boolean = false,
): Sequence<GithubRelease> = sequence {
    for (index in 0 until releases.length()) {
        val release = releases.getJSONObject(index)
        val assets = if (requireCompleteAssets) release.getJSONArray("assets") else release.optJSONArray("assets")
        yield(
            GithubRelease(
                tag = release.optString("tag_name", "").trim(),
                name = release.optionalText("name"),
                body = release.optionalText("body"),
                draft = release.optBoolean("draft", false),
                prerelease = release.optBoolean("prerelease", false),
                assets = sequence {
                    if (assets != null) {
                        for (assetIndex in 0 until assets.length()) {
                            val asset = assets.getJSONObject(assetIndex)
                            if (requireCompleteAssets) {
                                val name = asset.get("name") as? String ?: error("Invalid release asset name")
                                require(name.isNotBlank())
                                if (name.endsWith(".apk", ignoreCase = true)) {
                                    val url = asset.get("browser_download_url") as? String ?: error("Invalid APK URL")
                                    require(url.isNotBlank())
                                    val size = asset.get("size")
                                    require(size is Int || size is Long)
                                    require((size as Number).toLong() >= 0L)
                                }
                            }
                            yield(
                                GithubReleaseAsset(
                                    name = asset.optString("name", ""),
                                    downloadUrl = asset.optString("browser_download_url", ""),
                                    sizeBytes = asset.optLong("size", 0L),
                                    declaredDigest = asset.optString("digest", "").takeIf { it.isNotBlank() },
                                ),
                            )
                        }
                    }
                },
            ),
        )
    }
}

/** Tracked apps choose between published APKs by ABI; self-update deliberately keeps its own selection. */
internal fun bestTrackedApk(assets: Sequence<GithubReleaseAsset>, deviceAbis: List<String>): GithubReleaseAsset? {
    var best: GithubReleaseAsset? = null
    var bestScore = -1
    val normalizedAbis = deviceAbis.map { it.lowercase() }
    for (asset in assets) {
        if (!asset.name.endsWith(".apk", ignoreCase = true) || asset.downloadUrl.isBlank()) continue
        val lower = asset.name.lowercase()
        var score = 10
        if (normalizedAbis.isNotEmpty() && lower.contains(normalizedAbis[0])) {
            score += 50
        } else if (normalizedAbis.any { lower.contains(it) }) {
            score += 30
        } else if (lower.contains("universal") || lower.contains("all") || (!lower.contains("arm") && !lower.contains("x86"))) {
            score += 20
        }
        if (!lower.contains("debug")) score += 5
        if (score > bestScore) {
            bestScore = score
            best = asset
        }
    }
    return best
}

internal data class GithubAtomEntry(
    val title: String,
    val links: List<String>,
    val content: String,
)

/** GitHub's Atom feed contains HTML escaped as text. Never process DTDs or resolve entities externally. */
internal fun parseGithubAtomEntries(xml: String): Sequence<GithubAtomEntry> = sequence {
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
    parser.setInput(StringReader(xml))
    var inEntry = false
    var currentTag = ""
    var entryTitle = ""
    var entryContent = ""
    val links = mutableListOf<String>()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
            XmlPullParser.START_TAG -> {
                currentTag = parser.name.orEmpty()
                if (currentTag == "entry") {
                    inEntry = true
                    entryTitle = ""
                    entryContent = ""
                    links.clear()
                } else if (inEntry && currentTag == "link") {
                    parser.getAttributeValue(null, "href")?.takeIf { it.isNotBlank() }?.let(links::add)
                }
            }

            XmlPullParser.TEXT -> if (inEntry) {
                when (currentTag) {
                    "title" -> entryTitle += parser.text
                    "content" -> entryContent += parser.text
                }
            }

            XmlPullParser.END_TAG -> {
                if (parser.name == "entry" && inEntry) {
                    yield(GithubAtomEntry(entryTitle.trim(), links.toList(), entryContent))
                    inEntry = false
                }
                currentTag = ""
            }
        }
        event = parser.next()
    }
}

internal fun multilineReleaseNotes(html: String): String =
    html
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

internal fun singleLineReleaseNotes(html: String): String =
    html
        .replace(Regex("<[^>]*>"), " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace(Regex("\\s+"), " ")
        .trim()

internal fun releaseVersion(tag: String): String = tag.removePrefix("v").removePrefix("V")

internal fun githubReleaseApiUrl(owner: String, repo: String, perPage: Int? = null): String =
    "https://api.github.com/repos/$owner/$repo/releases" + (perPage?.let { "?per_page=$it" } ?: "")

internal fun githubReleaseAtomUrl(owner: String, repo: String): String =
    "https://github.com/$owner/$repo/releases.atom"

/** Common discovery transport; caller retains its HTTP/cache/fallback policy. */
internal inline fun <T> withGithubReleaseConnection(
    url: String,
    timeoutMs: Int,
    userAgent: String,
    accept: String? = null,
    etag: String? = null,
    read: (HttpURLConnection) -> T,
): T {
    val connection = URL(url).openConnection() as HttpURLConnection
    return try {
        connection.requestMethod = "GET"
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        connection.setRequestProperty("User-Agent", userAgent)
        if (accept != null) connection.setRequestProperty("Accept", accept)
        if (!etag.isNullOrBlank()) connection.setRequestProperty("If-None-Match", etag)
        read(connection)
    } finally {
        connection.disconnect()
    }
}

internal fun isNewerReleaseVersion(
    newVer: String,
    currentVer: String,
): Boolean {
    val newClean = releaseVersion(newVer.trim())
    val curClean = releaseVersion(currentVer.trim())

    if (newClean.equals(curClean, ignoreCase = true)) return false

    val newBase =
        newClean
            .substringBefore("-")
            .substringBefore("_")
            .substringBefore(" ")
            .trim()
    val curBase =
        curClean
            .substringBefore("-")
            .substringBefore("_")
            .substringBefore(" ")
            .trim()

    val newParts = newBase.split(".").mapNotNull { it.toIntOrNull() }
    val curParts = curBase.split(".").mapNotNull { it.toIntOrNull() }

    val maxLen = maxOf(newParts.size, curParts.size)
    for (i in 0 until maxLen) {
        val n = newParts.getOrElse(i) { 0 }
        val c = curParts.getOrElse(i) { 0 }
        if (n > c) return true
        if (n < c) return false
    }

    val newHasPre = newClean.contains("-") || newClean.contains("beta", ignoreCase = true) || newClean.contains("rc", ignoreCase = true)
    val curHasPre = curClean.contains("-") || curClean.contains("beta", ignoreCase = true) || curClean.contains("rc", ignoreCase = true)

    if (!curHasPre && newHasPre) return false
    if (curHasPre && !newHasPre) return true

    if (curHasPre && newHasPre) {
        val newPreNum =
            Regex("""\d+""").findAll(newClean.substringAfter("-", "")).mapNotNull { it.value.toIntOrNull() }.lastOrNull() ?: 0
        val curPreNum =
            Regex("""\d+""").findAll(curClean.substringAfter("-", "")).mapNotNull { it.value.toIntOrNull() }.lastOrNull() ?: 0
        return newPreNum > curPreNum
    }

    return false
}
