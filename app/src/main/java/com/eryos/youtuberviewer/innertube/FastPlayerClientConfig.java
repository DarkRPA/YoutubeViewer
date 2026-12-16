package com.eryos.youtuberviewer.innertube;

/**
 * Cliente de Innertube con el que se piden los streams directamente (sin yt-dlp) para los Shorts.
 * Por defecto es el cliente de la app de iOS, que en diciembre de 2026 devuelve URLs directas sin firma
 * cifrada. Se publica en {@code innertube-rules.json} ({@code fastPlayerClient}) para poder cambiarlo
 * sin actualizar la app si YouTube lo bloquea.
 */
public class FastPlayerClientConfig {

    public String clientName = "IOS";
    public String clientVersion = "20.10.4";
    public String deviceMake = "Apple";
    public String deviceModel = "iPhone16,2";
    public String osName = "iPhone";
    public String osVersion = "18.3.2.22D82";
    /** User-Agent que debe usarse tanto para la petición como para descargar el stream. */
    public String userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)";
    /** Permite desactivar remotamente la vía rápida (se usaría siempre yt-dlp). */
    public boolean enabled = true;
}
