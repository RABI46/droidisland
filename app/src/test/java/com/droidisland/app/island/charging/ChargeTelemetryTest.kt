package com.droidisland.app.island.charging

import org.junit.Assert.*
import org.junit.Test

class ChargeTelemetryTest {
    private val minute = 60_000L

    private fun sample(
        previous: ChargeTelemetry?,
        percent: Int?,
        minutes: Int,
        charging: Boolean = true,
        plugged: Boolean = true,
        systemRemainingMs: Long? = null,
        tempTenths: Int? = 300,
    ) = updateChargeTelemetry(previous, plugged, charging, percent, tempTenths, systemRemainingMs, minutes * minute)

    @Test fun missingOrInvalidValuesAreNotInvented() {
        val session = sample(null, null, 0, tempTenths = null)!!
        assertNull(session.percent)
        assertNull(session.temperatureC)
        assertNull(session.estimate)
        assertTrue(session.points.isEmpty())
        assertNull(batteryPercentage(101, 100))
        assertNull(batteryPercentage(-1, 100))
        assertNull(batteryPercentage(10, 0))
        assertNull(batteryTemperature(901))
    }

    @Test fun realTemperatureAndPercentageAreDecoded() {
        assertEquals(42, batteryPercentage(84, 200))
        assertEquals(32.7, batteryTemperature(327)!!, 0.001)
        assertEquals(-2.0, batteryTemperature(-20)!!, 0.001)
    }

    @Test fun systemEstimateWinsOverLocallyObservedRise() {
        var session = sample(null, 50, 0)
        session = sample(session, 51, 2)
        session = sample(session, 53, 6, systemRemainingMs = 42 * minute)
        assertEquals(ChargeEstimate(42, ChargeEstimateSource.SYSTEM), session!!.estimate)
    }

    @Test fun localEstimateRequiresTimeAndMultipleRisingObservations() {
        var session = sample(null, 50, 0)
        session = sample(session, 51, 2)
        assertNull(session!!.estimate)
        session = sample(session, 53, 6)
        assertEquals(ChargeEstimate(94, ChargeEstimateSource.OBSERVED), session!!.estimate)
    }

    @Test fun stallOrDischargeInvalidatesLocalEstimate() {
        var session = sample(null, 50, 0)
        session = sample(session, 51, 2)
        session = sample(session, 53, 6)
        assertNotNull(session!!.estimate)
        session = sample(session, 53, 12)
        assertNull(session!!.estimate)
        session = sample(session, 52, 13)
        assertNull(session!!.estimate)
    }

    @Test fun unplugResetsSessionAndReconnectStartsFresh() {
        var session = sample(null, 40, 0)
        session = sample(session, 42, 4)
        assertNull(sample(session, 42, 5, plugged = false, charging = false))
        val next = sample(null, 60, 6)!!
        assertEquals(listOf(ChargePoint(6 * minute, 60)), next.points)
        assertEquals(6 * minute, next.observedSinceMs)
    }

    @Test fun pausedOrFullChargeHasNoEta() {
        val paused = sample(null, 80, 0, charging = false, systemRemainingMs = 30 * minute)!!
        assertNull(paused.estimate)
        assertFalse(paused.charging)
        val full = sample(null, 100, 1, systemRemainingMs = 30 * minute)!!
        assertNull(full.estimate)
    }

    @Test fun bogusOsEstimatesFallBackOnlyToSupportedHistory() {
        assertNull(sample(null, 20, 0, systemRemainingMs = -1)!!.estimate)
        assertNull(sample(null, 20, 0, systemRemainingMs = 25 * 60 * minute)!!.estimate)
    }

    @Test fun historyIsBoundedAndUsesActualObservationTimes() {
        var session: ChargeTelemetry? = null
        repeat(300) { i -> session = sample(session, 40 + i % 30, i) }
        assertTrue(session!!.points.size <= 120)
        assertEquals(299 * minute, session!!.points.last().elapsedMs)
    }

    @Test fun staleEstimateIsNotReusedWithoutNewObservations() {
        val session = sample(null, 50, 0, systemRemainingMs = 30 * minute)!!
        assertNotNull(session.estimateAt(4 * minute))
        assertNull(session.estimateAt(6 * minute))
    }

    @Test fun resumedChargeDoesNotReusePrePauseRate() {
        var session = sample(null, 50, 0)
        session = sample(session, 51, 2)
        session = sample(session, 53, 6)
        assertNotNull(session!!.estimate)
        session = sample(session, 53, 7, charging = false)
        session = sample(session, 54, 8)
        assertNull(session!!.estimate)
    }

    @Test fun androidCurrentAndVoltageMustBothBeMeasuredWhileCharging() {
        assertEquals(12.0, measuredBatteryWatts(3_000_000, 4_000)!!, 0.01)
        assertNull(measuredBatteryWatts(Int.MIN_VALUE, 4_000))
        assertNull(measuredBatteryWatts(-3_000_000, 4_000))
        assertNull(measuredBatteryWatts(3_000_000, null))
        assertNull(measuredBatteryWatts(3_000_000, 0))
    }
}
