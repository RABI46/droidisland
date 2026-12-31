package com.droidisland.app.island.charging

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.SystemClock
import com.droidisland.app.service.BatteryUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Maintains a local, in-memory history of the current plug-in session. No alarm or polling. */
internal object IslandChargeTelemetry {
    private val _state = MutableStateFlow<ChargeTelemetry?>(null)
    val state = _state.asStateFlow()

    fun observe(
        context: Context,
        batteryIntent: Intent?,
    ) {
        if (batteryIntent == null) return
        val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val pluggedSource = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING
        val plugged =
            pluggedSource > 0 ||
                (pluggedSource < 0 && (charging || status == BatteryManager.BATTERY_STATUS_FULL))
        if (!plugged) {
            disconnect()
            return
        }
        val percent =
            batteryPercentage(
                batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
            )
        val temperature =
            batteryIntent
                .getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                .takeUnless { it == Int.MIN_VALUE }
        val osEta =
            if (charging && percent != null && percent < 100) {
                runCatching { context.getSystemService(BatteryManager::class.java)?.computeChargeTimeRemaining() }
                    .getOrNull()
            } else {
                null
            }
        val watts = if (charging) BatteryUtils.getChargingWattage(context, batteryIntent) else null
        val now = SystemClock.elapsedRealtime()
        _state.update { updateChargeTelemetry(it, plugged, charging, percent, temperature, osEta, now, watts) }
    }

    fun disconnect() {
        _state.value = null
    }
}
