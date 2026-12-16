package com.eryos.youtuberviewer.browser;

import android.net.Uri;

/**
 * Utilidades para reconocer y construir URLs de YouTube.
 */
public final class YoutubeUrls {

    public static final String MOBILE_HOME_URL = "https://m.youtube.com/";

    private YoutubeUrls() {
    }

    /**
     * Indica si la URL pertenece a un dominio que la aplicación debe mostrar dentro del WebView
     * (YouTube y el login de Google). El resto de enlaces se abren en el navegador del sistema.
     * @param url URL a comprobar
     * @return true si debe permanecer dentro de la aplicación
     */
    public static boolean isInternalUrl(Uri url) {
        String host = url.getHost();
        if (host == null) return false;
        return host.endsWith("youtube.com")
                || host.equals("youtu.be")
                || host.endsWith("accounts.google.com")
                || host.endsWith("accounts.youtube.com")
                || isGoogleAccountsPath(host, url.getPath());
    }

    private static boolean isGoogleAccountsPath(String host, String path) {
        return host.endsWith("google.com") && path != null && path.startsWith("/accounts");
    }

    /**
     * Extrae el identificador de vídeo de una URL de reproducción de YouTube.
     * Soporta /watch?v=ID, /shorts/ID y youtu.be/ID.
     * @param url URL a analizar
     * @return El identificador del vídeo o null si la URL no es de reproducción
     */
    public static String extractVideoId(Uri url) {
        String host = url.getHost();
        String path = url.getPath();
        if (host == null || path == null) return null;

        if (host.equals("youtu.be") && path.length() > 1) {
            return path.substring(1);
        }
        if (!host.endsWith("youtube.com")) return null;

        if (path.equals("/watch")) {
            return url.getQueryParameter("v");
        }
        if (path.startsWith("/shorts/")) {
            String shortId = path.substring("/shorts/".length());
            return shortId.isEmpty() ? null : shortId;
        }
        return null;
    }

    /**
     * Construye la URL canónica de reproducción para un identificador de vídeo.
     * @param videoId Identificador del vídeo
     * @return URL https://www.youtube.com/watch?v=ID
     */
    public static String buildWatchUrl(String videoId) {
        return "https://www.youtube.com/watch?v=" + videoId;
    }

    /**
     * @param videoId Identificador del vídeo
     * @return URL de reproducción en la web móvil (la que se muestra en el WebView)
     */
    public static String buildMobileWatchUrl(String videoId) {
        return "https://m.youtube.com/watch?v=" + videoId;
    }
}
