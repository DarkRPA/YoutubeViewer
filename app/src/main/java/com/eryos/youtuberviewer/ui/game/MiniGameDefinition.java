package com.eryos.youtuberviewer.ui.game;

/**
 * Datos fijos de un minijuego del catálogo: identificador, textos y color de acento.
 */
public class MiniGameDefinition {

    private final String id;
    private final int nameRes;
    private final int instructionsRes;
    private final int accentColor;
    private final String highScoreKey;

    /**
     * @param id Identificador estable (se guarda en Ajustes y en los récords)
     * @param nameRes Nombre visible
     * @param instructionsRes Cómo se juega (una o dos frases)
     * @param accentColor Color ARGB del juego (barra de tiempo, botones…)
     * @param highScoreKey Clave de SharedPreferences de su tabla de récords
     */
    public MiniGameDefinition(String id, int nameRes, int instructionsRes, int accentColor, String highScoreKey) {
        this.id = id;
        this.nameRes = nameRes;
        this.instructionsRes = instructionsRes;
        this.accentColor = accentColor;
        this.highScoreKey = highScoreKey;
    }

    public String getId() {
        return id;
    }

    public int getNameRes() {
        return nameRes;
    }

    public int getInstructionsRes() {
        return instructionsRes;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public String getHighScoreKey() {
        return highScoreKey;
    }
}
