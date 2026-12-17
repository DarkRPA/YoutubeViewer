package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.MiniGame;

/**
 * Utilidades comunes a los tests de los minijuegos: área fija de 1000×1000 y avance por fotogramas de 16 ms.
 */
final class GameTestSupport {

    static final float AREA_SIZE = 1000f;
    static final long FRAME_MILLIS = 16;

    private GameTestSupport() {
    }

    /** Prepara el área y empieza la partida. */
    static <T extends MiniGame> T start(T game) {
        game.setArea(AREA_SIZE, AREA_SIZE);
        game.start();
        return game;
    }

    /** Avanza el tiempo sin tocar la pantalla (o hasta que la partida acabe). */
    static void advance(MiniGame game, long millis) {
        for (long played = 0; played < millis && !game.isOver(); played += FRAME_MILLIS) {
            game.update(FRAME_MILLIS);
        }
    }

    /** @return true si la partida termina sola, sin tocar, antes de {@code limitMillis} */
    static boolean endsWithoutInput(MiniGame game, long limitMillis) {
        advance(game, limitMillis);
        return game.isOver();
    }

    /** Toque completo (bajar y levantar) en un punto. */
    static void tap(MiniGame game, float x, float y) {
        game.onPointerDown(x, y);
        game.onPointerUp(x, y);
    }
}
