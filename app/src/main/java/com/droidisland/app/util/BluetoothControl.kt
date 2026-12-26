package com.droidisland.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Returns the requested state only after the platform accepts the action; null opens Settings. */
internal object BluetoothControl {
    internal fun mayToggleDirectly(sdk: Int, granted: Boolean): Boolean =
        sdk < 33 && (sdk < 31 || granted)

    @SuppressLint("MissingPermission") // Explicit API/permission gate; platform exceptions are handled.
    @Suppress("DEPRECATION")
    fun trySet(context: Context, target: Boolean?): Boolean? {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        if (!mayToggleDirectly(Build.VERSION.SDK_INT, granted)) return null
        return runCatching {
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return@runCatching null
            val current = adapter.isEnabled
            val desired = target ?: !current
            if (current == desired) desired
            else if (if (desired) adapter.enable() else adapter.disable()) desired else null
        }.getOrNull()
    }
}
