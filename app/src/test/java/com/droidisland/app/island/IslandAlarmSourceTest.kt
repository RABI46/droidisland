package com.droidisland.app.island

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandAlarmSourceTest {
    @Test fun scheduledWorkFromAnUnrelatedAppIsNotShownAsAWakeUpAlarm() {
        assertFalse(isClockAlarmSource("example.automation", hasAlarmScreen = false))
    }

    @Test fun missingSourceIsNotPresentedAsAConfirmedAlarm() {
        assertFalse(isClockAlarmSource(null, hasAlarmScreen = false))
        assertFalse(isClockAlarmSource(" ", hasAlarmScreen = true))
    }

    @Test fun builtInClockAlarmsWorkWithoutAShowAlarmsHandler() {
        assertTrue(isClockAlarmSource("com.sec.android.app.clockpackage", hasAlarmScreen = false))
        assertTrue(isClockAlarmSource("com.google.android.deskclock", hasAlarmScreen = false))
        assertTrue(isClockAlarmSource("com.android.deskclock", hasAlarmScreen = false))
    }

    @Test fun thirdPartyAlarmClockWithAnAlarmScreenIsSupported() {
        assertTrue(isClockAlarmSource("example.alarmclock", hasAlarmScreen = true))
    }
}
