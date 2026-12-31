package com.droidisland.app.service

import android.app.PendingIntent
import android.graphics.Bitmap
import com.droidisland.app.model.LiveActivityDetails
import com.droidisland.app.model.NotificationAction
import com.droidisland.app.model.NotificationInfo

internal fun listenerNotificationInfo(
    key: String,
    packageName: String,
    appName: String,
    title: String?,
    text: String?,
    timestamp: Long,
    ongoing: Boolean,
    details: LiveActivityDetails?,
    actions: List<NotificationAction>,
    iconBitmap: Bitmap?,
    contentIntent: PendingIntent?,
    conversationId: String?,
    popupDurationMs: Long?,
): NotificationInfo =
    NotificationInfo(
        key = key,
        packageName = packageName,
        appName = appName,
        title = title ?: appName,
        text = details?.details ?: text.orEmpty(),
        iconBitmap = iconBitmap,
        contentIntent = contentIntent,
        actions = actions,
        timestamp = timestamp,
        progress = details?.percentage ?: -1,
        maxProgress = if (details?.percentage != null) 100 else 0,
        isIndeterminate = details != null && details.percentage == null,
        isOngoing = ongoing,
        isNavigation = details?.kind == LiveActivityDetails.Kind.NAVIGATION,
        conversationId = conversationId.takeIf { details == null },
        liveActivityDetails = details,
        popupDurationMs = popupDurationMs.takeIf { details == null },
    )
