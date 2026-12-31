package com.droidisland.app.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.droidisland.app.island.IslandStateManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TelemetryCallbackOwnershipTest {
    @Test
    fun stoppingOldManagerCannotClearReplacementCallbacks() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val oldRefresh = IslandStateManager.onRefreshWeather
            val oldReset = IslandStateManager.onResetNetworkSession
            val oldRecalibrate = IslandStateManager.onRecalibrateFps
            val first = PersistentWidgetTelemetryManager(instrumentation.targetContext)
            val replacement = PersistentWidgetTelemetryManager(instrumentation.targetContext)
            try {
                // No telemetry monitoring starts without settings, nor are any callbacks invoked.
                first.start()
                val original = IslandStateManager.onRefreshWeather
                replacement.start()
                val refresh = IslandStateManager.onRefreshWeather
                val reset = IslandStateManager.onResetNetworkSession
                val recalibrate = IslandStateManager.onRecalibrateFps
                assertNotNull(refresh)
                assertNotNull(reset)
                assertNotNull(recalibrate)
                assertNotSame(original, refresh)
                first.stop()
                assertSame(refresh, IslandStateManager.onRefreshWeather)
                assertSame(reset, IslandStateManager.onResetNetworkSession)
                assertSame(recalibrate, IslandStateManager.onRecalibrateFps)
                replacement.stop()
                assertNull(IslandStateManager.onRefreshWeather)
                assertNull(IslandStateManager.onResetNetworkSession)
                assertNull(IslandStateManager.onRecalibrateFps)
            } finally {
                first.stop()
                replacement.stop()
                IslandStateManager.onRefreshWeather = oldRefresh
                IslandStateManager.onResetNetworkSession = oldReset
                IslandStateManager.onRecalibrateFps = oldRecalibrate
            }
        }
    }
}
