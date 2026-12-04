package com.gym.system.util;

import javafx.scene.paint.Color;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Everything the club can change on a membership card. Values are normalised on construction, so a
 * hand-edited settings file can never produce an unusable design.
 */
public record CardDesign(String clubName, String logoPath, String theme, String accent, String qrStyle,
        String qrColor, boolean showPhoto, boolean showPlan, boolean showMemberNo, boolean showValidity,
        boolean showStatus, boolean showLogoFront) {

    public static final List<String> THEMES = List.of("DARK", "LIGHT", "NAVY", "FOREST", "WINE", "BLACK");
    public static final List<String> QR_STYLES = List.of("RECTANGLE", "SQUARE", "ROUNDED", "DOTS");
    public static final String DEFAULT_QR_STYLE = "RECTANGLE";
    public static final String DEFAULT_ACCENT = "#F47721";
    public static final String DEFAULT_QR_COLOR = "#111827";
    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}");
    private static final int MAX_NAME_LENGTH = 40;

    public CardDesign {
        clubName = clubName == null ? "" : clubName.trim();
        if (clubName.length() > MAX_NAME_LENGTH) {
            clubName = clubName.substring(0, MAX_NAME_LENGTH);
        }
        logoPath = logoPath == null ? "" : logoPath.trim();
        theme = theme != null && THEMES.contains(theme) ? theme : "DARK";
        accent = isHex(accent) ? accent.toUpperCase() : DEFAULT_ACCENT;
        qrStyle = qrStyle != null && QR_STYLES.contains(qrStyle) ? qrStyle : DEFAULT_QR_STYLE;
        qrColor = isHex(qrColor) ? qrColor.toUpperCase() : DEFAULT_QR_COLOR;
    }

    public static CardDesign defaults() {
        return new CardDesign("", "", "DARK", DEFAULT_ACCENT, DEFAULT_QR_STYLE, DEFAULT_QR_COLOR,
                true, true, true, true, true, true);
    }

    public static String toHex(Color color) {
        return String.format("#%02X%02X%02X", Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255), Math.round(color.getBlue() * 255));
    }

    private static boolean isHex(String value) {
        return value != null && HEX.matcher(value).matches();
    }
}
