package com.droidisland.app.service

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager

/** Unknown visibility must not authorize foreground tools or an unlock event. */
internal data class DeviceVisibility(val interactive: Boolean?, val keyguardLocked: Boolean?) {
    val unlocked: Boolean get() = interactive == true && keyguardLocked == false
    val lockedForPrivacy: Boolean get() = !unlocked
    val confirmedLocked: Boolean get() = interactive == false || keyguardLocked == true
}

internal fun observeDeviceVisibility(context: Context): DeviceVisibility =
    DeviceVisibility(
        interactive = runCatching { context.getSystemService(PowerManager::class.java)?.isInteractive }.getOrNull(),
        keyguardLocked = runCatching { context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked }.getOrNull(),
    )
