package com.eryos.youtuberviewer.adblock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

/**
 * Motor de decisión del AdBlock: indica si una petición de red debe bloquearse.
 * Es inmutable y seguro para usar desde varios hilos a la vez.
 */
public class AdBlockEngine {

    private final Set<String> blockedDomains;
    private final Set<String> allowedDomains;
    private final List<UrlPatternRule> blockedPatterns;
    private final List<UrlPatternRule> allowedPatterns;

    public AdBlockEngine(Set<String> blockedDomains, Set<String> allowedDomains,
                         List<UrlPatternRule> blockedPatterns, List<UrlPatternRule> allowedPatterns) {
        this.blockedDomains = new HashSet<>(blockedDomains);
        this.allowedDomains = new HashSet<>(allowedDomains);
        this.blockedPatterns = new ArrayList<>(blockedPatterns);
        this.allowedPatterns = new ArrayList<>(allowedPatterns);
    }

    /**
     * @return Un motor sin reglas que no bloquea nada (usado mientras se cargan las listas)
     */
    public static AdBlockEngine createEmpty() {
        return new AdBlockEngine(new HashSet<String>(), new HashSet<String>(),
                new ArrayList<UrlPatternRule>(), new ArrayList<UrlPatternRule>());
    }

    /**
     * Decide si la petición debe bloquearse. Las excepciones tienen prioridad sobre los bloqueos.
     * @param host Host de la petición
     * @param url URL completa de la petición
     * @return true si debe bloquearse
     */
    public boolean shouldBlock(String host, String url) {
        if (host == null || url == null) return false;
        String lowerCaseHost = host.toLowerCase(Locale.ROOT);
        String lowerCaseUrl = url.toLowerCase(Locale.ROOT);

        if (isAllowed(lowerCaseHost, lowerCaseUrl)) return false;
        if (DomainMatcher.hostOrParentInSet(lowerCaseHost, blockedDomains)) return true;
        return matchesAnyPattern(blockedPatterns, lowerCaseHost, lowerCaseUrl);
    }

    private boolean isAllowed(String lowerCaseHost, String lowerCaseUrl) {
        if (DomainMatcher.hostOrParentInSet(lowerCaseHost, allowedDomains)) return true;
        return matchesAnyPattern(allowedPatterns, lowerCaseHost, lowerCaseUrl);
    }

    private boolean matchesAnyPattern(List<UrlPatternRule> rules, String lowerCaseHost, String lowerCaseUrl) {
        for (UrlPatternRule rule : rules) {
            if (rule.matches(lowerCaseHost, lowerCaseUrl)) return true;
        }
        return false;
    }

    /**
     * @return Número total de reglas de bloqueo cargadas (para mostrar en Ajustes)
     */
    public int getBlockingRuleCount() {
        return blockedDomains.size() + blockedPatterns.size();
    }
}
