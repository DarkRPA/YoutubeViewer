package com.eryos.youtuberviewer.ui.game.core;

/**
 * Sucesos de una partida que el anfitrión convierte en sonido, vibración y efectos.
 */
public enum GameEvent {
    /** Acierto normal (sonido "pop", más agudo cuanto mayor es el combo). */
    POSITIVE,
    /** Acierto especial o con premio extra. */
    BONUS,
    /** Fallo: se pierde una vida, tiempo o puntos. */
    NEGATIVE,
    /** Se recupera una vida. */
    LIFE_GAINED,
    /** Suceso llamativo propio del juego (cambio de nivel, modo especial…). */
    SPECIAL,
    /** Solo un tono (sin vibración), más agudo cuanto mayor sea {@code MiniGame.getComboLevel()}. */
    TONE,
    /** La partida ha terminado. */
    GAME_OVER
}
