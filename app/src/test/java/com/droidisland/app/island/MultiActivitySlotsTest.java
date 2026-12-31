package com.droidisland.app.island;
import org.junit.Test;
import static org.junit.Assert.*;
public class MultiActivitySlotsTest {
 @Test public void fitsTwoOnOrdinaryWindow() { assertEquals(2, MultiActivitySlots.capacity(250, 36, 36, 0, MultiActivitySlots.CameraSide.CENTER)); }
 @Test public void narrowCentralWindowKeepsTwo() { assertEquals(2, MultiActivitySlots.capacity(145, 36, 36, 0, MultiActivitySlots.CameraSide.CENTER)); }
 @Test public void horizontalOffsetReducesCapacity() { assertEquals(2, MultiActivitySlots.capacity(250, 36, 36, 48, MultiActivitySlots.CameraSide.CENTER)); }
 @Test public void sideCameraUsesOneSidedSpace() { assertEquals(2, MultiActivitySlots.capacity(180, 36, 36, 0, MultiActivitySlots.CameraSide.LEFT)); }
 @Test public void veryNarrowNoSlots() { assertEquals(0, MultiActivitySlots.capacity(32, 36, 36, 0, MultiActivitySlots.CameraSide.CENTER)); }
 @Test public void pagingPinsPriorityAndReachesHiddenActivities() {
    assertArrayEquals(new int[]{0,1,2,3}, MultiActivitySlots.visibleIndices(7,4,1,0));
    assertArrayEquals(new int[]{0,4,5,6}, MultiActivitySlots.visibleIndices(7,4,1,3));
    assertArrayEquals(new int[]{0,6,1,2}, MultiActivitySlots.visibleIndices(7,4,1,-1));
 }
 @Test public void fourActivitiesCycleTwoAtATimeInBothDirections() {
    int next=MultiActivitySlots.pageOffset(4,2,0,0,1);
    assertArrayEquals(new int[]{2,3}, MultiActivitySlots.visibleIndices(4,2,0,next));
    assertArrayEquals(new int[]{0,1}, MultiActivitySlots.visibleIndices(4,2,0,MultiActivitySlots.pageOffset(4,2,0,next,-1)));
 }
 @Test public void priorityItemsCannotPreventAccessToRemainingActivities() {
    assertArrayEquals(new int[]{0,1}, MultiActivitySlots.visibleIndices(4,2,2,0));
    int next=MultiActivitySlots.pageOffset(4,2,2,0,1);
    assertArrayEquals(new int[]{0,2}, MultiActivitySlots.visibleIndices(4,2,2,next));
    next=MultiActivitySlots.pageOffset(4,2,2,next,1);
    assertArrayEquals(new int[]{0,3}, MultiActivitySlots.visibleIndices(4,2,2,next));
 }
 @Test public void evenOneSlotCanBrowseWhenVeryNarrow() {
    assertArrayEquals(new int[]{1}, MultiActivitySlots.visibleIndices(4,1,1,MultiActivitySlots.pageOffset(4,1,1,0,1)));
 }
 @Test public void overflowNeverNegative() { assertEquals(3, MultiActivitySlots.hiddenCount(7,4)); assertEquals(0,MultiActivitySlots.hiddenCount(3,4)); }
}
