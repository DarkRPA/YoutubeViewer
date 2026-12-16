package com.eryos.youtuberviewer.adblock;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

/**
 * Analiza listas de filtros en formato Adblock Plus / EasyList y acumula las reglas soportadas.
 *
 * Soportado:
 * <ul>
 *     <li>{@code ||dominio^} → bloqueo de dominio completo</li>
 *     <li>{@code ||dominio/ruta}, {@code /ruta/} → reglas por patrón de URL</li>
 *     <li>{@code @@...} → excepciones (mismas formas)</li>
 *     <li>{@code ##selector} y {@code dominios##selector} → ocultación cosmética para YouTube</li>
 * </ul>
 * Se ignoran expresiones regulares, scriptlets de uBlock y filtros cosméticos avanzados.
 */
public class FilterListParser {

    private static final String[] YOUTUBE_COSMETIC_DOMAINS = {"youtube.com", "m.youtube.com", "www.youtube.com"};

    private final Set<String> blockedDomains = new HashSet<>();
    private final Set<String> allowedDomains = new HashSet<>();
    private final List<UrlPatternRule> blockedPatterns = new ArrayList<>();
    private final List<UrlPatternRule> allowedPatterns = new ArrayList<>();
    private final List<String> cosmeticSelectors = new ArrayList<>();

    /**
     * Añade todas las reglas de una lista de filtros.
     * @param listReader Lector con el contenido de la lista
     * @param domainRulesOnly Si es true solo se cargan bloqueos de dominio completo; útil para listas
     *                        genéricas enormes (EasyList) donde las reglas por patrón penalizarían el rendimiento
     * @throws IOException Si falla la lectura
     */
    public void parse(Reader listReader, boolean domainRulesOnly) throws IOException {
        BufferedReader bufferedReader = new BufferedReader(listReader);
        String rawLine;
        while ((rawLine = bufferedReader.readLine()) != null) {
            parseLine(rawLine.trim(), domainRulesOnly);
        }
    }

    /**
     * Interpreta una única línea de la lista.
     * @param line Línea sin espacios al inicio o final
     * @param domainRulesOnly Ver {@link #parse(Reader, boolean)}
     */
    void parseLine(String line, boolean domainRulesOnly) {
        if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) return;

        if (line.contains("##")) {
            if (!domainRulesOnly) parseCosmeticRule(line);
            return;
        }
        if (line.contains("#@#") || line.contains("#?#") || line.contains("#$#")) return;

        boolean isException = line.startsWith("@@");
        String filter = isException ? line.substring(2) : line;

        // Las expresiones regulares no se soportan
        if (filter.startsWith("/") && filter.endsWith("/") && filter.length() > 1) return;

        String filterWithoutOptions = removeOptions(filter);
        if (filterWithoutOptions == null || filterWithoutOptions.isEmpty()) return;

        String plainDomain = extractPlainDomain(filterWithoutOptions);
        if (plainDomain != null) {
            if (isException) allowedDomains.add(plainDomain);
            else blockedDomains.add(plainDomain);
            return;
        }
        if (domainRulesOnly) return;

        UrlPatternRule patternRule = UrlPatternRule.fromFilterText(filterWithoutOptions);
        if (patternRule == null) return;
        if (isException) allowedPatterns.add(patternRule);
        else blockedPatterns.add(patternRule);
    }

    /**
     * Quita la sección {@code $opciones} del filtro. Los filtros limitados a otros dominios
     * ({@code domain=}) se descartan porque no aplican a YouTube de forma fiable.
     * @param filter Filtro original
     * @return Filtro sin opciones o null si debe descartarse
     */
    private String removeOptions(String filter) {
        int optionsStart = filter.lastIndexOf('$');
        if (optionsStart < 0) return filter;
        String options = filter.substring(optionsStart + 1);
        if (options.contains("domain=") && !options.contains("youtube.com")) return null;
        if (options.contains("redirect") || options.contains("csp=") || options.contains("removeparam")) return null;
        return filter.substring(0, optionsStart);
    }

    /**
     * @param filter Filtro sin opciones
     * @return El dominio si el filtro tiene la forma {@code ||dominio^} o {@code ||dominio}, null en otro caso
     */
    private String extractPlainDomain(String filter) {
        if (!filter.startsWith("||")) return null;
        String body = filter.substring(2);
        if (body.endsWith("^")) body = body.substring(0, body.length() - 1);
        if (body.isEmpty()) return null;
        for (int index = 0; index < body.length(); index++) {
            char character = body.charAt(index);
            boolean validDomainChar = Character.isLetterOrDigit(character) || character == '.' || character == '-';
            if (!validDomainChar) return null;
        }
        return body.toLowerCase(Locale.ROOT);
    }

    /**
     * Guarda los selectores cosméticos genéricos o los dirigidos explícitamente a YouTube.
     * @param line Línea con {@code ##}
     */
    private void parseCosmeticRule(String line) {
        int separator = line.indexOf("##");
        String domainsPart = line.substring(0, separator);
        String selector = line.substring(separator + 2);
        if (selector.isEmpty() || selector.startsWith("+js(") || selector.contains(":-abp-")) return;
        if (selector.contains(":has-text(") || selector.contains(":upward(") || selector.contains(":xpath(")) return;

        if (domainsPart.isEmpty() || targetsYoutube(domainsPart)) {
            cosmeticSelectors.add(selector);
        }
    }

    private boolean targetsYoutube(String domainsPart) {
        for (String domain : domainsPart.split(",")) {
            for (String youtubeDomain : YOUTUBE_COSMETIC_DOMAINS) {
                if (domain.trim().equals(youtubeDomain)) return true;
            }
        }
        return false;
    }

    /**
     * Construye el motor de bloqueo con todas las reglas acumuladas hasta el momento.
     * @return Motor inmutable listo para consultar
     */
    public AdBlockEngine buildEngine() {
        return new AdBlockEngine(blockedDomains, allowedDomains, blockedPatterns, allowedPatterns);
    }

    /**
     * @return Selectores CSS cosméticos acumulados
     */
    public List<String> getCosmeticSelectors() {
        return cosmeticSelectors;
    }
}
