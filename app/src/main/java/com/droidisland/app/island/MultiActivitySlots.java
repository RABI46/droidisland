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
    /** Geometry measured in dp, with camera gap centered at the calibrated anchor. */
    public static final class Geometry {
        public final float width, center, slot, gap;
        public final int count, slots, side, leftSlots, rightSlots;
        private Geometry(float width, float center, float slot, float gap, int leftSlots, int rightSlots) {
            this.width=width; this.center=center; this.slot=slot; this.gap=gap;
            this.leftSlots=leftSlots; this.rightSlots=rightSlots;
            this.count=leftSlots+rightSlots; this.slots=count;
            this.side=leftSlots==0?-1:rightSlots==0?1:0;
        }
    }
    private static float clamp(float value,float min,float max) {return Math.max(min,Math.min(max,value));}

    /**
     * First fit as many as four readable cells in the measured screen space, then honor the
     * requested width within safe bounds. A narrow preference must not hide an activity if
     * the screen can accommodate its minimum cell. Unequal side counts keep the camera fixed.
     */
    public static Geometry geometry(float requested, float span, float height, float anchor, int side, int activities) {
        if (!Float.isFinite(requested)||!Float.isFinite(span)||!Float.isFinite(height)||!Float.isFinite(anchor)||span<=0||activities<=0)
            return new Geometry(0,0,0,0,0,0);
        final float minCell=36f; // 32dp visual bubble + 4dp gutter
        float gap=Math.min(span,clamp(height,28f,72f));
        anchor=clamp(anchor,-span/2+gap/2,span/2-gap/2);
        float left=Math.max(0,span/2+anchor-gap/2),right=Math.max(0,span/2-anchor-gap/2);
        int wanted=Math.min(4,activities);
        int count=Math.min(wanted,(int)Math.floor(left/minCell)+(int)Math.floor(right/minCell));
        float desired=clamp(requested,50f,260f);
        if(count==0) {
            // Only extremely narrow spaces need a smaller fallback; never overlap the camera.
            boolean useLeft=left>=right;
            float available=useLeft?left:right;
            if(available<=0) return new Geometry(gap,anchor,0,gap,0,0);
            float slot=Math.min(available,Math.max(minCell,desired-gap));
            return new Geometry(gap+slot,anchor+(useLeft?-slot:slot)/2,slot,gap,useLeft?1:0,useLeft?0:1);
        }
        float targetSlot=Math.max(minCell,(desired-gap)/count);
        float best=0;
        int bestLeft=0,bestRight=0,bestPreference=Integer.MAX_VALUE;
        for(int l=0;l<=count;l++) {
            int r=count-l;
            float available=Math.min(l==0?Float.POSITIVE_INFINITY:left/l,
                                     r==0?Float.POSITIVE_INFINITY:right/r);
            float slot=Math.min(targetSlot,available);
            if(slot<minCell) continue;
            int preference=side<0?l:side>0?r:2*Math.abs(l-r)+(l<r?1:0);
            if(slot>best+0.001f || (Math.abs(slot-best)<=0.001f && preference<bestPreference)) {
                best=slot; bestLeft=l; bestRight=r; bestPreference=preference;
            }
        }
        float width=gap+best*count;
        float center=anchor+(bestRight-bestLeft)*best/2;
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
