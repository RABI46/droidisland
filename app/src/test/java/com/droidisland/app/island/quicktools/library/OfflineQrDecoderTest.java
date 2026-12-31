package com.droidisland.app.island.quicktools.library;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class OfflineQrDecoderTest {
    @Test public void actualQrCodeDecodesLocally() throws Exception {
        String expected = "DroidIsland hors ligne";
        BitMatrix qr = new QRCodeWriter().encode(expected, BarcodeFormat.QR_CODE, 240, 240);
        int[] pixels = new int[240 * 240];
        for (int y = 0; y < 240; y++) {
            for (int x = 0; x < 240; x++) {
                pixels[y * 240 + x] = qr.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
            }
        }
        assertEquals(expected, OfflineQrDecoder.decode(240, 240, pixels));
    }

    @Test public void plainImageIsNotMistakenForCode() {
        int[] pixels = new int[200 * 200];
        Arrays.fill(pixels, 0xFFFFFFFF);
        assertNull(OfflineQrDecoder.decode(200, 200, pixels));
    }

    @Test public void invalidPixelDimensionsReturnNoCode() {
        assertNull(OfflineQrDecoder.decode(100, 100, new int[3]));
    }
}
