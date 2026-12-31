package com.droidisland.app.updates

private val nonPackageMatchCharacters = Regex("[^a-z0-9]")

private fun normalizePackageMatch(value: String): String =
    value.lowercase().replace(nonPackageMatchCharacters, "")

/** Rank only package names and labels. Equal scores keep the first candidate; scores below 65 are rejected. */
internal fun rankCandidatePackages(app: TrackedGithubApp, candidatePackages: Map<String, String>): String? {
    val repoNorm = normalizePackageMatch(app.repo)
    val ownerNorm = normalizePackageMatch(app.owner)
    val displayNorm = normalizePackageMatch(app.displayName)
    val apkStemNorm =
        app.apkFileName
            .substringBeforeLast(".")
            .lowercase()
            .replace(Regex("v?\\d+(\\.\\d+)+.*"), "")
            .replace(Regex("(universal|arm64|v8a|armeabi|v7a|x86|64|release|debug|signed|unsigned|apk)"), "")
            .let(::normalizePackageMatch)

    if (repoNorm.isEmpty() && displayNorm.isEmpty()) return null

    var bestMatchPkg: String? = null
    var bestMatchScore = 0

    for ((pkg, rawLabel) in candidatePackages) {
        val pkgLower = pkg.lowercase()
        val pkgSegments = pkgLower.split(".").map(::normalizePackageMatch)
        val pkgNorm = normalizePackageMatch(pkgLower)
        val labelNorm = normalizePackageMatch(rawLabel)

        var score = 0
        if (labelNorm.isNotEmpty()) {
            if (labelNorm == repoNorm || labelNorm == displayNorm || (apkStemNorm.length >= 3 && labelNorm == apkStemNorm)) {
                score += 100
            } else if (repoNorm.length >= 4 && (labelNorm.contains(repoNorm) || repoNorm.contains(labelNorm)) &&
                labelNorm.length >= 3
            ) {
                score += 65
            }
        }

        if (repoNorm.length >= 3) {
            if (repoNorm in pkgSegments) {
                score += 90
            } else if (pkgLower.endsWith(".$repoNorm") || pkgLower.contains(".$repoNorm.")) {
                score += 85
            } else if (ownerNorm.length >= 3 && pkgNorm.contains(ownerNorm) && pkgNorm.contains(repoNorm)) {
                score += 80
            } else if (repoNorm.length >= 5 && pkgNorm.endsWith(repoNorm)) {
                score += 70
            }
        }

        if (apkStemNorm.length >= 4 && apkStemNorm in pkgSegments) {
            score += 75
        }

        if (score > bestMatchScore && score >= 65) {
            bestMatchScore = score
            bestMatchPkg = pkg
        }
    }

    return bestMatchPkg
}
