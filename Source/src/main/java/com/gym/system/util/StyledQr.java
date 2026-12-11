package com.gym.system.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.Map;

/**
 * Draws a QR code with the same data as {@link QrCodeService} but with a chosen module shape
 * (rectangle, square, rounded or dots). It always draws on a white background; the position markers keep a solid
 * shape so scanners still lock onto the code. Must be called on the JavaFX thread.
 */
public final class StyledQr {
    private static final int QUIET_ZONE = 4;
    private static final int FINDER = 7;
    /** Share of a module cell covered by a rectangle module (full height, narrower than the cell). */
    private static final double RECTANGLE_WIDTH = 0.74;
    private static final Color FALLBACK = Color.web("#111827");

    private StyledQr() {
    }

    public static WritableImage render(String value, int targetSize, String style, Color dark)
            throws WriterException {
        if (value == null || value.isBlank() || targetSize < 64) {
            throw new IllegalArgumentException("A QR value and an image size of at least 64 are required.");
        }
        BitMatrix matrix = new QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, 0, 0,
                Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.Q));
        int modules = matrix.getWidth();
        int cell = Math.max(2, targetSize / modules);
        double pixels = (double) modules * cell;
        Color color = safeDark(dark);

        Canvas canvas = new Canvas(pixels, pixels);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(Color.WHITE);
        g.fillRect(0, 0, pixels, pixels);
        g.setFill(color);

        boolean dots = "DOTS".equals(style);
        boolean rectangle = "RECTANGLE".equals(style);
        boolean square = !dots && !rectangle && !"ROUNDED".equals(style);
        for (int y = QUIET_ZONE; y < modules - QUIET_ZONE; y++) {
            for (int x = QUIET_ZONE; x < modules - QUIET_ZONE; x++) {
                if (!matrix.get(x, y) || insideFinder(x, y, modules)) {
                    continue;
                }
                double left = (double) x * cell;
                double top = (double) y * cell;
                if (dots) {
                    double diameter = cell * 0.88;
                    g.fillOval(left + (cell - diameter) / 2, top + (cell - diameter) / 2, diameter, diameter);
                } else if (rectangle) {
                    double width = cell * RECTANGLE_WIDTH;
                    g.fillRect(left + (cell - width) / 2, top, width, cell);
                } else if (square) {
                    g.fillRect(left, top, cell, cell);
                } else {
                    g.fillRoundRect(left, top, cell, cell, cell * 0.7, cell * 0.7);
                }
            }
        }
        double radius = square || rectangle ? 0 : cell * 2.0;
        int far = modules - QUIET_ZONE - FINDER;
        drawFinder(g, QUIET_ZONE, QUIET_ZONE, cell, radius, color);
        drawFinder(g, far, QUIET_ZONE, cell, radius, color);
        drawFinder(g, QUIET_ZONE, far, cell, radius, color);

        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.WHITE);
        return canvas.snapshot(parameters, null);
    }

    /** WCAG contrast ratio between two colours (1 to 21). */
    public static double contrast(Color first, Color second) {
        double a = luminance(first);
        double b = luminance(second);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    /** True when the colour is dark enough on white for reliable scanning. */
    public static boolean isScannable(Color color) {
        return contrast(color, Color.WHITE) >= 4.5;
    }

    /** The colour itself when scannable, otherwise a safe dark fallback. */
    public static Color safeDark(Color color) {
        return color != null && isScannable(color) ? color : FALLBACK;
    }

    private static boolean insideFinder(int x, int y, int modules) {
        int low = QUIET_ZONE;
        int high = modules - QUIET_ZONE - FINDER;
        boolean top = y < low + FINDER;
        boolean left = x < low + FINDER;
        return (top && left) || (top && x >= high) || (left && y >= high);
    }

    private static void drawFinder(GraphicsContext g, int column, int row, int cell, double radius, Color color) {
        double x = (double) column * cell;
        double y = (double) row * cell;
        g.setFill(color);
        g.fillRoundRect(x, y, FINDER * cell, FINDER * cell, radius, radius);
        g.setFill(Color.WHITE);
        g.fillRoundRect(x + cell, y + cell, (FINDER - 2) * cell, (FINDER - 2) * cell, radius * 0.7, radius * 0.7);
        g.setFill(color);
        g.fillRoundRect(x + 2.0 * cell, y + 2.0 * cell, (FINDER - 4) * cell, (FINDER - 4) * cell,
                radius * 0.5, radius * 0.5);
    }

    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private static double linear(double channel) {
        return channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }
}
