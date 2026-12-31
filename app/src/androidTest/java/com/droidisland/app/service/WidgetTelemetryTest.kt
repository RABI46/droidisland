package com.droidisland.app.service

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.NetworkSpeedInfo
import com.droidisland.app.model.RamInfo
import com.droidisland.app.model.WeatherInfo
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class WidgetTelemetryTest {
    @get:Rule val folder = TemporaryFolder()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context =
        object : ContextWrapper(instrumentation.targetContext) {
            override fun getNoBackupFilesDir(): File = folder.root
        }

    @Test fun missingReportDoesNotInventTemperatureOrSwitchCities() {
        val forecast = WeatherInfo(7, "Rainy", "Paris", 1_798_900_000_000L)
        val cache = WeatherCache(context)
        assertNull((cache.read("city:Paris") ?: WeatherInfo()).temperatureC)
        cache.save("city:Paris", forecast)
        cache.save("city:Paris", WeatherInfo())
        assertNull(cache.read("city:Madrid"))
        assertEquals(forecast.copy(cached = true), WeatherCache(context).read("city:Paris"))
    }

    @Test fun screenOffClearsStaleRatesBeforeTheNextSample() {
        instrumentation.runOnMainSync {
            val monitor = PersistentWidgetTelemetryManager(context)
            val enabled = IslandSettings(showRam = true, showNetworkSpeed = true, showAlarm = false)
            try {
                monitor.start(enabled)
                monitor.onScreenInteractiveChanged(true)
                IslandStateManager.updateNetworkSpeed(NetworkSpeedInfo(downloadBytesPerSec = 5678L))
                IslandStateManager.updateRam(RamInfo(usedPercent = 81))
                monitor.onScreenInteractiveChanged(false)
                monitor.updateSettings(enabled)
                assertEquals(0L, IslandStateManager.networkSpeedInfo.value.downloadBytesPerSec)
                assertEquals(0, IslandStateManager.ramInfo.value.usedPercent)
                monitor.onScreenInteractiveChanged(true)
                assertEquals(0L, IslandStateManager.networkSpeedInfo.value.downloadBytesPerSec)
            } finally {
                monitor.stop()
                IslandStateManager.updateRam(RamInfo())
                IslandStateManager.updateNetworkSpeed(NetworkSpeedInfo())
            }
        }
    }
}
