package com.droidisland.app.service

import org.junit.Assert.*
import org.junit.Test

class BatteryDetailContractTest {
    @Test fun unspecifiedTelemetryHasNoPlausibleMeasurementDefaults() {
        val info = BatteryUtils.DetailedBatteryInfo()
        assertNull(info.levelPercent)
        assertNull(info.statusRes)
        assertNull(info.pluggedRes)
        assertNull(info.healthRes)
        assertNull(info.technology)
        assertFalse(info.hasChargingOrPluggedStatus)
    }
}
