package com.droidisland.app.island.quicktools.library;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.util.EnumMap;
import java.util.Map;

/** Pure offline QR extraction: returns only decoded text, never interprets or executes it. */
final class OfflineQrDecoder {
    private OfflineQrDecoder() {}

    static String decode(int width, int height, int[] pixels) {
        long count = (long) width * height;
        if (width <= 0 || height <= 0 || pixels == null || count != pixels.length
                || count > ScannerPolicy.MAX_PIXELS ||
                Math.max(width, height) > ScannerPolicy.MAX_EDGE) return null;
        RGBLuminanceSource source = new RGBLuminanceSource(width, height, pixels);
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        QRCodeReader reader = new QRCodeReader();
        for (boolean inverted : new boolean[]{false, true}) {
            try {
                Result result = reader.decode(new BinaryBitmap(new HybridBinarizer(
                        inverted ? source.invert() : source)), hints);
                String text = result.getText();
                return ScannerPolicy.validQrPayload(text) ? text : null;
            } catch (ReaderException notFound) {
                // Inverted black/white codes are common; try once before reporting no QR.
            } finally {
                reader.reset();
            }
        }
        return null;
    }
}
