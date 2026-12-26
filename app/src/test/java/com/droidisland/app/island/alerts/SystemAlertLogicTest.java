package com.droidisland.app.island.alerts;

import org.junit.Test;
import static org.junit.Assert.*;

public class SystemAlertLogicTest {
    @Test public void initialSystemStateDoesNotAnnounce() {
        SystemAlertLogic logic = new SystemAlertLogic();
        assertFalse(logic.stateChanged("airplane", "off", false));
        assertTrue(logic.stateChanged("airplane", "on", false));
        assertFalse(logic.stateChanged("airplane", "on", false));
    }
    @Test public void genuineFirstConnectionAndDistinctDevicesDoAnnounce() {
        SystemAlertLogic logic = new SystemAlertLogic();
        assertTrue(logic.stateChanged("bt:A", "connected", true));
        assertFalse(logic.stateChanged("bt:A", "connected", true));
        assertTrue(logic.stateChanged("bt:B", "connected", true));
        assertTrue(logic.stateChanged("bt:A", "disconnected", true));
        assertTrue(logic.stateChanged("bt:A", "connected", true));
    }
    @Test public void lowBatteryOnlyOnDownwardCrossing() {
        assertEquals(20, SystemAlertLogic.lowBatteryThreshold(21, 20, false));
        assertEquals(5, SystemAlertLogic.lowBatteryThreshold(22, 4, false));
        assertEquals(-1, SystemAlertLogic.lowBatteryThreshold(19, 18, false));
        assertEquals(-1, SystemAlertLogic.lowBatteryThreshold(19, 20, false));
        assertEquals(-1, SystemAlertLogic.lowBatteryThreshold(21, 19, true));
        assertEquals(-1, SystemAlertLogic.lowBatteryThreshold(-1, 4, false));
    }
    @Test public void unknownBatteryNeverInventsValue() {
        assertFalse(SystemAlertLogic.validPercent(-1));
        assertFalse(SystemAlertLogic.validPercent(101));
        assertTrue(SystemAlertLogic.validPercent(0));
        assertTrue(SystemAlertLogic.validPercent(100));
    }
    @Test public void expiryRespectsCurrentEventAndDurationRange() {
        assertEquals(1500L,SystemAlertLogic.durationMillis(1));
        assertEquals(4000L,SystemAlertLogic.durationMillis(4));
        assertEquals(10000L,SystemAlertLogic.durationMillis(60));
        assertFalse(SystemAlertLogic.isCurrentExpiry(3L,4L));
        assertTrue(SystemAlertLogic.isCurrentExpiry(4L,4L));
    }
    @Test public void hideOnLockOrDuringExpandedCallWithoutChangingExistingCards() {
        assertTrue(SystemAlertLogic.visible(true,false,false,false));
        assertFalse(SystemAlertLogic.visible(true,true,false,false));
        assertFalse(SystemAlertLogic.visible(true,false,true,false));
        assertFalse(SystemAlertLogic.visible(true,false,false,true));
    }
    @Test public void bluetoothRouteAndProfileDuplicatesDoNotHideDifferentDevicesOrReconnect() {
        SystemAlertLogic logic = new SystemAlertLogic();
        assertFalse(logic.bluetoothDuplicate("AA:BB:CC:DD:EE:01", "Buds", true, 1000));
        assertTrue(logic.bluetoothDuplicate(null, "Buds", true, 1200));
        assertFalse(logic.bluetoothDuplicate("AA:BB:CC:DD:EE:02", "Buds", true, 1300));
        assertFalse(logic.bluetoothDuplicate("AA:BB:CC:DD:EE:01", "Buds", false, 1400));
        assertFalse(logic.bluetoothDuplicate("AA:BB:CC:DD:EE:01", "Buds", true, 1500));
        assertFalse(logic.bluetoothDuplicate("AA:BB:CC:DD:EE:01", "Buds", true, 4000));
    }
    @Test public void airplaneAndHeadsetSurviveAutomaticNetworkCascade() {
        assertTrue(SystemAlertLogic.showNow("wifi", 1, "airplane", 3, false));
        assertFalse(SystemAlertLogic.showNow("airplane", 3, "wifi", 1, false));
        assertFalse(SystemAlertLogic.showNow("airplane", 3, "headset", 3, false));
        assertTrue(SystemAlertLogic.showNow("volume", 2, "volume", 2, false));
        assertTrue(SystemAlertLogic.showNow("headset", 3, "preview", 1, true));
    }
    @Test public void pendingBurstChoosesHighestAndOldestFreshEvent() {
        assertEquals(1, SystemAlertLogic.pendingIndex(new int[]{1,3,3},new long[]{900,1000,1300},1400));
        assertEquals(1, SystemAlertLogic.pendingIndex(new int[]{3,1},new long[]{1000,14500},15000));
        assertEquals(-1, SystemAlertLogic.pendingIndex(new int[]{3},new long[]{1000},15000));
        assertEquals(-1, SystemAlertLogic.pendingIndex(new int[]{3},new long[]{1000},500));
    }
}
