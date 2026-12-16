package com.eryos.youtuberviewer.player;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Detecta cortes repetidos durante la reproducción (el vídeo se queda cargando después de haber empezado).
 * Si hay {@value #REBUFFERS_TO_DOWNGRADE} cortes en menos de {@value #WINDOW_MILLIS} ms, la calidad automática
 * debe bajar un escalón. No depende de Android para poder probarla.
 */
public class RebufferDetector {

    static final int REBUFFERS_TO_DOWNGRADE = 2;
    static final long WINDOW_MILLIS = 60_000;

    private final Deque<Long> recentRebuffers = new ArrayDeque<>();

    /**
     * Registra un corte.
     * @param nowMillis Momento actual
     * @return true si hay que bajar la calidad (el historial se vacía para volver a empezar a contar)
     */
    public boolean registerRebuffer(long nowMillis) {
        recentRebuffers.addLast(nowMillis);
        while (!recentRebuffers.isEmpty() && nowMillis - recentRebuffers.peekFirst() > WINDOW_MILLIS) {
            recentRebuffers.removeFirst();
        }
        if (recentRebuffers.size() >= REBUFFERS_TO_DOWNGRADE) {
            recentRebuffers.clear();
            return true;
        }
        return false;
    }

    /** Olvida los cortes registrados (al cambiar de vídeo o de calidad a mano). */
    public void reset() {
        recentRebuffers.clear();
    }
}
