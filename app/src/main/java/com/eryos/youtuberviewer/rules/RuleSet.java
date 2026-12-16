package com.eryos.youtuberviewer.rules;

/**
 * Conjunto de reglas remotas activo. Contiene las reglas de interpretación de Innertube
 * ({@code innertube-rules.json}): qué estructuras son vídeos, Shorts o anuncios (que se descartan).
 */
public class RuleSet {

    private final int version;
    private final String innertubeRulesJson;

    public RuleSet(int version, String innertubeRulesJson) {
        this.version = version;
        this.innertubeRulesJson = innertubeRulesJson;
    }

    /**
     * @return Conjunto vacío usado antes de que termine la primera carga (se aplican los valores por defecto)
     */
    public static RuleSet createEmpty() {
        return new RuleSet(0, "");
    }

    public int getVersion() {
        return version;
    }

    /**
     * @return Contenido de {@code innertube-rules.json} o cadena vacía para usar los valores por defecto
     */
    public String getInnertubeRulesJson() {
        return innertubeRulesJson;
    }
}
