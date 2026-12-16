package com.eryos.youtuberviewer.player;

import androidx.annotation.OptIn;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.HttpDataSource;

/**
 * Utilidades para interpretar los errores del reproductor.
 */
@OptIn(markerClass = UnstableApi.class)
public final class PlaybackErrors {

    private PlaybackErrors() {
    }

    /**
     * @return true si el error es una respuesta HTTP de error del servidor de vídeo (403, 404...)
     */
    public static boolean isHttpError(PlaybackException error) {
        return error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS;
    }

    /**
     * @return Código HTTP que provocó el error o -1 si no es un error HTTP
     */
    public static int findHttpStatusCode(PlaybackException error) {
        Throwable cause = error;
        while (cause != null) {
            if (cause instanceof HttpDataSource.InvalidResponseCodeException) {
                return ((HttpDataSource.InvalidResponseCodeException) cause).responseCode;
            }
            cause = cause.getCause();
        }
        return -1;
    }

    /**
     * @return Descripción breve para el usuario y el log, por ejemplo "ERROR_CODE_IO_BAD_HTTP_STATUS (HTTP 403)"
     */
    public static String describe(PlaybackException error) {
        int statusCode = findHttpStatusCode(error);
        return statusCode > 0 ? error.getErrorCodeName() + " (HTTP " + statusCode + ")" : error.getErrorCodeName();
    }
}
