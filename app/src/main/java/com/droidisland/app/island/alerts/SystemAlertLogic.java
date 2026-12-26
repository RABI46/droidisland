package com.droidisland.app.island.alerts;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Observation policy, independent of Android so state-edge behavior can be tested reliably. */
public final class SystemAlertLogic {
    private final Map<String, String> states = new LinkedHashMap<>();

    /** A baseline from a sticky broadcast is not a transition. A newly connected device is. */
    public boolean stateChanged(String key, String value, boolean announceFirst) {
        if (key == null || value == null) return false;
        String old = states.put(key, value);
        // Keep only a bounded history instead of accumulating every device forever.
        if (states.size() > 128) states.remove(states.keySet().iterator().next());
        return old == null ? announceFirst : !Objects.equals(old, value);
    }

    private static final long BT_DUPLICATE_WINDOW = 1500L;
    private static final class BluetoothTransition {
        final String address, name;
        final boolean connected;
        final long time;
        BluetoothTransition(String address, String name, boolean connected, long time) {
            this.address = address;
            this.name = name;
            this.connected = connected;
            this.time = time;
        }
    }
    private final List<BluetoothTransition> bluetoothEvents = new ArrayList<>();

    private static String key(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    /** Correlate route/profile/ACL events by actual address, or by name if one address is unavailable. */
    public boolean bluetoothDuplicate(String address, String name, boolean connected, long now) {
        final String addr = key(address);
        final String label = key(name);
        bluetoothEvents.removeIf(event -> now < event.time || now - event.time > BT_DUPLICATE_WINDOW);
        BluetoothTransition last = null;
        for (BluetoothTransition event : bluetoothEvents) {
            boolean same = addr != null && event.address != null ? addr.equals(event.address)
                    : label != null && label.equals(event.name);
            if (same) last = event;
        }
        // Keep the known-address event even if a duplicate route omitted its address.
        if (last != null && last.connected == connected) return true;
        bluetoothEvents.add(new BluetoothTransition(addr, label, connected, now));
        if (bluetoothEvents.size() > 32) bluetoothEvents.remove(0);
        return false;
    }

    /** Explicit mode changes preempt background cascades; a same-channel value is updated in place. */
    public static boolean showNow(String activeChannel, int activePriority, String incomingChannel,
                                  int incomingPriority, boolean preview) {
        return preview || activeChannel == null || Objects.equals(activeChannel, incomingChannel)
                || incomingPriority > activePriority;
    }

    /** Choose the oldest of the highest-priority fresh events to prevent stale alerts. */
    public static int pendingIndex(int[] priorities, long[] posted, long now) {
        if (priorities == null || posted == null || priorities.length != posted.length) return -1;
        int best = -1;
        for (int i = 0; i < priorities.length; i++) {
            long age = now - posted[i];
            if (age < 0 || age > 12000L) continue;
            if (best < 0 || priorities[i] > priorities[best]
                    || (priorities[i] == priorities[best] && posted[i] < posted[best])) best = i;
        }
        return best;
    }

    /** If several thresholds were crossed in one sample, prefer the most severe. */
    public static int lowBatteryThreshold(int previous, int current, boolean pluggedIn) {
        if (pluggedIn || !validPercent(previous) || !validPercent(current) || previous <= current) return -1;
        for (int threshold : new int[]{5, 10, 20}) {
            if (previous > threshold && current <= threshold) return threshold;
        }
        return -1;
    }

    public static boolean validPercent(int value) { return value >= 0 && value <= 100; }

    public static long durationMillis(int seconds) { return Math.max(1500L, Math.min(10000L, seconds * 1000L)); }

    /** A canceled/replaced timeout may never hide a newer alert. */
    public static boolean isCurrentExpiry(long scheduled, long current) { return scheduled == current; }

    /** Compact non-interactive alert must not cover an expanded card. */
    public static boolean visible(boolean active, boolean locked, boolean hidden, boolean expanded) {
        return active && !locked && !hidden && !expanded;
    }
}
