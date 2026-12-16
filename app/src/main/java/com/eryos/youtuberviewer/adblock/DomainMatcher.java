package com.eryos.youtuberviewer.adblock;

import java.util.Set;

/**
 * Utilidades de comparación de dominios para las reglas del AdBlock.
 */
public final class DomainMatcher {

    private DomainMatcher() {
    }

    /**
     * @param host Host de la petición, por ejemplo {@code ads.example.com}
     * @param domain Dominio de la regla, por ejemplo {@code example.com}
     * @return true si el host es el dominio o un subdominio suyo
     */
    public static boolean isSameOrSubdomain(String host, String domain) {
        if (host.equals(domain)) return true;
        return host.endsWith(domain) && host.charAt(host.length() - domain.length() - 1) == '.';
    }

    /**
     * Comprueba si el host o alguno de sus dominios padre está en el conjunto.
     * Para {@code a.b.example.com} prueba {@code a.b.example.com}, {@code b.example.com} y {@code example.com}.
     * @param host Host de la petición
     * @param domains Conjunto de dominios
     * @return true si hay coincidencia
     */
    public static boolean hostOrParentInSet(String host, Set<String> domains) {
        String candidate = host;
        while (true) {
            if (domains.contains(candidate)) return true;
            int dotIndex = candidate.indexOf('.');
            if (dotIndex < 0) return false;
            candidate = candidate.substring(dotIndex + 1);
        }
    }
}
