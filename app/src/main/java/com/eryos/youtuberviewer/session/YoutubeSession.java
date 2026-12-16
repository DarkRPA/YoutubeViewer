package com.eryos.youtuberviewer.session;

import android.webkit.CookieManager;

/**
 * Acceso a la sesión de YouTube del usuario. La sesión vive en las cookies del {@link CookieManager}
 * (se crean al iniciar sesión en {@link LoginActivity}) y se reutilizan para Innertube y yt-dlp.
 */
public final class YoutubeSession {

    public static final String YOUTUBE_ORIGIN = "https://www.youtube.com";
    private static final String SAPISID_COOKIE = "SAPISID";
    private static final String SECURE_SAPISID_COOKIE = "__Secure-3PAPISID";

    private YoutubeSession() {
    }

    /**
     * @return Cabecera {@code Cookie} completa para youtube.com o cadena vacía si no hay cookies
     */
    public static String getCookieHeader() {
        String cookies = CookieManager.getInstance().getCookie(YOUTUBE_ORIGIN);
        return cookies == null ? "" : cookies;
    }

    /**
     * @return true si hay una sesión de Google iniciada (existe la cookie SAPISID)
     */
    public static boolean isLoggedIn() {
        return getSapisid() != null;
    }

    /**
     * @return Valor de la cookie SAPISID (necesaria para firmar las peticiones autenticadas) o null
     */
    public static String getSapisid() {
        String cookieHeader = getCookieHeader();
        String sapisid = findCookieValue(cookieHeader, SAPISID_COOKIE);
        if (sapisid != null) return sapisid;
        return findCookieValue(cookieHeader, SECURE_SAPISID_COOKIE);
    }

    /**
     * Cierra la sesión borrando todas las cookies del WebView.
     */
    public static void logout() {
        CookieManager.getInstance().removeAllCookies(null);
        CookieManager.getInstance().flush();
    }

    /**
     * Busca el valor de una cookie en una cabecera {@code Cookie}.
     * @param cookieHeader Cabecera con pares {@code nombre=valor} separados por {@code ;}
     * @param cookieName Nombre exacto de la cookie
     * @return Valor o null si no existe
     */
    static String findCookieValue(String cookieHeader, String cookieName) {
        for (String cookiePair : cookieHeader.split(";")) {
            int separator = cookiePair.indexOf('=');
            if (separator <= 0) continue;
            if (cookiePair.substring(0, separator).trim().equals(cookieName)) {
                return cookiePair.substring(separator + 1).trim();
            }
        }
        return null;
    }
}
