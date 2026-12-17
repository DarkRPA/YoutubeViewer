package com.eryos.youtuberviewer.ui.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Decide qué minijuego se muestra: el fijado en Ajustes o uno al azar distinto del último.
 */
public class MiniGameSelector {

    /** Valor del ajuste que indica selección aleatoria. */
    public static final String CHOICE_RANDOM = "random";

    private final Random random;

    public MiniGameSelector(Random random) {
        this.random = random;
    }

    /**
     * @param choice Valor del ajuste ({@link #CHOICE_RANDOM} o el id de un juego)
     * @param lastPlayedId Último juego mostrado (para no repetirlo) o null
     * @param availableIds Ids del catálogo
     * @return Id del juego a mostrar
     */
    public String choose(String choice, String lastPlayedId, List<String> availableIds) {
        if (choice != null && !CHOICE_RANDOM.equals(choice) && availableIds.contains(choice)) return choice;
        return chooseRandomExcept(lastPlayedId, availableIds);
    }

    /**
     * @param excludedId Juego que no debe salir (el actual) o null
     * @return Un id al azar distinto de {@code excludedId} (salvo que sea el único)
     */
    public String chooseRandomExcept(String excludedId, List<String> availableIds) {
        List<String> candidates = new ArrayList<>(availableIds);
        if (candidates.size() > 1) candidates.remove(excludedId);
        return candidates.get(random.nextInt(candidates.size()));
    }
}
