package com.eryos.youtuberviewer.player;

/**
 * Reglas del "modo conexión lenta". En ese modo se limita la calidad a {@value #SLOW_MAX_RESOLUTION}p y el
 * reproductor acumula más búfer antes de reanudar tras un corte, para que se detenga menos veces.
 */
public final class ConnectionPolicy {

    public static final String MODE_OFF = "off";
    public static final String MODE_AUTOMATIC = "auto";
    public static final String MODE_ALWAYS = "always";

    /** Resolución máxima en modo conexión lenta. */
    public static final int SLOW_MAX_RESOLUTION = 480;
    /** Ancho de banda de bajada estimado por Android por debajo del cual se considera lenta (kbit/s). */
    static final int SLOW_DOWNSTREAM_KBPS = 5000;

    private ConnectionPolicy() {
    }

    /**
     * @param mode Modo configurado en Ajustes
     * @param downstreamKbps Estimación de Android del ancho de banda de bajada, o 0 si se desconoce
     * @return true si deben aplicarse los ajustes de conexión lenta
     */
    public static boolean isSlowConnection(String mode, int downstreamKbps) {
        if (MODE_ALWAYS.equals(mode)) return true;
        if (MODE_OFF.equals(mode)) return false;
        return downstreamKbps > 0 && downstreamKbps < SLOW_DOWNSTREAM_KBPS;
    }

    /**
     * @param configuredMaxResolution Resolución máxima de Ajustes
     * @param slowConnection Si está activo el modo conexión lenta
     * @return Resolución máxima para la calidad automática
     */
    public static int automaticMaxResolution(int configuredMaxResolution, boolean slowConnection) {
        return slowConnection ? Math.min(configuredMaxResolution, SLOW_MAX_RESOLUTION) : configuredMaxResolution;
    }
}
