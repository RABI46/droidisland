package com.droidisland.app.island.quicktools.library;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Pure size, cache identity and format guards shared by the scanner UI and tests. */
final class ScannerPolicy {
    private ScannerPolicy() {}

    static final int MAX_FILE_BYTES = 16 * 1024 * 1024;
    static final int MAX_EDGE = 2600;
    static final int MAX_PIXELS = 6_000_000;
    private static final int MAX_QR_BYTES = 16 * 1024;
    private static final Pattern CAPTURE_NAME =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.jpg");

    static int[] sampleSize(int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid image dimensions");
        double scale = Math.min(1.0, Math.min(
                MAX_EDGE / (double) Math.max(width, height),
                Math.sqrt(MAX_PIXELS / ((double) width * height))));
        return new int[]{Math.max(1, (int) Math.floor(width * scale)),
                Math.max(1, (int) Math.floor(height * scale))};
    }

    /** Reject the entire input on overflow; never decode an incomplete file. */
    static byte[] readBounded(InputStream input, int limit) throws IOException {
        if (input == null || limit <= 0 || limit > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("Invalid bounded read");
        }
        ByteArrayOutputStream result = new ByteArrayOutputStream(Math.min(limit, 64 * 1024));
        byte[] buffer = new byte[8192];
        int total = 0;
        for (;;) {
            int readSize = Math.min(buffer.length, limit - total + 1);
            int count = input.read(buffer, 0, readSize);
            if (count < 0) break;
            if (count == 0) {
                int next = input.read();
                if (next < 0) break;
                if (total == limit) throw new IOException("Image exceeds limit");
                result.write(next);
                total++;
            } else {
                if (count > limit - total) throw new IOException("Image exceeds limit");
                result.write(buffer, 0, count);
                total += count;
            }
        }
        return result.toByteArray();
    }

    static boolean validQrPayload(String text) {
        return text != null && !text.trim().isEmpty() && text.indexOf('\0') < 0 &&
                text.length() <= MAX_QR_BYTES &&
                text.getBytes(StandardCharsets.UTF_8).length <= MAX_QR_BYTES;
    }

    /** Center one image on a portrait document page, preserving aspect ratio. */
    static float[] fitPage(int width, int height, int pageWidth, int pageHeight, int margin) {
        if (width <= 0 || height <= 0 || pageWidth <= 0 || pageHeight <= 0 ||
                margin < 0 || (long) margin * 2 >= Math.min(pageWidth, pageHeight)) {
            throw new IllegalArgumentException("Invalid page size");
        }
        double scale = Math.min((pageWidth - margin * 2) / (double) width,
                (pageHeight - margin * 2) / (double) height);
        float w = (float) (width * scale), h = (float) (height * scale);
        return new float[]{(pageWidth - w) / 2f, (pageHeight - h) / 2f,
                (pageWidth + w) / 2f, (pageHeight + h) / 2f};
    }

    static boolean validCaptureName(String name) {
        return name != null && CAPTURE_NAME.matcher(name).matches();
    }
}
