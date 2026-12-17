package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GamePalette;

/**
 * Colores de los símbolos de "Parejas" (compartidos por la lógica, para las partículas, y por el renderer).
 * Símbolos: 0 círculo, 1 cuadrado, 2 triángulo, 3 estrella, 4 rombo, 5 corazón.
 */
public final class PairsSymbols {

    private static final int[] COLORS = {
            GamePalette.CYAN, GamePalette.GREEN, GamePalette.GOLD, GamePalette.PURPLE_LIGHT, GamePalette.ORANGE, GamePalette.PINK
    };

    private PairsSymbols() {
    }

    public static int colorOf(int symbol) {
        return COLORS[symbol % COLORS.length];
    }
}
