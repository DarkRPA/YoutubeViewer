package com.eryos.youtuberviewer.ui.game.core;

/**
 * Colores comunes de los minijuegos (ARGB), basados en la paleta morada de la app.
 * Sin dependencias de Android para que la lógica también pueda usarlos (por ejemplo, el color de las partículas).
 */
public final class GamePalette {

    public static final int BACKGROUND_TOP = 0xFF0F0B1A;
    public static final int BACKGROUND_BOTTOM = 0xFF241446;
    public static final int SURFACE = 0xFF2A1F4A;
    public static final int SURFACE_LIGHT = 0xFF3B2D66;
    public static final int PURPLE = 0xFF8B5CF6;
    public static final int PURPLE_LIGHT = 0xFFC084FC;
    public static final int PURPLE_DARK = 0xFF5B21B6;
    public static final int PINK = 0xFFF472B6;
    public static final int GOLD = 0xFFFBBF24;
    public static final int ORANGE = 0xFFFB923C;
    public static final int RED = 0xFFEF4444;
    public static final int CYAN = 0xFF22D3EE;
    public static final int GREEN = 0xFF34D399;
    public static final int BLUE = 0xFF60A5FA;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int TEXT_DIM = 0xCCFFFFFF;
    public static final int TEXT_FAINT = 0x88FFFFFF;
    public static final int SHADOW = 0x66000000;

    private GamePalette() {
    }

    /**
     * Mezcla dos colores.
     * @param fraction 0 = solo {@code from}, 1 = solo {@code to}
     */
    public static int blend(int from, int to, float fraction) {
        float clamped = Math.max(0f, Math.min(1f, fraction));
        int alpha = mixChannel(from >>> 24, to >>> 24, clamped);
        int red = mixChannel((from >> 16) & 0xFF, (to >> 16) & 0xFF, clamped);
        int green = mixChannel((from >> 8) & 0xFF, (to >> 8) & 0xFF, clamped);
        int blue = mixChannel(from & 0xFF, to & 0xFF, clamped);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    /** @return El color aclarado hacia blanco */
    public static int lighten(int color, float fraction) {
        return blend(color, WHITE | (color & 0xFF000000), fraction);
    }

    /** @return El color oscurecido hacia negro */
    public static int darken(int color, float fraction) {
        return blend(color, color & 0xFF000000, fraction);
    }

    /** @return El mismo color con otra opacidad (0-255) */
    public static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
    }

    private static int mixChannel(int from, int to, float fraction) {
        return Math.round(from + (to - from) * fraction);
    }
}
