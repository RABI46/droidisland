package com.droidisland.app.updates

sealed interface PackageSyncResult {
    /** Counts only committed changes; removed or concurrently edited rows are skipped. */
    data class Completed(val updated: Int, val skipped: Int) : PackageSyncResult
    data object StorageUnavailable : PackageSyncResult
    data object SaveFailed : PackageSyncResult
    data object ObservationFailed : PackageSyncResult
}

internal data class PackageSyncObservation(
    val snapshot: TrackedGithubApp,
    val packageName: String?,
    val label: String?,
    val installedVersion: String?,
)

internal data class PackageSyncPlan(
    val apps: List<TrackedGithubApp>,
    val updatedCount: Int,
    val skippedCount: Int,
    val observedVersions: List<Pair<TrackedGithubApp, String>>,
)

/** Release refresh and package sync both validate the inputs used for package detection. */
internal fun samePackageDetectionInputs(
    snapshot: TrackedGithubApp,
    current: TrackedGithubApp,
): Boolean =
    snapshot.id == current.id &&
        snapshot.owner == current.owner &&
        snapshot.repo == current.repo &&
        snapshot.displayName == current.displayName &&
        snapshot.detectedPackageName == current.detectedPackageName &&
        snapshot.packageLinkedExplicitly == current.packageLinkedExplicitly &&
        snapshot.apkFileName == current.apkFileName &&
        snapshot.latestVersion == current.latestVersion

/** Merge observations into the current rows, never resurrect or overwrite a concurrent user edit. */
internal fun planPackageSync(
    current: List<TrackedGithubApp>,
    observations: List<PackageSyncObservation>,
): PackageSyncPlan {
    val byId = observations.associateBy { it.snapshot.id }
    var changed = 0
    var skipped = observations.count { observation -> current.none { it.id == observation.snapshot.id } }
    val observedVersions = mutableListOf<Pair<TrackedGithubApp, String>>()
    val updated = current.map { app ->
        val observation = byId[app.id] ?: return@map app
        if (!samePackageDetectionInputs(observation.snapshot, app)) {
            skipped++
            return@map app
        }
        val packageName = if (app.packageLinkedExplicitly) app.detectedPackageName else {
            observation.packageName?.takeIf { it.isNotBlank() } ?: app.detectedPackageName
        }
        val label = if (app.packageLinkedExplicitly) app.displayName else {
            observation.label?.takeIf { it.isNotBlank() && packageName == observation.packageName } ?: app.displayName
        }
        val candidate = app.copy(detectedPackageName = packageName, displayName = label)
        if (candidate != app) changed++
        if (observation.packageName == candidate.detectedPackageName) {
            observation.installedVersion?.let { observedVersions += candidate to it }
        }
        candidate
    }
    return PackageSyncPlan(updated, changed, skipped, observedVersions)
}


/** Called while holding the repository mutation lock, after verifying the current storage. */
internal fun commitPackageSync(
    plan: PackageSyncPlan,
    persist: (List<TrackedGithubApp>) -> Boolean,
    onObservedVersion: (TrackedGithubApp, String) -> Unit,
): PackageSyncResult {
    if (plan.updatedCount > 0 && !persist(plan.apps)) return PackageSyncResult.SaveFailed
    plan.observedVersions.forEach { (app, installedVersion) -> onObservedVersion(app, installedVersion) }
    return PackageSyncResult.Completed(plan.updatedCount, plan.skippedCount)
}
