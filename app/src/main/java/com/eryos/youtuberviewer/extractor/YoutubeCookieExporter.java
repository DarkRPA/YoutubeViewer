package com.eryos.youtuberviewer.extractor;

import android.content.Context;
import android.webkit.CookieManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Exporta las cookies de la sesión de YouTube del WebView al formato Netscape que entiende yt-dlp
 * ({@code --cookies}). Así yt-dlp ve la misma cuenta que el usuario: vídeos con restricción de edad,
 * de miembros y, si la cuenta es Premium, los formatos de bitrate mejorado.
 */
public final class YoutubeCookieExporter {

    private static final String YOUTUBE_URL = "https://www.youtube.com";
    private static final String COOKIE_DOMAIN = ".youtube.com";
    private static final String COOKIE_FILE_NAME = "youtube-cookies.txt";

    private YoutubeCookieExporter() {
    }

    /**
     * Escribe el fichero de cookies en el directorio privado de la app.
     * @param context Contexto de la aplicación
     * @return Fichero generado o null si no hay sesión iniciada
     * @throws IOException Si falla la escritura
     */
    public static File exportToNetscapeFile(Context context) throws IOException {
        String cookieHeader = CookieManager.getInstance().getCookie(YOUTUBE_URL);
        if (cookieHeader == null || cookieHeader.trim().isEmpty()) return null;

        long expirationEpochSeconds = TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis()) + TimeUnit.DAYS.toSeconds(30);
        StringBuilder netscapeContent = new StringBuilder("# Netscape HTTP Cookie File\n");
        for (String cookiePair : cookieHeader.split(";")) {
            int separator = cookiePair.indexOf('=');
            if (separator <= 0) continue;
            String name = cookiePair.substring(0, separator).trim();
            String value = cookiePair.substring(separator + 1).trim();
            netscapeContent.append(COOKIE_DOMAIN).append('\t')
                    .append("TRUE").append('\t')
                    .append('/').append('\t')
                    .append("TRUE").append('\t')
                    .append(expirationEpochSeconds).append('\t')
                    .append(name).append('\t')
                    .append(value).append('\n');
        }

        File cookieFile = new File(context.getNoBackupFilesDir(), COOKIE_FILE_NAME);
        try (OutputStream output = new FileOutputStream(cookieFile)) {
            output.write(netscapeContent.toString().getBytes(StandardCharsets.UTF_8));
        }
        return cookieFile;
    }
}
