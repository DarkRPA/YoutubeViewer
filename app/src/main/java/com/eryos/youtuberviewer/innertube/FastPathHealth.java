package com.eryos.youtuberviewer.innertube;

/**
 * Recuerda si los streams de la vía rápida están fallando en este dispositivo. YouTube puede exigir a ciertas
 * IPs o dispositivos un token anti-bots que la vía rápida no tiene, y entonces googlevideo responde con error
 * HTTP al descargar. Tras {@value #FAILURES_TO_DISABLE} fallos se deja de intentar durante el resto de la
 * ejecución de la app, para no hacer esperar al usuario cada vez antes de recurrir a yt-dlp.
 */
public final class FastPathHealth {

    static final int FAILURES_TO_DISABLE = 2;

    private static int streamFailures;

    private FastPathHealth() {
    }

    /** Registra que un stream obtenido por la vía rápida no se ha podido descargar. */
    public static synchronized void recordStreamFailure() {
        streamFailures++;
    }

    /** @return true si la vía rápida se ha desactivado por fallos repetidos */
    public static synchronized boolean isTemporarilyDisabled() {
        return streamFailures >= FAILURES_TO_DISABLE;
    }

    /** Solo para pruebas: vuelve al estado inicial. */
    static synchronized void reset() {
        streamFailures = 0;
    }
}
