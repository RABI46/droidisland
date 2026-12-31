package com.droidisland.app.island.quicktools.library;

import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import static org.junit.Assert.*;

public class ScannerPolicyTest {
    @Test public void smallImageKeepsItsDimensions() {
        assertArrayEquals(new int[]{800, 600}, ScannerPolicy.sampleSize(800, 600));
    }

    @Test public void hugeImageIsBoundedButAspectIsPreserved() {
        int[] size = ScannerPolicy.sampleSize(12000, 8000);
        assertTrue(size[0] <= ScannerPolicy.MAX_EDGE);
        assertTrue(size[1] <= ScannerPolicy.MAX_EDGE);
        assertTrue((long) size[0] * size[1] <= ScannerPolicy.MAX_PIXELS);
        assertEquals(1.5, (double) size[0] / size[1], 0.002);
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidImageDimensionsAreRejected() {
        ScannerPolicy.sampleSize(0, 100);
    }

    @Test public void imageWithinLimitReadsExactly() throws IOException {
        byte[] source = { 1, 2, 3, 4 };
        assertArrayEquals(source, ScannerPolicy.readBounded(new ByteArrayInputStream(source), 4));
    }

    @Test(expected = IOException.class)
    public void imageOverLimitFailsInsteadOfSilentlyTruncating() throws IOException {
        ScannerPolicy.readBounded(new ByteArrayInputStream(new byte[5]), 4);
    }

    @Test public void qrPayloadRemainsTextOnlyAndUnmodified() {
        String payload = "https://example.test/secret?x=1";
        assertTrue(ScannerPolicy.validQrPayload(payload));
        assertTrue(ScannerPolicy.validQrPayload("WIFI:T:WPA;S:Private;P:pass;;"));
        assertTrue(ScannerPolicy.validQrPayload("bonjour\nmonde"));
    }

    @Test public void qrPayloadRejectsEmptyOversizedAndNul() {
        assertFalse(ScannerPolicy.validQrPayload(""));
        assertFalse(ScannerPolicy.validQrPayload("  "));
        assertFalse(ScannerPolicy.validQrPayload("x\0y"));
        assertFalse(ScannerPolicy.validQrPayload("é".repeat(9000)));
    }

    @Test public void pdfPlacementPreservesRatioWithinMargin() {
        float[] p = ScannerPolicy.fitPage(1800, 1200, 595, 842, 24);
        assertTrue(p[0] >= 24f && p[1] >= 24f);
        assertTrue(p[2] <= 571.001f && p[3] <= 818.001f);
        assertEquals(1.5f, (p[2] - p[0]) / (p[3] - p[1]), 0.001f);
        assertEquals(595f / 2f, (p[0] + p[2]) / 2f, 0.001f);
        assertEquals(842f / 2f, (p[1] + p[3]) / 2f, 0.001f);
    }

    @Test public void cameraCacheNamesCannotContainTraversal() {
        assertTrue(ScannerPolicy.validCaptureName("123e4567-e89b-12d3-a456-426614174000.jpg"));
        assertFalse(ScannerPolicy.validCaptureName("../secret.jpg"));
        assertFalse(ScannerPolicy.validCaptureName("123e4567-e89b-12d3-a456-426614174000.pdf"));
    }
}
