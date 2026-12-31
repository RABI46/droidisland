package com.droidisland.app.island;
import com.droidisland.app.model.DesignLanguage;
import org.junit.Test;
import static org.junit.Assert.*;
public class IslandResponsiveSettingsTest {
 @Test public void compactActivityBubblesHaveIndependentGutters() {
    assertEquals(32f, MultiActivitySlots.visualCellWidth(36f), .01f);
    assertTrue(MultiActivitySlots.visualCellWidth(26f)<26f);
    assertTrue(MultiActivitySlots.visualCellWidth(3f)>0f);
 }
 @Test public void widthStillFollowsSliderAboveReadableMinimum() {
    var small=MultiActivitySlots.geometry(50,320,36,0,MultiActivitySlots.CameraSide.CENTER,6);
    var medium=MultiActivitySlots.geometry(155,320,36,0,MultiActivitySlots.CameraSide.CENTER,6);
    var large=MultiActivitySlots.geometry(260,320,36,0,MultiActivitySlots.CameraSide.CENTER,6);
    assertEquals(108f,small.widthDp,0.01f);
    assertEquals(134f,medium.widthDp,0.01f);
    assertEquals(160f,large.widthDp,0.01f);
    assertEquals(2,small.visibleSlotCount); assertEquals(2,medium.visibleSlotCount); assertEquals(2,large.visibleSlotCount);
 }
 @Test public void screenshotRegressionAdditionalActivitiesDoNotWidenTheIsland() {
    for(int count : new int[]{2,3,4,8}) {
      var actual=MultiActivitySlots.geometry(120,320,36,0,MultiActivitySlots.CameraSide.CENTER,count);
      assertEquals(2,actual.visibleSlotCount);
      assertEquals(125.3333f,actual.widthDp,0.01f);
      assertEquals(1,actual.leftSlots); assertEquals(1,actual.rightSlots);
      assertInside(actual,320f);
    }
 }
 @Test public void narrowPreferenceKeepsTwoReadableCells() {
    var g=MultiActivitySlots.geometry(50,232,36,0,MultiActivitySlots.CameraSide.CENTER,6);
    assertEquals(2,g.visibleSlotCount); assertEquals(108f,g.widthDp,0.01f);
    assertInside(g,232f);
 }
 @Test public void sideCameraWidthFollowsSliderWithoutClipping() {
    for(MultiActivitySlots.CameraSide side:new MultiActivitySlots.CameraSide[]{MultiActivitySlots.CameraSide.LEFT,MultiActivitySlots.CameraSide.RIGHT}) {
        float anchor=side==MultiActivitySlots.CameraSide.LEFT?-132f:132f;
        var small=MultiActivitySlots.geometry(50,320,36,anchor,side,5);
        var large=MultiActivitySlots.geometry(260,320,36,anchor,side,5);
        assertEquals(108f,small.widthDp,0.01f); assertEquals(160f,large.widthDp,0.01f);
        assertEquals(2,small.visibleSlotCount); assertEquals(2,large.visibleSlotCount);
        assertInside(large,320f);
    }
 }
 @Test public void asymmetricCameraStillShowsAtMostTwo() {
    var g=MultiActivitySlots.geometry(120,232,36,-50,MultiActivitySlots.CameraSide.CENTER,4);
    assertEquals(2,g.visibleSlotCount);
    assertInside(g,232f);
 }
 @Test public void genuinelyNarrowScreenStillKeepsRoomForCamera() {
    var g=MultiActivitySlots.geometry(120,128,36,0,MultiActivitySlots.CameraSide.CENTER,4);
    assertEquals(2,g.visibleSlotCount);
    assertInside(g,128f);
 }
 @Test public void calibratedOffsetsAndNarrowDisplaysKeepCameraGapAndStayInside() {
    for(float width:new float[]{80f,180f,260f})
      for(float span:new float[]{128f,240f,320f})
        for(float offset:new float[]{-180f,-50f,0f,50f,180f})
          for(MultiActivitySlots.CameraSide side:MultiActivitySlots.CameraSide.values()) {
            var g=MultiActivitySlots.geometry(width,span,36,offset,side,8);
            assertInside(g,span);
            assertTrue(g.visibleSlotCount<=2); assertTrue(g.visibleSlotCount>=0);
            assertTrue(g.gapDp<=g.widthDp+0.01f);
            if(g.visibleSlotCount>0) assertTrue(g.slotDp>0);
            assertEquals(g.widthDp,g.gapDp+g.slotDp*g.visibleSlotCount,0.01f);
            assertEquals(g.visibleSlotCount,g.leftSlots+g.rightSlots);
          }
 }
 @Test public void dualWidthTracksSettingAcrossRange() {
    assertEquals(104f,MultiActivitySlots.legacyWidth(50,104,160),.01f);
    assertTrue(MultiActivitySlots.legacyWidth(100,104,160)<MultiActivitySlots.legacyWidth(180,104,160));
    assertEquals(160f,MultiActivitySlots.legacyWidth(260,104,160),.01f);
 }
 @Test public void selectedThemesProduceDistinctSurfaces() {
    var classic=IslandSurfacePalette.resolve(DesignLanguage.DROIDBUBBLE,25,0xffa4c7ed);
    var material=IslandSurfacePalette.resolve(DesignLanguage.MATERIAL3,25,0xffa4c7ed);
    var glass=IslandSurfacePalette.resolve(DesignLanguage.GLASS,25,0xffa4c7ed);
    assertEquals(0xff000000,classic.top);
    assertNotEquals(classic.top,material.top); assertEquals(255,material.top>>>24);
    assertTrue(glass.gradient);
    assertEquals(64,glass.bottom>>>24); assertTrue((glass.top>>>24)>(glass.bottom>>>24));
    assertNotEquals(glass.bottom,IslandSurfacePalette.resolve(DesignLanguage.GLASS,80,0xffa4c7ed).bottom);
 }
 @Test public void glassReflectsLightWithoutChangingOpacityOrClassicTheme() {
    for(int opacity: new int[]{0,25,80,100}) {
        var glass=IslandSurfacePalette.resolve(DesignLanguage.GLASS,opacity,0xffa4c7ed);
        assertNotEquals(0,glass.top&0xffffff);
        assertEquals(Math.round(opacity*255f/100f),glass.bottom>>>24);
        assertTrue((glass.top&255)<=90 && ((glass.top>>>8)&255)<=90 && ((glass.top>>>16)&255)<=90);
    }
    assertEquals(0xff000000,IslandSurfacePalette.resolve(DesignLanguage.DROIDBUBBLE,50,0xffa4c7ed).top);
 }
 private static void assertInside(MultiActivitySlots.Geometry g,float span) {
    assertTrue(g.centerDp-g.widthDp/2>=-span/2-.02f);
    assertTrue(g.centerDp+g.widthDp/2<=span/2+.02f);
 }
}
