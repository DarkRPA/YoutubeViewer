package com.eryos.youtuberviewer.ui.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Tabla de las mejores puntuaciones del minijuego (de mayor a menor), serializable a texto
 * para guardarla en SharedPreferences.
 */
public class HighScoreTable {

    public static final int MAX_ENTRIES = 5;
    private static final String SEPARATOR = ",";

    private final List<Integer> scores = new ArrayList<>();

    /**
     * @param serialized Texto guardado ("120,80,45") o null/vacío
     * @return Tabla reconstruida (se ignoran valores no válidos)
     */
    public static HighScoreTable fromSerialized(String serialized) {
        HighScoreTable table = new HighScoreTable();
        if (serialized == null || serialized.trim().isEmpty()) return table;
        for (String part : serialized.split(SEPARATOR)) {
            try {
                table.scores.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException invalidEntry) {
                // Entrada corrupta: se descarta
            }
        }
        table.sortAndTrim();
        return table;
    }

    /**
     * Registra la puntuación de una partida terminada.
     * @param score Puntos obtenidos
     * @return Posición en la tabla (1 = récord) o -1 si no entra entre las mejores
     */
    public int add(int score) {
        if (score <= 0) return -1;
        scores.add(score);
        sortAndTrim();
        int index = scores.indexOf(score);
        return index < 0 ? -1 : index + 1;
    }

    /** @return La mejor puntuación o 0 si no hay ninguna */
    public int getBest() {
        return scores.isEmpty() ? 0 : scores.get(0);
    }

    /** @return Copia de las puntuaciones de mayor a menor */
    public List<Integer> getScores() {
        return new ArrayList<>(scores);
    }

    /** @return Texto para guardar */
    public String serialize() {
        StringBuilder text = new StringBuilder();
        for (Integer score : scores) {
            if (text.length() > 0) text.append(SEPARATOR);
            text.append(score);
        }
        return text.toString();
    }

    private void sortAndTrim() {
        Collections.sort(scores, Collections.<Integer>reverseOrder());
        while (scores.size() > MAX_ENTRIES) scores.remove(scores.size() - 1);
    }
}
