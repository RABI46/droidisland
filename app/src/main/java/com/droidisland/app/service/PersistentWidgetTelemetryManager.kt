package com.droidisland.app.service

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.view.Choreographer
import android.view.WindowManager
import com.droidisland.app.R
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.model.FpsInfo
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.NetworkSpeedInfo
import com.droidisland.app.model.RamInfo
import com.droidisland.app.model.WeatherInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

class PersistentWidgetTelemetryManager(
    private val context: Context,
) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var networkJob: Job? = null
    private var weatherJob: Job? = null
    private var ramJob: Job? = null
    private var weatherLocation: String? = null
    private val weatherCache = WeatherCache(context)
    private var settings = IslandSettings()
    private var interactive = context.getSystemService(PowerManager::class.java)?.isInteractive == true
    private var isFpsRunning = false

    private var prevRxBytes = -1L
    private var prevTxBytes = -1L
    private var totalSessionBytes = 0L

    // Alarm
    private var alarmRefreshJob: Job? = null
    private var isAlarmMonitoring = false

    private val alarmReceiver =
        object : android.content.BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: android.content.Intent?,
            ) {
                checkNextAlarm()
            }
        }

    // FPS Tracking via Choreographer
    private var frameCount = 0
    private var lastFpsTimestampNs = 0L
    private var maxDisplayHz = 60

    private val frameCallback =
        object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isFpsRunning) return
                frameCount++
                if (lastFpsTimestampNs == 0L) {
                    lastFpsTimestampNs = frameTimeNanos
                } else {
                    val deltaNs = frameTimeNanos - lastFpsTimestampNs
                    if (deltaNs >= 1_000_000_000L) { // 1 second interval
                        val elapsedSeconds = deltaNs.toDouble() / 1_000_000_000.0
                        val measuredFps = (frameCount / elapsedSeconds).roundToInt().coerceIn(10, 240)
                        val frameTime = if (measuredFps > 0) (1000f / measuredFps) else 16.6f
                        val isSmooth = measuredFps >= (maxDisplayHz * 0.85f).roundToInt()

                        IslandStateManager.updateFps(
                            FpsInfo(
                                fps = measuredFps,
                                refreshRateHz = maxDisplayHz,
                                frameTimeMs = frameTime,
                                isSmooth = isSmooth,
                            ),
                        )
                        frameCount = 0
                        lastFpsTimestampNs = frameTimeNanos
                    }
                }
                if (isFpsRunning) {
                    Choreographer.getInstance().postFrameCallback(this)
                }
            }
        }

    private var ownedRefreshWeather: (() -> Unit)? = null
    private var ownedResetNetworkSession: (() -> Unit)? = null
    private var ownedRecalibrateFps: (() -> Unit)? = null

    fun start(settings: IslandSettings? = null) {
        val refreshWeather: () -> Unit = {
            weatherLocation?.let { startWeatherMonitoring(it) }
        }
        val resetNetworkSession: () -> Unit = {
            totalSessionBytes = 0L
            prevRxBytes = TrafficStats.getTotalRxBytes()
            prevTxBytes = TrafficStats.getTotalTxBytes()
            val cur = IslandStateManager.networkSpeedInfo.value
            IslandStateManager.updateNetworkSpeed(
                cur.copy(
                    sessionTotalMb = 0L,
                ),
            )
        }
        val recalibrateFps: () -> Unit = {
            resolveDisplayHz()
            frameCount = 0
            lastFpsTimestampNs = 0L
            IslandStateManager.updateFps(
                FpsInfo(
                    fps = maxDisplayHz,
                    refreshRateHz = maxDisplayHz,
                    frameTimeMs = 1000f / maxDisplayHz.coerceAtLeast(60),
                    isSmooth = true,
                ),
            )
        }
        ownedRefreshWeather = refreshWeather
        ownedResetNetworkSession = resetNetworkSession
        ownedRecalibrateFps = recalibrateFps
        IslandStateManager.onRefreshWeather = refreshWeather
        IslandStateManager.onResetNetworkSession = resetNetworkSession
        IslandStateManager.onRecalibrateFps = recalibrateFps
        if (settings != null) {
            updateSettings(settings)
        }
    }

    fun onScreenInteractiveChanged(value: Boolean) {
        interactive = value
        updateSettings(settings)
    }

    fun updateSettings(settings: IslandSettings) {
        this.settings = settings
        if (settings.showFps) {
            if (!isFpsRunning) {
                resolveDisplayHz()
                startFpsMonitoring()
            }
        } else {
            if (isFpsRunning) {
                stopFpsMonitoring()
            }
        }

        if (interactive && settings.isEnabled && settings.showRam) {
            if (ramJob == null) {
                startRamMonitoring()
            }
        } else {
            ramJob?.cancel()
            ramJob = null
            IslandStateManager.updateRam(RamInfo())
        }

        if (interactive && settings.isEnabled && settings.showNetworkSpeed) {
            if (networkJob == null) {
                startNetworkSpeedMonitoring()
            }
        } else {
            networkJob?.cancel()
            networkJob = null
            IslandStateManager.updateNetworkSpeed(NetworkSpeedInfo(sessionTotalMb = totalSessionBytes / (1024 * 1024)))
        }

        val location =
            if (settings.showWeather && settings.isEnabled) {
                settings.weatherCity
                    .trim()
                    .takeIf { it.isNotEmpty() }
                    ?.let { "city:$it" }
                    ?: "zone:${TimeZone.getDefault().id}"
            } else {
                null
            }
        if (location != weatherLocation) {
            weatherLocation = location
            weatherJob?.cancel()
            IslandStateManager.updateWeather(WeatherInfo())
            if (location != null) startWeatherMonitoring(location)
        }

        if (settings.showAlarm) {
            startAlarmMonitoring()
        } else {
            stopAlarmMonitoring()
        }
    }

    fun stop() {
        stopFpsMonitoring()
        stopAlarmMonitoring()
        networkJob?.cancel()
        weatherJob?.cancel()
        ramJob?.cancel()
        if (IslandStateManager.onRefreshWeather === ownedRefreshWeather) IslandStateManager.onRefreshWeather = null
        if (IslandStateManager.onResetNetworkSession === ownedResetNetworkSession) IslandStateManager.onResetNetworkSession = null
        if (IslandStateManager.onRecalibrateFps === ownedRecalibrateFps) IslandStateManager.onRecalibrateFps = null
        ownedRefreshWeather = null
        ownedResetNetworkSession = null
        ownedRecalibrateFps = null
        scope.cancel()
    }

    private fun startRamMonitoring() {
        ramJob?.cancel()
        ramJob =
            scope.launch(Dispatchers.IO) {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val memInfo = ActivityManager.MemoryInfo()
                while (isActive) {
                    if (am != null) {
                        am.getMemoryInfo(memInfo)
                        val totalGb = (memInfo.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
                        val availGb = (memInfo.availMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
                        val usedGb = (totalGb - availGb).coerceAtLeast(0f)
                        val usedPct =
                            if (memInfo.totalMem > 0L) {
                                (((memInfo.totalMem - memInfo.availMem).toDouble() / memInfo.totalMem.toDouble()) * 100.0)
                                    .roundToInt()
                                    .coerceIn(0, 100)
                            } else {
                                0
                            }
                        val info =
                            RamInfo(
                                usedGb = usedGb,
                                totalGb = totalGb,
                                usedPercent = usedPct,
                                availableGb = availGb,
                            )
                        withContext(Dispatchers.Main) {
                            IslandStateManager.updateRam(info)
                        }
                    }
                    delay(2000L)
                }
            }
    }

    private fun resolveDisplayHz() {
        runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val rate =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.display?.refreshRate ?: 60f
                } else {
                    @Suppress("DEPRECATION")
                    wm?.defaultDisplay?.refreshRate ?: 60f
                }
            maxDisplayHz = rate.roundToInt().coerceIn(60, 240)
        }.onFailure {
            maxDisplayHz = 60
        }
    }

    fun startFpsMonitoring() {
        if (isFpsRunning) return
        isFpsRunning = true
        frameCount = 0
        lastFpsTimestampNs = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stopFpsMonitoring() {
        isFpsRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    private fun startNetworkSpeedMonitoring() {
        networkJob?.cancel()
        networkJob =
            scope.launch(Dispatchers.IO) {
                prevRxBytes = TrafficStats.getTotalRxBytes()
                prevTxBytes = TrafficStats.getTotalTxBytes()

                var lastSample = SystemClock.elapsedRealtime()
                while (isActive) {
                    delay(1000L)
                    val now = SystemClock.elapsedRealtime()
                    val elapsed = (now - lastSample).coerceAtLeast(1L)
                    lastSample = now

                    val currentRx = TrafficStats.getTotalRxBytes()
                    val currentTx = TrafficStats.getTotalTxBytes()

                    if (prevRxBytes >= 0 && prevTxBytes >= 0 && currentRx >= prevRxBytes && currentTx >= prevTxBytes) {
                        val deltaRx = currentRx - prevRxBytes
                        val deltaTx = currentTx - prevTxBytes
                        totalSessionBytes += deltaRx + deltaTx

                        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                        val activeNet = cm?.activeNetwork
                        val caps = cm?.getNetworkCapabilities(activeNet)
                        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                        val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

                        val rxPerSecond = deltaRx * 1000 / elapsed
                        val txPerSecond = deltaTx * 1000 / elapsed
                        val networkLabel =
                            when {
                                isWifi -> "Wi-Fi"
                                isCellular -> context.getString(R.string.network_mobile)
                                else -> context.getString(R.string.network_generic)
                            }

                        val info =
                            NetworkSpeedInfo(
                                downloadSpeedFormatted = formatBytesPerSec(rxPerSecond),
                                uploadSpeedFormatted = formatBytesPerSec(txPerSecond),
                                downloadBytesPerSec = rxPerSecond,
                                uploadBytesPerSec = txPerSecond,
                                isWifi = isWifi,
                                networkLabel = networkLabel,
                                sessionTotalMb = totalSessionBytes / (1024 * 1024),
                            )

                        withContext(Dispatchers.Main) {
                            IslandStateManager.updateNetworkSpeed(info)
                        }
                    }

                    prevRxBytes = currentRx
                    prevTxBytes = currentTx
                }
            }
    }

    private fun formatBytesPerSec(bytes: Long): String =
        when {
            bytes >= 1024 * 1024 * 10 -> String.format(Locale.US, "%.1f MB/s", bytes.toDouble() / (1024 * 1024))
            bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB/s", bytes.toDouble() / (1024 * 1024))
            bytes >= 1024 -> "${bytes / 1024} KB/s"
            else -> "$bytes B/s"
        }

    private fun startWeatherMonitoring(location: String) {
        weatherJob?.cancel()
        weatherJob =
            scope.launch {
                val cached = withContext(Dispatchers.IO) { weatherCache.read(location) }
                if (cached != null && IslandStateManager.weatherInfo.value.temperatureC == null) {
                    IslandStateManager.updateWeather(cached)
                }
                while (isActive) {
                    val fresh =
                        withContext(Dispatchers.IO) {
                            try {
                                fetchWeather(location)
                            } catch (_: java.io.IOException) {
                                null
                            } catch (_: org.json.JSONException) {
                                null
                            }
                        }
                    if (fresh == null) {
                        IslandStateManager.updateWeather(IslandStateManager.weatherInfo.value.copy(cached = true))
                    } else {
                        IslandStateManager.updateWeather(fresh)
                        withContext(Dispatchers.IO) { weatherCache.save(location, fresh) }
                    }
                    delay(20 * 60 * 1000L)
                }
            }
    }

    private fun requestJson(endpoint: String): JSONObject {
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 5000
            connection.readTimeout = 6000
            connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchWeather(location: String): WeatherInfo? {
        val (lat, lon, city) =
            if (location.startsWith("city:")) {
                val name = java.net.URLEncoder.encode(location.removePrefix("city:"), "UTF-8")
                val result =
                    requestJson("https://geocoding-api.open-meteo.com/v1/search?name=$name&count=1&format=json")
                        .optJSONArray("results")
                        ?.optJSONObject(0) ?: return null
                val label = listOf(result.getString("name"), result.optString("country_code")).filter(String::isNotBlank)
                Triple(result.getDouble("latitude"), result.getDouble("longitude"), label.joinToString(", "))
            } else {
                approximateCoordsForTimeZone(location.removePrefix("zone:")) ?: return null
            }
        val report =
            requestJson(
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timeformat=unixtime",
            ).getJSONObject("current")
        val temperature = report.getDouble("temperature_2m")
        val time = report.getLong("time")
        if (!temperature.isFinite() || time <= 0L) return null
        return WeatherInfo(temperature.roundToInt(), mapWeatherCodeToCondition(report.optInt("weather_code", -1)), city, time * 1000)
    }

    private fun mapWeatherCodeToCondition(code: Int): String =
        when (code) {
            0 -> "Clear"
            1 -> "Mainly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Foggy"
            51, 53, 55 -> "Drizzle"
            61, 63, 65 -> "Rainy"
            71, 73, 75 -> "Snowy"
            80, 81, 82 -> "Showers"
            95, 96, 99 -> "Thunderstorm"
            else -> ""
        }

    private fun startAlarmMonitoring() {
        if (isAlarmMonitoring) return
        isAlarmMonitoring = true
        runCatching {
            val filter = android.content.IntentFilter(android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(alarmReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(alarmReceiver, filter)
            }
        }
        startAlarmRefreshLoop()
    }

    private fun stopAlarmMonitoring() {
        if (!isAlarmMonitoring) return
        isAlarmMonitoring = false
        runCatching { context.unregisterReceiver(alarmReceiver) }
        alarmRefreshJob?.cancel()
        alarmRefreshJob = null
        IslandStateManager.updateAlarm(null)
    }

    private fun checkNextAlarm() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
        val nextAlarm = am?.nextAlarmClock
        if (nextAlarm == null) {
            IslandStateManager.updateAlarm(null)
            return
        }

        val showIntent = nextAlarm.showIntent
        val creator = showIntent?.creatorPackage
        val hasAlarmScreen =
            creator?.let { pkg ->
                runCatching {
                    val intent =
                        android.content
                            .Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
                            .setPackage(pkg)
                    context.packageManager.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY) != null
                }.getOrDefault(false)
            } ?: false
        if (!com.droidisland.app.island
                .isClockAlarmSource(creator, hasAlarmScreen)
        ) {
            IslandStateManager.updateAlarm(null)
            return
        }

        val now = System.currentTimeMillis()
        val triggerTime = nextAlarm.triggerTime
        val minutesLeft =
            com.droidisland.app.island.clock
                .alarmCountdownMinutes(triggerTime, now)
        // User requirement: Trigger ONLY when within the next 12 hours
        if (minutesLeft != null) {
            val formatted =
                android.text.format.DateFormat
                    .getTimeFormat(context)
                    .format(java.util.Date(triggerTime))
            IslandStateManager.updateAlarm(
                IslandStateManager.AlarmInfo(
                    triggerTimeMs = triggerTime,
                    formattedTime = formatted,
                    remainingMinutes = minutesLeft,
                    showIntent = showIntent,
                ),
            )
        } else {
            IslandStateManager.updateAlarm(null)
        }
    }

    private fun startAlarmRefreshLoop() {
        alarmRefreshJob?.cancel()
        alarmRefreshJob =
            scope.launch(Dispatchers.Main) {
                while (isActive) {
                    checkNextAlarm()
                    delay(30_000L)
                }
            }
    }
}

internal fun approximateCoordsForTimeZone(tzId: String): Triple<Double, Double, String>? {
    val lower = tzId.lowercase(Locale.ROOT)
    return when {
        lower.contains("athens") || lower.contains("greece") -> Triple(37.98, 23.72, "Athens")
        lower.contains("london") -> Triple(51.50, -0.12, "London")
        lower.contains("paris") -> Triple(48.85, 2.35, "Paris")
        lower.contains("berlin") -> Triple(52.52, 13.40, "Berlin")
        lower.contains("new_york") -> Triple(40.71, -74.00, "New York")
        lower.contains("los_angeles") -> Triple(34.05, -118.24, "Los Angeles")
        lower.contains("chicago") -> Triple(41.87, -87.62, "Chicago")
        lower.contains("tokyo") -> Triple(35.67, 139.65, "Tokyo")
        lower.contains("sydney") -> Triple(-33.86, 151.20, "Sydney")
        lower.contains("rome") -> Triple(41.90, 12.49, "Rome")
        lower.contains("madrid") -> Triple(40.41, -3.70, "Madrid")
        lower.contains("toronto") -> Triple(43.65, -79.38, "Toronto")
        else -> null
    }
}
