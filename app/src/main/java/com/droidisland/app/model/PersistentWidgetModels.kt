package com.droidisland.app.model

data class FpsInfo(
    val fps: Int = 60,
    val refreshRateHz: Int = 120,
    val frameTimeMs: Float = 16.6f,
    val isSmooth: Boolean = true,
)

data class WeatherInfo(
    val temperatureC: Int? = null,
    val condition: String = "",
    val cityName: String = "",
    val observedAtMillis: Long = 0L,
    val cached: Boolean = false,
)

data class NetworkSpeedInfo(
    val downloadSpeedFormatted: String = "0 KB/s",
    val uploadSpeedFormatted: String = "0 KB/s",
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val isWifi: Boolean = false,
    val networkLabel: String = "",
    val sessionTotalMb: Long = 0L,
)

data class RamInfo(
    val usedGb: Float = 0f,
    val totalGb: Float = 0f,
    val usedPercent: Int = 0,
    val availableGb: Float = 0f,
)
