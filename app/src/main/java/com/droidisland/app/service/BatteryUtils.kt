package com.droidisland.app.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import androidx.annotation.StringRes
import com.droidisland.app.R
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

object BatteryUtils {
    private const val TAG = "BatteryUtils"

    private val SYSFS_CURRENT_PATHS =
        listOf(
            "/sys/class/power_supply/battery/current_now",
            "/sys/class/power_supply/usb/current_now",
            "/sys/class/power_supply/main/current_now",
            "/sys/class/power_supply/bms/current_now",
            "/sys/class/power_supply/ac/current_now",
        )

    private val SYSFS_VOLTAGE_PATHS =
        listOf(
            "/sys/class/power_supply/battery/voltage_now",
            "/sys/class/power_supply/usb/voltage_now",
            "/sys/class/power_supply/main/voltage_now",
            "/sys/class/power_supply/bms/voltage_now",
        )

    /** Returns measured battery-side watts, never a guessed charger rating. */
    fun getChargingWattage(
        context: Context,
        batteryIntent: Intent? = null,
    ): Double? {
        return try {
            val intent = batteryIntent ?: getBatteryIntent(context) ?: return null
            if (intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1) != BatteryManager.BATTERY_STATUS_CHARGING) {
                return null
            }
            val bm = context.getSystemService(BatteryManager::class.java) ?: return null
            val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            val current = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            val measuredCurrent =
                if (current == Int.MIN_VALUE) {
                    bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
                } else {
                    current
                }
            com.droidisland.app.island.charging
                .measuredBatteryWatts(measuredCurrent, voltage)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get charging wattage", e)
            null
        }
    }

    private fun readSysfsCurrentAmps(): Double? {
        for (path in SYSFS_CURRENT_PATHS) {
            try {
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    val text = file.readText().trim()
                    val value = text.toLongOrNull() ?: continue
                    val absVal = abs(value)
                    if (absVal > 0) {
                        val amps =
                            when {
                                absVal > 15_000L -> absVal / 1_000_000.0
                                absVal in 50L..15_000L -> absVal / 1_000.0
                                else -> null
                            }
                        if (amps != null && amps in 0.1..40.0) {
                            return amps
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun readSysfsVoltageVolts(): Double? {
        for (path in SYSFS_VOLTAGE_PATHS) {
            try {
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    val text = file.readText().trim()
                    val value = text.toIntOrNull() ?: continue
                    val volts = normalizeVoltageVolts(value)
                    if (volts != null && volts in 3.0..25.0) {
                        return volts
                    }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun getBatteryIntent(context: Context): Intent? =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                    Context.RECEIVER_NOT_EXPORTED,
                )
            } else {
                context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                )
            }
        } catch (_: Exception) {
            try {
                context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                )
            } catch (_: Exception) {
                null
            }
        }

    private fun normalizeCurrentAmps(rawCurrent: Int): Double? {
        if (rawCurrent <= 0 || rawCurrent == Int.MIN_VALUE) return null
        return when {
            rawCurrent > 15_000 -> rawCurrent / 1_000_000.0

            // Microamperes (uA) -> Amps
            rawCurrent in 50..15_000 -> rawCurrent / 1_000.0

            // Milliamperes (mA) -> Amps
            else -> null
        }
    }

    private fun normalizeVoltageVolts(rawVoltage: Int): Double? {
        if (rawVoltage <= 0 || rawVoltage == Int.MIN_VALUE) return null
        return when {
            rawVoltage > 100_000 -> rawVoltage / 1_000_000.0

            // Microvolts (uV) -> Volts
            rawVoltage in 1_000..100_000 -> rawVoltage / 1_000.0

            // Millivolts (mV) -> Volts
            rawVoltage in 3..25 -> rawVoltage.toDouble()

            // Direct Volts
            else -> null
        }
    }

    data class DetailedBatteryInfo(
        val levelPercent: Int? = null,
        @StringRes val statusRes: Int? = null,
        val hasChargingOrPluggedStatus: Boolean = false,
        @StringRes val pluggedRes: Int? = null,
        val wattage: Double? = null,
        val currentMa: Int? = null,
        val voltageVolts: Double? = null,
        val temperatureC: Double? = null,
        @StringRes val healthRes: Int? = null,
        val technology: String? = null,
        val chargeCounterMah: Int? = null,
        val designCapacityMah: Int? = null,
        val cycleCount: Int? = null,
    )

    fun getDetailedBatteryInfo(context: Context): DetailedBatteryInfo {
        val intent = getBatteryIntent(context)
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val levelPct = com.droidisland.app.island.charging.batteryPercentage(level, scale)

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val hasChargingOrPluggedStatus =
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged > 0

        val statusRes =
            when (status) {
                BatteryManager.BATTERY_STATUS_CHARGING -> R.string.battery_status_charging
                BatteryManager.BATTERY_STATUS_FULL -> R.string.battery_status_full
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.battery_status_not_charging
                BatteryManager.BATTERY_STATUS_DISCHARGING -> R.string.battery_status_discharging
                else -> null
            }

        val pluggedRes =
            when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> R.string.battery_plugged_ac
                BatteryManager.BATTERY_PLUGGED_USB -> R.string.battery_plugged_usb
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> R.string.battery_plugged_wireless
                BatteryManager.BATTERY_PLUGGED_DOCK -> R.string.battery_plugged_dock
                0 -> R.string.battery_plugged_battery
                else -> null
            }

        val rawTemp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC =
            com.droidisland.app.island.charging
                .batteryTemperature(rawTemp)

        val rawVoltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val volts = normalizeVoltageVolts(rawVoltage) ?: readSysfsVoltageVolts()

        var currentMa: Int? = null
        if (bm != null) {
            var rawCurrent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (rawCurrent == 0 || rawCurrent == Int.MIN_VALUE || abs(rawCurrent) < 10) {
                rawCurrent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            }
            val amps = normalizeCurrentAmps(abs(rawCurrent)) ?: readSysfsCurrentAmps()
            if (amps != null) {
                currentMa = (amps * 1000.0).roundToInt()
            }
        }

        val watts =
            if (hasChargingOrPluggedStatus) {
                getChargingWattage(context, intent)
            } else if (currentMa != null && volts != null) {
                val w = (currentMa / 1000.0) * volts
                if (w in 0.2..60.0) (w * 10.0).roundToInt() / 10.0 else null
            } else {
                null
            }

        val healthInt =
            intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
                ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val healthRes =
            when (healthInt) {
                BatteryManager.BATTERY_HEALTH_GOOD -> R.string.battery_health_good
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> R.string.battery_health_overheat
                BatteryManager.BATTERY_HEALTH_DEAD -> R.string.battery_health_dead
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> R.string.battery_health_over_voltage
                BatteryManager.BATTERY_HEALTH_COLD -> R.string.battery_health_cold
                else -> null
            }

        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() }

        val chargeCounterUah = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: -1
        val chargeCounterMah = if (chargeCounterUah > 10_000) (chargeCounterUah / 1000.0).roundToInt() else null

        val designMah = readDesignCapacityMah(context)
        val cycles =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val c = intent?.getIntExtra("android.os.extra.CYCLE_COUNT", -1) ?: -1
                if (c >= 0) c else readSysfsCycleCount()
            } else {
                readSysfsCycleCount()
            }

        return DetailedBatteryInfo(
            levelPercent = levelPct,
            statusRes = statusRes,
            hasChargingOrPluggedStatus = hasChargingOrPluggedStatus,
            pluggedRes = pluggedRes,
            wattage = watts,
            currentMa = currentMa,
            voltageVolts = volts,
            temperatureC = tempC,
            healthRes = healthRes,
            technology = tech,
            chargeCounterMah = chargeCounterMah,
            designCapacityMah = designMah,
            cycleCount = cycles,
        )
    }

    private fun readDesignCapacityMah(context: Context): Int? {
        val sysPaths =
            listOf(
                "/sys/class/power_supply/battery/charge_full_design",
                "/sys/class/power_supply/battery/charge_full",
                "/sys/class/power_supply/bms/charge_full_design",
            )
        for (p in sysPaths) {
            runCatching {
                val f = File(p)
                if (f.exists() && f.canRead()) {
                    val v = f.readText().trim().toLongOrNull() ?: return@runCatching
                    val mah = if (v > 100_000L) (v / 1000L).toInt() else v.toInt()
                    if (mah in 1000..25000) return mah
                }
            }
        }
        return runCatching {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val powerProfile = powerProfileClass.getConstructor(Context::class.java).newInstance(context)
            val cap = powerProfileClass.getMethod("getBatteryCapacity").invoke(powerProfile) as? Double
            cap?.roundToInt()?.takeIf { it in 1000..25000 }
        }.getOrNull()
    }

    private fun readSysfsCycleCount(): Int? {
        val paths =
            listOf(
                "/sys/class/power_supply/battery/cycle_count",
                "/sys/class/power_supply/bms/cycle_count",
            )
        for (p in paths) {
            runCatching {
                val f = File(p)
                if (f.exists() && f.canRead()) {
                    val v = f.readText().trim().toIntOrNull()
                    if (v != null && v >= 0) return v
                }
            }
        }
        return null
    }
}
