package com.droidisland.app.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import com.droidisland.app.permissions.PermissionHelper

/** Returns the requested state only after the platform accepts the action; null opens Settings. */
internal object BluetoothControl {
    @SuppressLint("MissingPermission") // Explicit API/permission gate; platform exceptions are handled.
    @Suppress("DEPRECATION")
    fun trySet(context: Context, target: Boolean?): Boolean? {
        if (!PermissionHelper.canToggleBluetoothDirectly(context)) return null
        return runCatching {
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return@runCatching null
            val current = adapter.isEnabled
            val desired = target ?: !current
            if (current == desired) {
                desired
            } else if (if (desired) adapter.enable() else adapter.disable()) {
                desired
            } else {
                null
            }
        }.getOrNull()
    }
}
