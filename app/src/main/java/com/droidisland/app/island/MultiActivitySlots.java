package com.droidisland.app.island;
/** Responsive compact activity count. All distances are dp; zero means use the legacy layout. */
public final class MultiActivitySlots {
    private MultiActivitySlots() {}
    public static int capacity(float width, float cameraGap, float slot, float offset, int side) {
        if (!Float.isFinite(width) || !Float.isFinite(cameraGap) || !Float.isFinite(slot)
                || !Float.isFinite(offset) || width <= 0 || slot <= 0 || cameraGap < 0) return 0;
        float usable = Math.max(0, width - cameraGap - 2 * Math.abs(offset));
        int count = side == 0 ? 2 * (int)Math.floor(usable / (2 * slot)) : (int)Math.floor(usable / slot);
        return Math.max(0, Math.min(4, count));
    }
    /** Cycle unpinned activities without hiding the active call or newly arriving alert. */
    public static int[] visibleIndices(int total, int capacity, int pinned, int offset) {
        int count = Math.max(0, Math.min(total, capacity));
        pinned = Math.max(0, Math.min(pinned, count));
        int[] result = new int[count];
        for (int i = 0; i < pinned; i++) result[i] = i;
        int remaining = total - pinned;
        for (int i = pinned; i < count; i++) {
            result[i] = pinned + (int)Math.floorMod((long)offset + i - pinned, (long)remaining);
        }
        return result;
    }
    public static int hiddenCount(int total, int shown) { return Math.max(0, total - Math.max(0, shown)); }
}
