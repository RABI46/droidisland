package com.droidisland.app.island;
import org.junit.Test;
import static org.junit.Assert.*;
public class IslandResponsiveSettingsTest {
 @Test public void compactActivityBubblesHaveIndependentGutters() {
    assertEquals(32f, MultiActivitySlots.visualCellWidth(36f), .01f);
    assertTrue(MultiActivitySlots.visualCellWidth(26f)<26f);
    assertTrue(MultiActivitySlots.visualCellWidth(3f)>0f);
 }
 @Test public void widthStillFollowsSliderAboveReadableMinimum() {
    var small=MultiActivitySlots.geometry(100,320,36,0,0,6);
    var medium=MultiActivitySlots.geometry(200,320,36,0,0,6);
    var large=MultiActivitySlots.geometry(260,320,36,0,0,6);
    assertEquals(180f,small.width,0.01f);
    assertEquals(200f,medium.width,0.01f);
    assertEquals(260f,large.width,0.01f);
    assertEquals(4,small.count); assertEquals(4,medium.count); assertEquals(4,large.count);
 }
 @Test public void screenshotRegressionThreeVisibleEvenAtWidth120() {
    var three=MultiActivitySlots.geometry(120,232,36,0,0,3);
    assertEquals(3,three.count);
    assertEquals(144f,three.width,0.01f);
    assertEquals(2,three.leftSlots);
    assertEquals(1,three.rightSlots);
    assertInside(three,232f);
 }
 @Test public void narrowPreferenceDoesNotHideFourWhenPhysicalSpaceExists() {
    var tiny=MultiActivitySlots.geometry(50,232,36,0,0,6);
    var narrow=MultiActivitySlots.geometry(80,232,36,0,0,6);
    assertEquals(4,tiny.count); assertEquals(4,narrow.count);
    assertEquals(180f,narrow.width,0.01f);
    assertInside(narrow,232f);
 }
 @Test public void sideCameraWidthFollowsSliderWithoutClipping() {
    for(int side:new int[]{-1,1}) {
        float anchor=side*132f;
        var small=MultiActivitySlots.geometry(150,320,36,anchor,side,5);
        var large=MultiActivitySlots.geometry(230,320,36,anchor,side,5);
        assertEquals(180f,small.width,0.01f); assertEquals(230f,large.width,0.01f);
        assertEquals(4,small.count); assertEquals(4,large.count);
        assertInside(large,320f);
    }
 }
 @Test public void asymmetricCameraUsesBothSidesToFitAllFour() {
    var g=MultiActivitySlots.geometry(120,232,36,-50,0,4);
    assertEquals(4,g.count); assertEquals(1,g.leftSlots); assertEquals(3,g.rightSlots);
    assertInside(g,232f);
 }
 @Test public void genuinelyNarrowScreenStillKeepsRoomForCamera() {
    var g=MultiActivitySlots.geometry(120,128,36,0,0,4);
    assertEquals(2,g.count);
    assertInside(g,128f);
 }
 @Test public void calibratedOffsetsAndNarrowDisplaysKeepCameraGapAndStayInside() {
    for(float width:new float[]{80f,180f,260f})
      for(float span:new float[]{128f,240f,320f})
        for(float offset:new float[]{-180f,-50f,0f,50f,180f})
          for(int side:new int[]{-1,0,1}) {
            var g=MultiActivitySlots.geometry(width,span,36,offset,side,8);
            assertInside(g,span);
            assertTrue(g.count<=4); assertTrue(g.count>=0);
            assertTrue(g.gap<=g.width+0.01f);
            if(g.count>0) assertTrue(g.slot>0);
            assertEquals(g.width,g.gap+g.slot*g.slots,0.01f);
            assertEquals(g.count,g.leftSlots+g.rightSlots);
          }
 }
 @Test public void dualWidthTracksSettingAcrossRange() {
    assertEquals(104f,MultiActivitySlots.legacyWidth(50,104,160),.01f);
    assertTrue(MultiActivitySlots.legacyWidth(100,104,160)<MultiActivitySlots.legacyWidth(180,104,160));
    assertEquals(160f,MultiActivitySlots.legacyWidth(260,104,160),.01f);
 }
 @Test public void selectedThemesProduceDistinctSurfaces() {
    var classic=IslandSurfacePalette.resolve("DROIDBUBBLE",25,0xffa4c7ed);
    var material=IslandSurfacePalette.resolve("MATERIAL3",25,0xffa4c7ed);
    var glass=IslandSurfacePalette.resolve("GLASS",25,0xffa4c7ed);
    assertEquals(0xff000000,classic.top);
    assertNotEquals(classic.top,material.top); assertEquals(255,material.top>>>24);
    assertTrue(glass.gradient);
    assertEquals(64,glass.bottom>>>24); assertTrue((glass.top>>>24)>(glass.bottom>>>24));
    assertNotEquals(glass.bottom,IslandSurfacePalette.resolve("GLASS",80,0xffa4c7ed).bottom);
 }
 private static void assertInside(MultiActivitySlots.Geometry g,float span) {
    assertTrue(g.center-g.width/2>=-span/2-.02f);
    assertTrue(g.center+g.width/2<=span/2+.02f);
 }
}
