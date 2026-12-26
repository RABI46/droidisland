package com.droidisland.app.island.quicktools;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class QuickToolGridColumnsTest {
    @Test public void fitsNarrowAndPhoneWidths() {
        assertEquals(1, QuickToolGridColumns.forWidthDp(280));
        assertEquals(1, QuickToolGridColumns.forWidthDp(339));
        assertEquals(2, QuickToolGridColumns.forWidthDp(340));
        assertEquals(2, QuickToolGridColumns.forWidthDp(780));
    }
    @Test public void invalidMeasurementFallsBackToOneColumn() {
        assertEquals(1, QuickToolGridColumns.forWidthDp(0));
        assertEquals(1, QuickToolGridColumns.forWidthDp(-50));
    }
}
