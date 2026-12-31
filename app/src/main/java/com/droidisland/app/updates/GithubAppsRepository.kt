package com.droidisland.app.updates

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.droidisland.app.util.trackedReleaseIdentity
import com.droidisland.app.MainActivity
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection

data class TrackedGithubApp(
    val id: String,
    val owner: String,
    val repo: String,
    val displayName: String,
    val notifyNewReleases: Boolean = true,
    val detectedPackageName: String = "",
    val latestTag: String = "",
    val latestVersion: String = "",
    val latestReleaseName: String = "",
    val latestChangelog: String = "",
    val apkDownloadUrl: String = "",
    val apkFileName: String = "",
    val apkSizeBytes: Long = 0L,
    // The initial tracked release is an acknowledged baseline; subsequent advances require accepted notification dispatch.
    val lastNotifiedTag: String = "",
    val lastCheckedTimeMs: Long = 0L,
    val pendingNotificationTag: String = "",
    // A user-selected package is authoritative even when currently uninstalled.
    val packageLinkedExplicitly: Boolean = false,
)

class GithubAppsRepository private constructor(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs get() = appContext.getSharedPreferences("github_apps_prefs", Context.MODE_PRIVATE)

    private val storage = TrackedAppsStorage(
        read = { prefs.getString("tracked_github_apps_json", null) },
        write = { raw -> prefs.edit().putString("tracked_github_apps_json", raw).commit() },
    )
    private val _storageState = MutableStateFlow(storage.state)
    internal val storageState: StateFlow<TrackedAppsStorageState> = _storageState.asStateFlow()
    private val currentApps: List<TrackedGithubApp>
        get() = (_storageState.value as? TrackedAppsStorageState.Ready)?.apps.orEmpty()
    private val releaseCheckMutex = Mutex()

    suspend fun retryStorageRead(): Boolean = withContext(Dispatchers.IO) {
        synchronized(this@GithubAppsRepository) {
            val state = storage.retry()
            _storageState.value = state
            state is TrackedAppsStorageState.Ready
        }
    }

    internal suspend fun retryStorageWrite(): Boolean = withContext(Dispatchers.IO) {
        synchronized(this@GithubAppsRepository) {
            val saved = storage.retryFailedWrite()
            _storageState.value = storage.state
            saved
        }
    }

    private fun verifyStorage(): Boolean {
        val valid = storage.verifyCurrent()
        _storageState.value = storage.state
        return valid
    }

    private fun persist(list: List<TrackedGithubApp>): Boolean {
        val saved = storage.replace(list)
        _storageState.value = storage.state
        return saved
    }

    suspend fun addOrUpdateApp(app: TrackedGithubApp): Boolean = withContext(Dispatchers.IO) {
        synchronized(this@GithubAppsRepository) { addOrUpdateAppLocked(app) }
    }

    private fun addOrUpdateAppLocked(app: TrackedGithubApp): Boolean {
        if (_storageState.value !is TrackedAppsStorageState.Ready) return false
        val current = currentApps.toMutableList()
        val index =
            current.indexOfFirst {
                it.id == app.id || (it.owner.equals(app.owner, ignoreCase = true) && it.repo.equals(app.repo, ignoreCase = true))
            }
        if (index >= 0) {
            current[index] = app
        } else {
            current.add(0, app)
        }
        return persist(current)
    }

    internal suspend fun setReleaseNotificationsEnabled(id: String, enabled: Boolean): TrackedGithubApp? =
        withContext(Dispatchers.IO) {
            synchronized(this@GithubAppsRepository) {
                val app = currentApps.firstOrNull { it.id == id } ?: return@synchronized null
                val updated = app.copy(
                    notifyNewReleases = enabled,
                    pendingNotificationTag = app.pendingNotificationTag.takeIf { enabled }.orEmpty(),
                )
                updated.takeIf { addOrUpdateAppLocked(it) }
            }
        }

    internal suspend fun linkInstalledPackage(id: String, packageName: String, label: String): Boolean =
        withContext(Dispatchers.IO) {
            synchronized(this@GithubAppsRepository) {
                val current = currentApps.firstOrNull { it.id == id } ?: return@synchronized false
                pendingInstallerOwnership.cancelTracked(id)
                addOrUpdateAppLocked(current.copy(
                    detectedPackageName = packageName,
                    displayName = label.ifBlank { current.displayName },
                    packageLinkedExplicitly = true,
                ))
            }
        }

    suspend fun removeApp(id: String): Boolean = withContext(Dispatchers.IO) {
        synchronized(this@GithubAppsRepository) {
            if (_storageState.value !is TrackedAppsStorageState.Ready) return@synchronized false
            if (currentApps.none { it.id == id }) return@synchronized false
            // Explicit removal cancels download/resume intent before changing persistent tracking.
            pendingInstallerOwnership.cancelTracked(id)
            persist(currentApps.filterNot { it.id == id })
        }
    }

    fun parseGithubUrl(input: String): Pair<String, String>? {
        val trimmed = input.trim().removeSuffix("/").removeSuffix(".git")
        if (trimmed.isBlank()) return null

        val regex = Regex("""(?:https?://)?(?:www\.)?github\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+).*""", RegexOption.IGNORE_CASE)
        val match = regex.matchEntire(trimmed)
        if (match != null) {
            val owner = match.groupValues[1]
            val repo = match.groupValues[2]
            if (owner.isNotBlank() && repo.isNotBlank()) return owner to repo
        }

        val slashParts = trimmed.split("/").filter { it.isNotBlank() }
        if (slashParts.size == 2 && !slashParts[0].contains(".") && !slashParts[1].contains(" ")) {
            return slashParts[0] to slashParts[1]
        }
        return null
    }

    suspend fun fetchLatestAndroidRelease(
        owner: String,
        repo: String,
    ): GithubReleaseFetchResult =
        withContext(Dispatchers.IO) {
            // 1. Try GitHub Releases API
            val apiResult = fetchViaGithubApi(owner, repo)
            if (apiResult !is GithubReleaseFetchResult.Error) return@withContext apiResult

            // 2. Preserve the existing fallback for an unavailable API.
            ensureActive()
            fetchViaAtomAndExpandedAssets(owner, repo)
        }

    private fun discoveryError(owner: String, repo: String) =
        GithubReleaseFetchResult.Error(appContext.getString(R.string.github_repo_unreachable, owner, repo))

    private fun fetchViaGithubApi(
        owner: String,
        repo: String,
    ): GithubReleaseFetchResult =
        try {
            withGithubReleaseConnection(
                url = githubReleaseApiUrl(owner, repo, perPage = 10),
                timeoutMs = 10000,
                userAgent = "Droidisland-GitHubUpdater",
                accept = "application/vnd.github+json",
            ) { connection ->
                val code = connection.responseCode
                if (code == 404) {
                    return@withGithubReleaseConnection GithubReleaseFetchResult.Rejected(
                        reason = appContext.getString(R.string.github_repo_not_found, owner, repo),
                    )
                }
                if (code != HttpURLConnection.HTTP_OK) return@withGithubReleaseConnection discoveryError(owner, repo)

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val releases = JSONArray(body)
                if (releases.length() == 0) {
                    return@withGithubReleaseConnection GithubReleaseFetchResult.Rejected(
                        reason = appContext.getString(R.string.github_repo_no_releases),
                    )
                }

                for (release in parseGithubReleases(releases, requireCompleteAssets = true)) {
                    val found = trackedReleaseFromApi(release, Build.SUPPORTED_ABIS.toList()) ?: continue
                    return@withGithubReleaseConnection found
                }

                GithubReleaseFetchResult.Rejected(
                    reason = appContext.getString(R.string.github_repo_no_apk, owner, repo),
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            discoveryError(owner, repo)
        }

    private fun fetchViaAtomAndExpandedAssets(
        owner: String,
        repo: String,
    ): GithubReleaseFetchResult =
        try {
            withGithubReleaseConnection(
                url = githubReleaseAtomUrl(owner, repo),
                timeoutMs = 10000,
                userAgent = "Droidisland-GitHubUpdater",
            ) { connection ->
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withGithubReleaseConnection discoveryError(owner, repo)
                val xml = connection.inputStream.bufferedReader().use { it.readText() }

                trackedReleaseFromAtom(
                    entries = parseGithubAtomEntries(xml),
                    lookup = { tag -> findApkInExpandedAssets(owner, repo, tag) },
                    noApk = GithubReleaseFetchResult.Rejected(appContext.getString(R.string.github_repo_no_apk, owner, repo)),
                    unavailable = discoveryError(owner, repo),
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            discoveryError(owner, repo)
        }

    private fun findApkInExpandedAssets(
        owner: String,
        repo: String,
        tagName: String,
    ): ExpandedAssetsLookup =
        try {
            withGithubReleaseConnection(
                url = "https://github.com/$owner/$repo/releases/expanded_assets/$tagName",
                timeoutMs = 8000,
                userAgent = "Droidisland-GitHubUpdater",
            ) { connection ->
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withGithubReleaseConnection ExpandedAssetsLookup.Unavailable
                val html = connection.inputStream.bufferedReader().use { it.readText() }
                val regex = Regex("""href=["'](/[^"']*?/releases/download/[^"']*?\.apk)["']""", RegexOption.IGNORE_CASE)
                val match = regex.find(html) ?: return@withGithubReleaseConnection ExpandedAssetsLookup.NoApk
                val path = match.groupValues[1]
                ExpandedAssetsLookup.Found("https://github.com$path", path.substringAfterLast("/"))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ExpandedAssetsLookup.Unavailable
        }

    fun detectInstalledPackage(app: TrackedGithubApp): Pair<String, String>? {
        val pm = appContext.packageManager
        // 1. Check explicitly saved package name first
        if (app.detectedPackageName.isNotBlank()) {
            val installedVer = getInstalledVersionName(pm, app.detectedPackageName)
            if (installedVer != null) {
                return app.detectedPackageName to installedVer
            }
        }
        if (app.packageLinkedExplicitly) return null

        // 2. Check cached APK archive if previously downloaded for this app
        val cachedArchivePkg = inspectCachedApkPackageName(app)
        if (!cachedArchivePkg.isNullOrBlank()) {
            val installedVer = getInstalledVersionName(pm, cachedArchivePkg)
            if (installedVer != null) {
                return cachedArchivePkg to installedVer
            }
        }

        // 3. Heuristic match against installed and launcher apps.
        return runCatching {
            val best = rankCandidatePackages(app, collectInstalledPackageLabels(pm)) ?: return@runCatching null
            getInstalledVersionName(pm, best)?.let { best to it }
        }.getOrNull()
    }

    private fun collectInstalledPackageLabels(pm: PackageManager): Map<String, String> {
        val candidatePackages = LinkedHashMap<String, String>() // packageName -> label
        // Gather via getInstalledApplications
        runCatching {
            val apps =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledApplications(0)
                }
            for (appInfo in apps) {
                val pkg = appInfo.packageName ?: continue
                val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault("")
                candidatePackages[pkg] = label
            }
        }
        // Also gather via CATEGORY_LAUNCHER queryIntentActivities as a fallback
        runCatching {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfos =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(launcherIntent, 0)
                }
            for (ri in resolveInfos) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!candidatePackages.containsKey(pkg)) {
                    val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault("")
                    candidatePackages[pkg] = label
                }
            }
        }

        return candidatePackages
    }

    private fun inspectCachedApkPackageName(app: TrackedGithubApp): String? {
        return runCatching {
            val updatesDir = File(appContext.cacheDir, "github_apks")
            if (!updatesDir.exists()) return null
            val safeName =
                app.apkFileName
                    .ifBlank { "${app.repo}-${app.latestVersion}.apk" }
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
            val exactFile = File(updatesDir, safeName)
            val targetFile =
                when {
                    exactFile.exists() -> {
                        exactFile
                    }

                    else -> {
                        updatesDir.listFiles()?.firstOrNull {
                            it.name.endsWith(".apk", ignoreCase = true) &&
                                it.name.contains(app.repo.replace(Regex("[^A-Za-z0-9._-]"), "_"), ignoreCase = true)
                        }
                    }
                } ?: return null

            val pm = appContext.packageManager
            val archiveInfo =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(targetFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(targetFile.absolutePath, 0)
                }
            archiveInfo?.packageName?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun getInstalledVersionName(
        pm: PackageManager,
        packageName: String,
    ): String? =
        runCatching {
            val info =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(packageName, 0)
                }
            info.versionName ?: ""
        }.getOrNull()

    suspend fun syncDetectedPackageNames(): PackageSyncResult = withContext(Dispatchers.IO) {
        val snapshots = synchronized(this@GithubAppsRepository) {
            if (!verifyStorage()) return@withContext PackageSyncResult.StorageUnavailable
            currentApps
        }
        val observations = try {
            snapshots.map { app ->
                ensureActive()
                val detected = detectInstalledPackage(app)
                val pkg = detected?.first ?: if (app.packageLinkedExplicitly) null else inspectCachedApkPackageName(app)
                val resolvedLabel =
                    if (!pkg.isNullOrBlank() && app.displayName.equals(app.repo, ignoreCase = true) && !app.packageLinkedExplicitly) {
                        runCatching {
                            val pm = appContext.packageManager
                            val ai =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                                } else {
                                    @Suppress("DEPRECATION")
                                    pm.getApplicationInfo(pkg, 0)
                                }
                            pm.getApplicationLabel(ai).toString().takeIf { it.isNotBlank() }
                        }.getOrNull()
                    } else {
                        null
                    }
                PackageSyncObservation(app, pkg, resolvedLabel, detected?.second)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withContext PackageSyncResult.ObservationFailed
        }
        ensureActive()
        synchronized(this@GithubAppsRepository) {
            if (!verifyStorage()) return@synchronized PackageSyncResult.StorageUnavailable
            ensureActive()
            val plan = planPackageSync(currentApps, observations)
            // Cleanup only against an accepted, current observation and after any required commit.
            commitPackageSync(plan, ::persist) { app, installedVersion ->
                if (!isUpdateAvailable(installedVersion, app.latestVersion)) {
                    runCatching { cancelReleaseNotification(app) }
                }
            }
        }
    }

    fun isUpdateAvailable(
        installedVersion: String,
        latestVersion: String,
    ): Boolean = isNewerReleaseVersion(latestVersion, installedVersion)

    fun openReleasePage(app: TrackedGithubApp): Boolean {
        val validPart = Regex("[A-Za-z0-9._-]+")
        if (!validPart.matches(app.owner) || !validPart.matches(app.repo)) return false
        return runCatching {
            val url =
                Uri
                    .Builder()
                    .scheme("https")
                    .authority("github.com")
                    .appendPath(app.owner)
                    .appendPath(app.repo)
                    .appendPath("releases")
                    .build()
            appContext.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    suspend fun downloadAndInstallApk(
        app: TrackedGithubApp,
        onProgress: (Float) -> Unit,
    ): InstallRequestResult {
        // This method is entered only from the user-selected Update action; later completion
        // cannot supersede a newer explicit request in another update surface.
        val request = pendingInstallerOwnership.begin(InstallerOwner.Tracked(app.id))
        return withContext(Dispatchers.IO) {
            var output: File? = null
            var keep = false
            try {
                // For a new app there is no installed signing identity to compare with.
                val expected = detectInstalledPackage(app)?.first ?: return@withContext InstallRequestResult.Failed(null)
                require(TrustedApkDownload.isReleaseUrl(app.apkDownloadUrl, app.owner, app.repo))
                val folder = File(appContext.cacheDir, "github_apks").apply { mkdirs() }
                val file = File.createTempFile("verified-", ".apk", folder)
                output = file
                TrustedApkDownload.download(app.apkDownloadUrl, file, app.apkSizeBytes) {
                    coroutineContext.ensureActive()
                    onProgress(it)
                }
                when (val check = UpdateVerifier.verify(appContext, file, null, expected)) {
                    is ApkCheck.Invalid -> return@withContext InstallRequestResult.Failed(check.reason)
                    is ApkCheck.Valid -> Unit
                }
                withContext(Dispatchers.Main) {
                    pendingInstallerOwnership.submit(
                        request = request,
                        file = file,
                        allowed = {
                            currentApps.any { current ->
                                current.id == app.id && current.owner == app.owner && current.repo == app.repo &&
                                    (!current.packageLinkedExplicitly || current.detectedPackageName == expected)
                            }
                        },
                        // Recheck the originally selected installed package, version and signer on every handoff.
                        verify = { UpdateVerifier.verify(appContext, file, null, expected) },
                        launch = { requestInstallerForVerifiedApk(appContext, file) },
                    ).also { outcome ->
                        keep = outcome !is InstallRequestResult.Failed
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                InstallRequestResult.Failed(failure.message)
            } finally {
                if (!keep) {
                    pendingInstallerOwnership.cancel(request)
                    output?.delete()
                }
            }
        }
    }

    suspend fun checkAllTrackedAppsForUpdates(sendNotifications: Boolean = true): TrackedRefreshResult =
        releaseCheckMutex.withLock {
            withContext(Dispatchers.IO) {
                if (_storageState.value !is TrackedAppsStorageState.Ready) {
                    return@withContext TrackedRefreshResult(storageUnavailable = true)
                }
                val currentList = currentApps
                var checked = 0
                var failed = 0
                var skipped = 0
                val now = System.currentTimeMillis()
                for ((index, tracked) in currentList.withIndex()) {
                    ensureActive()
                    if (_storageState.value !is TrackedAppsStorageState.Ready) {
                        return@withContext TrackedRefreshResult(checked, failed, skipped, currentList.size - index, storageUnavailable = true)
                    }
                    val res = try {
                        fetchLatestAndroidRelease(tracked.owner, tracked.repo)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        failed++
                        continue
                    }
                    if (res !is GithubReleaseFetchResult.Found) {
                        failed++
                        continue
                    }
                    val current = currentApps.firstOrNull { it.id == tracked.id }
                    if (current == null) {
                        skipped++
                        continue
                    }
                    val detected = try {
                        detectInstalledPackage(current)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failed++
                        continue
                    }
                    // Refresh and record under the same lock as explicit tracking/notification preference changes.
                    // Never re-add a removed app or use the opt-in flag from before a network request.
                    synchronized(this@GithubAppsRepository) {
                        if (!verifyStorage()) {
                            failed++
                            return@synchronized
                        }
                        val app = currentApps.firstOrNull { it.id == tracked.id }
                        if (app == null) {
                            skipped++
                            return@synchronized
                        }
                        if (!samePackageDetectionInputs(current, app)) {
                            skipped++
                            return@synchronized
                        }
                        val installedVer = detected?.second
                        val isNewRelease = app.latestTag.isNotBlank() && res.tagName != app.latestTag
                        val hasUpdate = if (installedVer != null) isUpdateAvailable(installedVer, res.version) else isNewRelease
                        val retryAllowed = installedVer == null || hasUpdate
                        val shouldNotify = app.shouldNotifyTrackedRelease(res.tagName, sendNotifications, hasUpdate, retryAllowed)
                        val updatedApp =
                            app.copy(
                                detectedPackageName = detected?.first?.takeUnless { app.packageLinkedExplicitly } ?: app.detectedPackageName,
                                latestTag = res.tagName,
                                latestVersion = res.version,
                                latestReleaseName = res.releaseName,
                                latestChangelog = res.changelog,
                                apkDownloadUrl = res.apkDownloadUrl,
                                apkFileName = res.apkFileName,
                                apkSizeBytes = res.apkSizeBytes,
                                lastCheckedTimeMs = now,
                            )
                        val accepted = shouldNotify && postReleaseNotification(updatedApp)
                        if (addOrUpdateAppLocked(updatedApp.recordTrackedReleaseNotice(res.tagName, shouldNotify, accepted, retryAllowed))) {
                            checked++
                        } else {
                            failed++
                        }
                        if (!shouldNotify && installedVer != null && !hasUpdate) {
                            // Notification cleanup is separate from the confirmed metadata refresh.
                            runCatching { cancelReleaseNotification(updatedApp) }
                        }
                    }
                }
                TrackedRefreshResult(checked, failed, skipped, storageUnavailable = _storageState.value !is TrackedAppsStorageState.Ready)
            }
        }

    private fun cancelReleaseNotification(app: TrackedGithubApp) {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val identity = trackedReleaseIdentity(app.id)
        nm.cancel(identity.tag, identity.id)
    }

    /** Accepted by the local notification policy/manager, not proof it was displayed to the user. */
    private fun postReleaseNotification(app: TrackedGithubApp): Boolean =
        runCatching {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
            val channelId = "github_app_updates_channel"
            if (!PermissionHelper.canPostNotifications(appContext, channelId)) return false
            val channel =
                NotificationChannel(
                    channelId,
                    "GitHub App Releases",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Notifications when tracked GitHub Android apps publish a new release"
                }
            nm.createNotificationChannel(channel)

            val openIntent =
                Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    // Intent filter equality includes data: each tracked app owns its own PendingIntent.
                    data = Uri.Builder().scheme("droidisland").authority("tracked-release").appendPath(app.id).build()
                }
            val pi =
                PendingIntent.getActivity(
                    appContext,
                    0,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

            val notif =
                NotificationCompat
                    .Builder(appContext, channelId)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("${app.displayName} ${app.latestTag} Released")
                    .setContentText(app.latestReleaseName.ifBlank { "A new Android APK release is available on GitHub." })
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build()

            if (!PermissionHelper.canPostNotifications(appContext, channelId)) return false
            val identity = trackedReleaseIdentity(app.id)
            nm.notify(identity.tag, identity.id, notif)
            true
        }.getOrDefault(false)

    companion object {
        @Volatile
        private var instance: GithubAppsRepository? = null

        fun getInstance(context: Context): GithubAppsRepository =
            instance ?: synchronized(this) {
                instance ?: GithubAppsRepository(context.applicationContext).also { instance = it }
            }
    }
}
