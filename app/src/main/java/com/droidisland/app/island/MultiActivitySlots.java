package com.droidisland.app.island;
/** Responsive compact activity count. All distances are dp; zero means use the legacy layout. */
public final class MultiActivitySlots {
    private MultiActivitySlots() {}
    public static final int MAX_VISIBLE = 2;
    public enum CameraSide { LEFT, CENTER, RIGHT }
    public static int capacity(float widthDp, float cameraGapDp, float slotDp, float offsetDp, CameraSide cameraSide) {
        if (!Float.isFinite(widthDp) || !Float.isFinite(cameraGapDp) || !Float.isFinite(slotDp)
                || !Float.isFinite(offsetDp) || widthDp <= 0 || slotDp <= 0 || cameraGapDp < 0) return 0;
        float usable = Math.max(0, widthDp - cameraGapDp - 2 * Math.abs(offsetDp));
        int count = cameraSide == CameraSide.CENTER ? 2 * (int)Math.floor(usable / (2 * slotDp)) : (int)Math.floor(usable / slotDp);
        return Math.max(0, Math.min(MAX_VISIBLE, count));
    }
    /** Geometry measured in dp, with camera gap centered at the calibrated anchor. */
    public static final class Geometry {
        public final float widthDp, centerDp, slotDp, gapDp;
        public final int visibleSlotCount, leftSlots, rightSlots;
        private Geometry(float width, float center, float slot, float gap, int leftSlots, int rightSlots) {
            this.widthDp=width; this.centerDp=center; this.slotDp=slot; this.gapDp=gap;
            this.leftSlots=leftSlots; this.rightSlots=rightSlots;
            this.visibleSlotCount=leftSlots+rightSlots;
        }
    }
    private static float clamp(float value,float min,float max) {return Math.max(min,Math.min(max,value));}

    /**
     * Fit at most two compact cells in the measured screen space. Additional activities
     * are reachable by paging without expanding the overlay. Unequal side counts keep the camera fixed.
     */
    public static Geometry geometry(float requestedWidthDp, float physicalSpanDp, float heightDp, float cameraAnchorDp, CameraSide cameraSide, int activities) {
        if (!Float.isFinite(requestedWidthDp)||!Float.isFinite(physicalSpanDp)||!Float.isFinite(heightDp)||!Float.isFinite(cameraAnchorDp)||physicalSpanDp<=0||activities<=0)
            return new Geometry(0,0,0,0,0,0);
        final float minCell=36f; // 32dp visual bubble + 4dp gutter
        float gap=Math.min(physicalSpanDp,clamp(heightDp,28f,72f));
        cameraAnchorDp=clamp(cameraAnchorDp,-physicalSpanDp/2+gap/2,physicalSpanDp/2-gap/2);
        float left=Math.max(0,physicalSpanDp/2+cameraAnchorDp-gap/2),right=Math.max(0,physicalSpanDp/2-cameraAnchorDp-gap/2);
        int wanted=Math.min(MAX_VISIBLE,activities);
        int count=Math.min(wanted,(int)Math.floor(left/minCell)+(int)Math.floor(right/minCell));
        float desired=clamp(requestedWidthDp,50f,260f);
        if(count==0) {
            // Only extremely narrow spaces need a smaller fallback; never overlap the camera.
            boolean useLeft=left>=right;
            float available=useLeft?left:right;
            if(available<=0) return new Geometry(gap,cameraAnchorDp,0,gap,0,0);
            float slot=Math.min(available,Math.max(minCell,desired-gap));
            return new Geometry(gap+slot,cameraAnchorDp+(useLeft?-slot:slot)/2,slot,gap,useLeft?1:0,useLeft?0:1);
        }
        // Match the normal two-activity footprint while keeping the width slider responsive.
        float targetSlot=legacyWidth(desired,minCell,62f);
        float best=0;
        int bestLeft=0,bestRight=0,bestPreference=Integer.MAX_VALUE;
        for(int l=0;l<=count;l++) {
            int r=count-l;
            float available=Math.min(l==0?Float.POSITIVE_INFINITY:left/l,
                                     r==0?Float.POSITIVE_INFINITY:right/r);
            float slot=Math.min(targetSlot,available);
            if(slot<minCell) continue;
            int preference=cameraSide==CameraSide.LEFT?l:cameraSide==CameraSide.RIGHT?r:2*Math.abs(l-r)+(l<r?1:0);
            if(slot>best+0.001f || (Math.abs(slot-best)<=0.001f && preference<bestPreference)) {
                best=slot; bestLeft=l; bestRight=r; bestPreference=preference;
            }
        }
        float width=gap+best*count;
        float center=cameraAnchorDp+(bestRight-bestLeft)*best/2;
        return new Geometry(width,center,best,gap,bestLeft,bestRight);
    }
    /** Leave real transparent gutters between independent compact activities. */
    public static float visualCellWidth(float slot) {
        if (!Float.isFinite(slot) || slot <= 0f) return 0f;
        return slot - Math.min(4f,slot*0.2f);
    }

    /** Smooth reserved width for a legacy dual pill, retaining its readable minimum. */
    public static float legacyWidth(float requested,float min,float max) {
        return min+(max-min)*((clamp(requested,50f,260f)-50f)/210f);
    }

    /** Leave at least one browsable slot when activities overflow, even if both are priority items. */
    public static int effectivePinnedCount(int total, int capacity, int requestedPinned) {
        int count = Math.max(0, Math.min(total, capacity));
        int maximum = total > count ? Math.max(0, count - 1) : count;
        return Math.max(0, Math.min(requestedPinned, maximum));
    }

    public static int pageOffset(int total, int capacity, int requestedPinned, int offset, int direction) {
        int count = Math.max(0, Math.min(total, capacity));
        if (total <= count || count == 0) return 0;
        int pinned = effectivePinnedCount(total, count, requestedPinned);
        int step = count - pinned;
        return (int)Math.floorMod((long)offset + (long)direction * step, (long)(total - pinned));
    }

    /** Cycle unpinned activities, retaining the highest priority whenever a spare slot exists. */
    public static int[] visibleIndices(int total, int capacity, int pinned, int offset) {
        int count = Math.max(0, Math.min(total, capacity));
        pinned = effectivePinnedCount(total, count, pinned);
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
