package com.droidisland.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import com.droidisland.app.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val pending = goAsync()
            val repository = SettingsRepository(context.applicationContext)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = repository.settingsFlow.first()
                    if (settings.isEnabled && settings.restartOnBoot && Settings.canDrawOverlays(context)) {
                        IslandOverlayService.start(context)
                    }
                } catch (e: IOException) {
                    Log.w("BootReceiver", "Settings unavailable; island not started", e)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
