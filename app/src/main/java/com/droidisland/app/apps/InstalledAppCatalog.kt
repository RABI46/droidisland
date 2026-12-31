package com.droidisland.app.apps

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import java.util.concurrent.ConcurrentHashMap

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val iconBitmap: Bitmap?,
)

object InstalledAppCatalog {
    private val appInfoCache = ConcurrentHashMap<String, InstalledAppInfo>()

    private val usageRanking = UsageRankingCache<InstalledAppInfo>()

    private fun getOrLoadInstalledAppInfo(
        pm: android.content.pm.PackageManager,
        pkg: String,
    ): InstalledAppInfo? {
        appInfoCache[pkg]?.let { cached ->
            if (cached.iconBitmap == null || !cached.iconBitmap.isRecycled) {
                return cached
            }
        }
        return try {
            val appInfo = pm.getApplicationInfo(pkg, 0)
            val info =
                InstalledAppInfo(
                    packageName = pkg,
                    label = pm.getApplicationLabel(appInfo)?.toString() ?: pkg,
                    iconBitmap = drawableToBitmap(pm.getApplicationIcon(appInfo)),
                )
            appInfoCache[pkg] = info
            info
        } catch (_: Throwable) {
            null
        }
    }

    fun drawableToBitmap(drawable: Drawable?): Bitmap? {
        if (drawable == null) return null
        val maxIconSize = 96
        if (drawable is BitmapDrawable) {
            val bmp = drawable.bitmap
            if (bmp != null && !bmp.isRecycled) {
                val isHardware = bmp.config == Bitmap.Config.HARDWARE
                if (!isHardware && bmp.width in 1..maxIconSize && bmp.height in 1..maxIconSize) {
                    return bmp
                }
                return try {
                    val softwareBmp =
                        if (isHardware) {
                            bmp.copy(Bitmap.Config.ARGB_8888, false) ?: bmp
                        } else {
                            bmp
                        }
                    val targetW = softwareBmp.width.coerceIn(1, maxIconSize)
                    val targetH = softwareBmp.height.coerceIn(1, maxIconSize)
                    if (softwareBmp.width != targetW || softwareBmp.height != targetH) {
                        Bitmap.createScaledBitmap(softwareBmp, targetW, targetH, true)
                    } else {
                        softwareBmp
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        }
        val w = (drawable.intrinsicWidth.takeIf { it > 0 } ?: maxIconSize).coerceIn(1, maxIconSize)
        val h = (drawable.intrinsicHeight.takeIf { it > 0 } ?: maxIconSize).coerceIn(1, maxIconSize)
        return try {
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val allowed = runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return@runCatching false
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            ) == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
        if (!allowed) usageRanking.invalidate()
        return allowed
    }

    /** Observes only this application's usage-access app-op; callers own the returned cleanup. */
    internal fun watchUsageStatsPermission(context: Context, onChanged: (Boolean) -> Unit): () -> Unit {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return {}
        val listener = AppOpsManager.OnOpChangedListener { op, pkg ->
            if (op == AppOpsManager.OPSTR_GET_USAGE_STATS && pkg == context.packageName) {
                // Invalidate on every mode change: a revoked-and-restored grant must not reuse old ranking.
                usageRanking.invalidate()
                onChanged(hasUsageStatsPermission(context))
            }
        }
        val registered = runCatching {
            appOps.startWatchingMode(AppOpsManager.OPSTR_GET_USAGE_STATS, context.packageName, listener)
        }.isSuccess
        return {
            if (registered) runCatching { appOps.stopWatchingMode(listener) }
        }
    }

    /** Ranked usage when currently authorized; otherwise ordinary, unranked launcher suggestions. */
    internal fun getSuggestedApps(context: Context, limit: Int = 6): AppSelectionResult {
        require(limit >= 0)
        if (limit == 0) return AppSelectionResult(emptyList(), AppSelectionSource.LAUNCHER_FALLBACK)

        // Authorization is checked before looking at the ranking cache, and again before returning it.
        val authorized = hasUsageStatsPermission(context)
        val now = android.os.SystemClock.elapsedRealtime()
        val cached = usageRanking.lookup(authorized, now, limit)
        cached.values?.let {
            if (usageRanking.isCurrent(cached.generation, hasUsageStatsPermission(context))) {
                return AppSelectionResult(it, AppSelectionSource.USAGE_RANKED)
            }
        }

        val pm = context.packageManager
        val resolveInfos = launcherEntries(context)
        val launcherPackages = resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet()

        if (authorized && hasUsageStatsPermission(context)) {
            val ranked = runCatching {
                val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                val endTime = System.currentTimeMillis()
                val startTime = endTime - 1000L * 60 * 60 * 24 * 7
                val stats = usageStatsManager?.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, startTime, endTime).orEmpty()
                val usageByPackage = mutableMapOf<String, Long>()
                for (stat in stats) {
                    val pkg = stat.packageName
                    if (pkg in launcherPackages && pkg != context.packageName) {
                        usageByPackage[pkg] = (usageByPackage[pkg] ?: 0L) + stat.totalTimeInForeground
                    }
                }
                usageByPackage.entries
                    .filter { it.value > 0 }
                    .sortedByDescending { it.value }
                    .map { it.key }
                    .take(limit)
                    .mapNotNull { pkg -> getOrLoadInstalledAppInfo(pm, pkg) }
            }.getOrDefault(emptyList())
            if (usageRanking.store(cached.generation, hasUsageStatsPermission(context), now, ranked) &&
                usageRanking.isCurrent(cached.generation, hasUsageStatsPermission(context))
            ) {
                return AppSelectionResult(ranked, AppSelectionSource.USAGE_RANKED)
            }
        }

        // Preserve the existing deduplicated launcher order, without treating it as usage history.
        val fallback = resolveInfos.mapNotNull { getOrLoadLauncherAppInfo(pm, it) }.take(limit)
        return AppSelectionResult(fallback, AppSelectionSource.LAUNCHER_FALLBACK)
    }

    private fun launcherEntries(context: Context): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val entries = try {
            context.packageManager.queryIntentActivities(intent, 0)
        } catch (_: Exception) {
            emptyList()
        }
        return uniqueLauncherEntries(entries, context.packageName) { it.activityInfo?.packageName }
    }

    private fun launcherLabel(pm: PackageManager, entry: ResolveInfo, pkg: String): String =
        runCatching { entry.loadLabel(pm)?.toString() }.getOrNull() ?: pkg

    private fun getOrLoadLauncherAppInfo(pm: PackageManager, entry: ResolveInfo): InstalledAppInfo? {
        val pkg = entry.activityInfo?.packageName ?: return null
        return appInfoCache[pkg]?.takeIf { it.iconBitmap == null || !it.iconBitmap.isRecycled }
            ?: runCatching {
                InstalledAppInfo(
                    packageName = pkg,
                    label = launcherLabel(pm, entry, pkg),
                    iconBitmap = drawableToBitmap(entry.loadIcon(pm)),
                ).also { appInfoCache[pkg] = it }
            }.getOrNull()
    }

    /** Deduplicated launcher apps visible to Android, excluding DroidIsland itself. */
    fun getLauncherApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        return launcherEntries(context)
            .mapNotNull { getOrLoadLauncherAppInfo(pm, it) }
            .sortedBy { it.label.lowercase() }
    }

    // Context rules need names only: do not decode or retain icons for this list.
    fun getLauncherMetadata(context: Context): List<LauncherAppMetadata> {
        val pm = context.packageManager
        return launcherEntries(context)
            .mapNotNull { entry ->
                val pkg = entry.activityInfo?.packageName ?: return@mapNotNull null
                LauncherAppMetadata(pkg, launcherLabel(pm, entry, pkg))
            }.sortedBy { it.label.lowercase() }
    }

    fun getAppsByPackages(
        context: Context,
        packages: List<String>,
    ): List<InstalledAppInfo> {
        val pm = context.packageManager
        return packages.distinct().mapNotNull { pkg ->
            getOrLoadInstalledAppInfo(pm, pkg)
        }
    }
}
