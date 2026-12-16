package com.eryos.youtuberviewer.adblock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Regla de red basada en patrón de URL (subconjunto de la sintaxis Adblock Plus).
 * Ejemplos: {@code ||youtube.com/pagead/}, {@code /api/stats/ads}, {@code ||example.com/ads/*.js}.
 * El comodín {@code *} se admite; el separador {@code ^} se trata como fin de segmento.
 */
public class UrlPatternRule {

    private final String anchoredHost;
    private final List<String> orderedSegments;

    /**
     * @param anchoredHost Host al que está anclada la regla (formato {@code ||host}) o null si es genérica
     * @param orderedSegments Fragmentos de texto que deben aparecer en la URL en este orden
     */
    public UrlPatternRule(String anchoredHost, List<String> orderedSegments) {
        this.anchoredHost = anchoredHost;
        this.orderedSegments = orderedSegments;
    }

    /**
     * Construye una regla a partir del texto del filtro, ya sin opciones ({@code $...}).
     * @param filterText Texto del filtro
     * @return La regla o null si el filtro está vacío o no es soportado
     */
    public static UrlPatternRule fromFilterText(String filterText) {
        String pattern = filterText;
        String host = null;

        if (pattern.startsWith("||")) {
            pattern = pattern.substring(2);
            int hostEnd = findHostEnd(pattern);
            host = pattern.substring(0, hostEnd).toLowerCase(Locale.ROOT);
            pattern = pattern.substring(hostEnd);
            if (host.isEmpty() || host.contains("*")) return null;
        } else if (pattern.startsWith("|")) {
            pattern = pattern.substring(1);
        }
        if (pattern.endsWith("|")) {
            pattern = pattern.substring(0, pattern.length() - 1);
        }

        List<String> segments = new ArrayList<>();
        for (String piece : pattern.split("[*^]")) {
            if (!piece.isEmpty()) segments.add(piece.toLowerCase(Locale.ROOT));
        }
        if (host == null && segments.isEmpty()) return null;
        return new UrlPatternRule(host, segments);
    }

    private static int findHostEnd(String pattern) {
        for (int index = 0; index < pattern.length(); index++) {
            char character = pattern.charAt(index);
            if (character == '/' || character == '^' || character == '?' || character == ':') return index;
        }
        return pattern.length();
    }

    /**
     * @param host Host de la petición en minúsculas
     * @param lowerCaseUrl URL completa de la petición en minúsculas
     * @return true si la petición coincide con la regla
     */
    public boolean matches(String host, String lowerCaseUrl) {
        int searchFrom = 0;
        if (anchoredHost != null) {
            if (!DomainMatcher.isSameOrSubdomain(host, anchoredHost)) return false;
            int hostPosition = lowerCaseUrl.indexOf(anchoredHost);
            searchFrom = hostPosition + anchoredHost.length();
        }
        for (String segment : orderedSegments) {
            int foundAt = lowerCaseUrl.indexOf(segment, searchFrom);
            if (foundAt < 0) return false;
            searchFrom = foundAt + segment.length();
        }
        return true;
    }
}
