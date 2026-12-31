package com.droidisland.app.updates

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.droidisland.app.MainActivity
import com.droidisland.app.R
import com.droidisland.app.permissions.PermissionHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Polls only while the host service scope is active; does not install or request permissions. */
internal class AppUpdateRuntime(private val context: Context) {
    private companion object {
        const val CHANNEL_UPDATES_ID = "droidbubble_app_updates"
        const val UPDATE_NOTIFICATION_ID = 2002
    }

    fun start(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            delay(15_000L)
            while (isActive) {
                try {
                    val result =
                        UpdateManager
                            .checkGithubUpdates(context)
                    when (result) {
                        is UpdateCheckResult.UpdateAvailable -> showUpdateNotification(result.release.version)
                        UpdateCheckResult.UpToDate -> cancelUpdateNotification()
                        is UpdateCheckResult.Error -> Log.w("AppUpdateRuntime", "Self-update check failed: ${result.message}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("IslandOverlayService", "Auto-update check encountered error", e)
                }
                try {
                    val tracked = GithubAppsRepository
                        .getInstance(context)
                        .checkAllTrackedAppsForUpdates(sendNotifications = true)
                    if (tracked.status == TrackedRefreshStatus.FAILED ||
                        tracked.status == TrackedRefreshStatus.PARTIAL ||
                        tracked.status == TrackedRefreshStatus.STORAGE_UNAVAILABLE
                    ) {
                        Log.w("IslandOverlayService", "Tracked update check ${tracked.status}: checked=${tracked.checked}, failed=${tracked.failed}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("IslandOverlayService", "Tracked GitHub apps update check encountered error", e)
                }
                delay(2 * 60 * 60 * 1000L)
            }
        }
    }

    private fun showUpdateNotification(version: String) {
        if (!PermissionHelper.canPostNotifications(context, CHANNEL_UPDATES_ID)) return
        val notificationManager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel =
            NotificationChannel(
                CHANNEL_UPDATES_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Notifies when a new Droidisland update is available"
                setShowBadge(true)
            }
        notificationManager.createNotificationChannel(channel)

        val launchIntent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("EXTRA_SHOW_UPDATE", true)
            }
        val pendingIntent =
            PendingIntent.getActivity(
                context,
                UPDATE_NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_UPDATES_ID)
                .setSmallIcon(R.drawable.ic_notification_island)
                .setContentTitle("Update to $version")
                .setContentText("Update to $version")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(pendingIntent)
                .build()

        if (!PermissionHelper.canPostNotifications(context, CHANNEL_UPDATES_ID)) return
        notificationManager.notify(UPDATE_NOTIFICATION_ID, notification)
    }

    private fun cancelUpdateNotification() {
        val notificationManager = context.getSystemService(NotificationManager::class.java) ?: return
        notificationManager.cancel(UPDATE_NOTIFICATION_ID)
    }
}
