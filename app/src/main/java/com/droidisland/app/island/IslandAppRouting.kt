package com.droidisland.app.island

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.droidisland.app.island.quicktools.QuickToolsActivity
import com.droidisland.app.model.IslandPriority
import kotlinx.coroutines.isActive

fun launchAppOrIntent(
    context: android.content.Context,
    packageName: String?,
    fallbackPendingIntent: PendingIntent? = null,
): Boolean {
    // 1. If it is an app, open it directly via its launcher intent with NEW_TASK
    if (!packageName.isNullOrBlank()) {
        try {
            val pm = context.packageManager
            val launchIntent = pm.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
                )
                context.startActivity(launchIntent)
                return true
            }
        } catch (e: Throwable) {
            Log.e("IslandView", "Failed to launch app by package name: $packageName", e)
        }
    }

    // 2. If it is not a launchable app or launchIntent failed, try the PendingIntent with background activity start allowed
    if (fallbackPendingIntent != null) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options =
                    ActivityOptions
                        .makeBasic()
                        .apply {
                            pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                        }.toBundle()
                fallbackPendingIntent.send(context, 0, null, null, null, null, options)
            } else {
                fallbackPendingIntent.send()
            }
            return true
        } catch (e: Throwable) {
            Log.e("IslandView", "Failed to send pendingIntent", e)
        }
    }

    return false
}

/** Shared current privacy gate for actionable cards, including local task progress. */
internal fun notificationContentVisible(context: Context): Boolean {
    val keyguard = runCatching { context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager }.getOrNull()
    val mode = com.droidisland.app.island.quicktools.IslandToolModes.state.value
    return !IslandStateManager.isDeviceLocked.value && keyguard?.isKeyguardLocked == false &&
        !mode.discreet && !mode.hideIsland()
}

internal fun openNotificationContent(
    context: Context,
    item: com.droidisland.app.model.NotificationInfo?,
    kind: NotificationCardKind,
    order: NotificationOpenOrder,
): Boolean {
    val request = notificationContentRequest(item, kind, order) ?: return false
    return IslandStateManager.dispatchNotificationContent(context, request)
}

/** The two old UI launch orders remain explicit rather than being silently normalized. */
internal fun launchObservedNotificationContent(
    context: Context,
    packageName: String,
    contentIntent: PendingIntent?,
    order: NotificationOpenOrder,
): Boolean = when (order) {
    NotificationOpenOrder.APP_FIRST -> launchAppOrIntent(context, packageName, contentIntent)
    NotificationOpenOrder.CONTENT_FIRST ->
        launchAppOrIntent(context, null, contentIntent) || launchAppOrIntent(context, packageName)
}

/** Exactly one route crosses the gesture-to-platform boundary. */
internal sealed interface PriorityLaunchTarget {
    data class App(val packageName: String?, val fallback: PendingIntent?) : PriorityLaunchTarget

    data class Notification(val request: NotificationContentRequest) : PriorityLaunchTarget

    data class Expand(val priority: IslandPriority) : PriorityLaunchTarget

    enum class SystemSettings : PriorityLaunchTarget {
        DISPLAY,
        WIFI,
    }

    data object QuickTools : PriorityLaunchTarget
}

internal fun openPriorityTarget(
    context: Context,
    target: PriorityLaunchTarget?,
): Boolean =
    when (target) {
        PriorityLaunchTarget.QuickTools ->
            completeAcceptedAction(
                attempt = { QuickToolsActivity.open(context) },
                complete = { IslandStateManager.collapse() },
            )

        is PriorityLaunchTarget.Expand -> {
            IslandStateManager.expand(target.priority)
            true
        }

        is PriorityLaunchTarget.App -> launchAppOrIntent(context, target.packageName, target.fallback)
        is PriorityLaunchTarget.Notification ->
            IslandStateManager.dispatchNotificationContent(context, target.request)

        is PriorityLaunchTarget.SystemSettings ->
            runCatching {
                val action =
                    when (target) {
                        PriorityLaunchTarget.SystemSettings.DISPLAY -> android.provider.Settings.ACTION_DISPLAY_SETTINGS
                        PriorityLaunchTarget.SystemSettings.WIFI -> android.provider.Settings.ACTION_WIFI_SETTINGS
                    }
                context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess

        null -> false
    }

class TeardropIslandShape(
    private val topEarRadius: Dp,
    private val bottomCornerRadius: Dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val earPx = with(density) { topEarRadius.toPx() }.coerceIn(0f, (w * 0.24f).coerceAtLeast(0f))
        val innerW = (w - 2f * earPx).coerceAtLeast(0f)
        val bottomR =
            with(density) { bottomCornerRadius.toPx() }
                .coerceIn(0f, minOf(innerW / 2f, (h - earPx).coerceAtLeast(0f)))

        val path =
            Path().apply {
                moveTo(0f, 0f)
                // Top-left outward-rounded corner (concave flare from top bezel down into left side)
                quadraticTo(earPx, 0f, earPx, earPx)
                // Left vertical side down to bottom-left corner
                lineTo(earPx, h - bottomR)
                // Bottom-left rounded corner (convex)
                quadraticTo(earPx, h, earPx + bottomR, h)
                // Bottom horizontal edge
                lineTo(w - earPx - bottomR, h)
                // Bottom-right rounded corner (convex)
                quadraticTo(w - earPx, h, w - earPx, h - bottomR)
                // Right vertical side up to top-right ear
                lineTo(w - earPx, earPx)
                // Top-right outward-rounded corner (concave flare back up to top bezel)
                quadraticTo(w - earPx, 0f, w, 0f)
                close()
            }
        return Outline.Generic(path)
    }
}
