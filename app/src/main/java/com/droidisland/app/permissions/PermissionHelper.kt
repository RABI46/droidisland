package com.droidisland.app.permissions

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.droidisland.app.R

data class PermissionItem(
    val id: String,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val createIntent: (Context) -> Intent,
)

object PermissionHelper {
    const val BATTERY_OPTIMIZATION_ID = "battery_optimization"

    /** Open the app's Android settings instead of requesting a direct Doze exemption. */
    fun appBatterySettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

    fun isOverlayGranted(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun isNotificationListenerGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Optional permission for actual Bluetooth device names and reported battery data. */
    fun isBluetoothConnectGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    fun isNotificationPostingGranted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun canToggleBluetoothDirectly(context: Context): Boolean =
        bluetoothDirectToggleAllowed(Build.VERSION.SDK_INT, isBluetoothConnectGranted(context))

    /** A missing channel can be created on first use; a user-blocked channel/group stays blocked. */
    fun canPostNotifications(
        context: Context,
        channelId: String,
    ): Boolean =
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return false
            val channel = manager.getNotificationChannel(channelId)
            val groupBlocked = channel?.group?.let { manager.getNotificationChannelGroup(it)?.isBlocked } == true
            notificationPostingAllowed(
                runtimeGranted = isNotificationPostingGranted(context),
                appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
                channelBlocked = channel?.importance == NotificationManager.IMPORTANCE_NONE || groupBlocked,
            )
        }.getOrDefault(false)

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    fun isAccessibilityGranted(context: Context): Boolean {
        val enabledServices =
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
        val colonSplitter = android.text.TextUtils.SimpleStringSplitter(':')
        colonSplitter.setString(enabledServices)
        val myService = "${context.packageName}/${com.droidisland.app.service.IslandAccessibilityService::class.java.name}"
        val myShortService = "${context.packageName}/.service.IslandAccessibilityService"
        while (colonSplitter.hasNext()) {
            val componentName = colonSplitter.next()
            if (componentName.equals(myService, ignoreCase = true) || componentName.equals(myShortService, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun getPendingPermissions(context: Context): List<PermissionItem> {
        val list = mutableListOf<PermissionItem>()

        if (!isOverlayGranted(context)) {
            list.add(
                PermissionItem(
                    id = "overlay",
                    title = context.getString(R.string.permission_overlay_title),
                    description = context.getString(R.string.permission_overlay_desc),
                    isGranted = false,
                    createIntent = { ctx ->
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${ctx.packageName}"),
                        )
                    },
                ),
            )
        }

        if (!isNotificationListenerGranted(context)) {
            list.add(
                PermissionItem(
                    id = "notification_listener",
                    title = context.getString(R.string.permission_media_title),
                    description = context.getString(R.string.permission_media_desc),
                    isGranted = false,
                    createIntent = {
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    },
                ),
            )
        }

        if (!isNotificationPostingGranted(context)) {
            list.add(
                PermissionItem(
                    id = "post_notifications",
                    title = context.getString(R.string.permission_post_title),
                    description = context.getString(R.string.permission_post_desc),
                    isGranted = false,
                    createIntent = { ctx ->
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        }
                    },
                ),
            )
        }

        if (!isBatteryOptimizationIgnored(context)) {
            list.add(
                PermissionItem(
                    id = BATTERY_OPTIMIZATION_ID,
                    title = context.getString(R.string.permission_battery_title),
                    description = context.getString(R.string.permission_battery_desc),
                    isGranted = false,
                    createIntent = ::appBatterySettingsIntent,
                ),
            )
        }

        if (!isAccessibilityGranted(context)) {
            list.add(
                PermissionItem(
                    id = "accessibility",
                    title = context.getString(R.string.permission_accessibility_title),
                    description = context.getString(R.string.permission_accessibility_desc),
                    isGranted = false,
                    createIntent = {
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    },
                ),
            )
        }

        return list
    }
}
