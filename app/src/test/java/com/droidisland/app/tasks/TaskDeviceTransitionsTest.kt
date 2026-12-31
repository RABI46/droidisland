package com.droidisland.app.tasks

import org.junit.Assert.*
import org.junit.Test

class TaskDeviceTransitionsTest {
    @Test
    fun powerConnectedAndChargingAreOnePlugEdgeButReconnectIsNew() {
        val edges = TaskDeviceTransitions()
        edges.seedPower(false)
        assertEquals(DeviceEventType.CHARGING_CONNECTED, edges.powerChanged(true))
        assertNull(edges.powerChanged(true))
        assertEquals(DeviceEventType.CHARGING_DISCONNECTED, edges.powerChanged(false))
        assertNull(edges.powerChanged(false))
        assertEquals(DeviceEventType.CHARGING_CONNECTED, edges.powerChanged(true))
    }

    @Test
    fun alreadyConnectedStartupDoesNotInventConnectEvent() {
        val edges = TaskDeviceTransitions()
        edges.seedPower(true)
        assertNull(edges.powerChanged(true))
        assertEquals(DeviceEventType.CHARGING_DISCONNECTED, edges.powerChanged(false))
        assertEquals(DeviceEventType.CHARGING_CONNECTED, edges.powerChanged(true))
    }

    @Test
    fun screenOnAndUserPresentProduceOneUnlockUntilNextScreenCycle() {
        val edges = TaskDeviceTransitions()
        edges.seedScreen(false, true)
        assertNull(edges.screenTurnedOn(true, true))
        assertNull(edges.userPresent(true, true))
        assertEquals(DeviceEventType.SCREEN_UNLOCKED, edges.userPresent(true, false))
        assertNull(edges.screenTurnedOn(true, false))
        assertNull(edges.userPresent(true, false))
        assertEquals(DeviceEventType.SCREEN_OFF, edges.screenTurnedOff(false))
        assertNull(edges.screenTurnedOff(false))
        assertEquals(DeviceEventType.SCREEN_UNLOCKED, edges.screenTurnedOn(true, false))
        assertNull(edges.userPresent(true, false))
    }

    @Test
    fun genuineLockWhileInteractiveAllowsAnotherUnlock() {
        val edges = TaskDeviceTransitions()
        edges.seedScreen(true, false)
        assertNull(edges.userPresent(true, false))
        edges.locked()
        assertEquals(DeviceEventType.SCREEN_UNLOCKED, edges.userPresent(true, false))
        assertNull(edges.userPresent(true, false))
    }

    @Test
    fun aclAndTwoProfilesDeduplicateButDistinctDevicesAndReconnectAreNew() {
        val edges = TaskDeviceTransitions()
        val acl = TaskDeviceTransitions.ACL
        assertEquals(DeviceEventType.BLUETOOTH_CONNECTED, edges.bluetooth("A", acl, true))
        assertNull(edges.bluetooth("A", "A2DP", true))
        assertNull(edges.bluetooth("A", "headset", true))
        assertEquals(DeviceEventType.BLUETOOTH_CONNECTED, edges.bluetooth("B", acl, true))
        assertNull(edges.bluetooth("A", "A2DP", false))
        assertEquals(DeviceEventType.BLUETOOTH_DISCONNECTED, edges.bluetooth("A", acl, false))
        assertNull(edges.bluetooth("A", "headset", false))
        assertEquals(DeviceEventType.BLUETOOTH_CONNECTED, edges.bluetooth("A", acl, true))
        assertNull(edges.bluetooth("A", acl, true))
        assertEquals(DeviceEventType.BLUETOOTH_DISCONNECTED, edges.bluetooth("B", acl, false))
    }

    @Test
    fun profileOnlyDeviceRemainsConnectedUntilLastProfileDisconnects() {
        val edges = TaskDeviceTransitions()
        assertEquals(DeviceEventType.BLUETOOTH_CONNECTED, edges.bluetooth("C", "A2DP", true))
        assertNull(edges.bluetooth("C", "headset", true))
        assertNull(edges.bluetooth("C", "A2DP", false))
        assertEquals(DeviceEventType.BLUETOOTH_DISCONNECTED, edges.bluetooth("C", "headset", false))
        assertEquals(DeviceEventType.BLUETOOTH_CONNECTED, edges.bluetooth("C", "A2DP", true))
        assertNull(edges.bluetooth("C", TaskDeviceTransitions.ACL, true))
        assertEquals(DeviceEventType.BLUETOOTH_DISCONNECTED, edges.bluetooth("C", TaskDeviceTransitions.ACL, false))
    }

    @Test
    fun missingPermissionIdentityUsesCanonicalAclNotGuessedProfile() {
        val edges = TaskDeviceTransitions()
        assertNull(edges.bluetooth(null, "A2DP", true))
        assertEquals(DeviceEventType.BLUETOOTH_CONNECTED, edges.bluetooth(null, TaskDeviceTransitions.ACL, true))
        // Two separate unknown devices can legitimately connect; don't collapse by guessed identity.
        assertEquals(DeviceEventType.BLUETOOTH_CONNECTED, edges.bluetooth(null, TaskDeviceTransitions.ACL, true))
        assertNull(edges.bluetooth(null, "headset", false))
        assertEquals(DeviceEventType.BLUETOOTH_DISCONNECTED, edges.bluetooth(null, TaskDeviceTransitions.ACL, false))
    }

    @Test
    fun unknownOrInconsistentPowerDoesNotAdvanceAndBatteryObservationRecoversTrueEdge() {
        val edges = TaskDeviceTransitions()
        edges.seedPower(false)
        assertNull(edges.powerChanged(null, reported = true))
        assertNull(edges.powerChanged(false, reported = true))
        assertEquals(DeviceEventType.CHARGING_CONNECTED, edges.powerChanged(true))
        assertNull(edges.powerChanged(true, reported = true))
        assertNull(edges.powerChanged(true, reported = false))
        assertEquals(DeviceEventType.CHARGING_DISCONNECTED, edges.powerChanged(false))
        assertEquals(DeviceEventType.CHARGING_CONNECTED, edges.powerChanged(true, reported = true))
    }

    @Test
    fun airplaneAndRingerRequireKnownBaselineAndMatchingNativeState() {
        val edges = TaskDeviceTransitions()
        assertNull(edges.airplaneChanged(true, true))
        assertNull(edges.airplaneChanged(null, false))
        assertNull(edges.airplaneChanged(true, false))
        assertEquals(DeviceEventType.AIRPLANE_MODE_OFF, edges.airplaneChanged(false, false))
        assertNull(edges.airplaneChanged(false, false))
        edges.seedRinger(TaskRingerMode.NORMAL)
        assertNull(edges.ringerChanged(TaskRingerMode.NORMAL, TaskRingerMode.SILENT))
        assertNull(edges.ringerChanged(null, TaskRingerMode.VIBRATE))
        assertEquals(DeviceEventType.RINGER_VIBRATE, edges.ringerChanged(TaskRingerMode.VIBRATE))
        assertNull(edges.ringerChanged(TaskRingerMode.VIBRATE, TaskRingerMode.VIBRATE))
        assertEquals(DeviceEventType.RINGER_NORMAL, edges.ringerChanged(TaskRingerMode.NORMAL, TaskRingerMode.NORMAL))
    }

    @Test
    fun initialMissingPowerBaselineCannotInventTransition() {
        val edges = TaskDeviceTransitions()
        assertNull(edges.powerChanged(null, true))
        assertNull(edges.powerChanged(true, true))
        assertEquals(DeviceEventType.CHARGING_DISCONNECTED, edges.powerChanged(false, false))
    }

    @Test
    fun staleOrUnknownScreenClaimsCannotAdvanceUnlockOrOffState() {
        val edges = TaskDeviceTransitions()
        edges.seedScreen(true, false)
        assertNull(edges.screenTurnedOff(true))
        assertNull(edges.screenTurnedOff(null))
        assertNull(edges.screenTurnedOn(true, null))
        assertNull(edges.userPresent(true, false)) // no invented lock
        assertEquals(DeviceEventType.SCREEN_OFF, edges.screenTurnedOff(false))
        assertNull(edges.screenTurnedOn(false, false))
        assertNull(edges.screenTurnedOn(null, false))
        assertNull(edges.userPresent(false, false))
        assertNull(edges.userPresent(true, null))
        assertNull(edges.screenTurnedOn(true, null))
        assertEquals(DeviceEventType.SCREEN_UNLOCKED, edges.userPresent(true, false))
        assertNull(edges.userPresent(true, false))
    }
}
