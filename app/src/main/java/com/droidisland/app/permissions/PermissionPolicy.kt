package com.droidisland.app.permissions

internal fun notificationPostingAllowed(
    runtimeGranted: Boolean,
    appEnabled: Boolean,
    channelBlocked: Boolean,
): Boolean = runtimeGranted && appEnabled && !channelBlocked

/** The CONNECT grant is already normalized by PermissionHelper for Android versions below 31. */
internal fun bluetoothDirectToggleAllowed(
    sdk: Int,
    connectGranted: Boolean,
): Boolean = sdk < 33 && connectGranted
