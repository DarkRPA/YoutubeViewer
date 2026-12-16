package com.eryos.youtuberviewer.adblock;

/**
 * Conjunto de reglas activo: motor de red, CSS cosmético y scriptlets JS de una misma versión.
 */
public class AdBlockRuleSet {

    private final int version;
    private final AdBlockEngine networkEngine;
    private final String cosmeticCss;
    private final String scriptletJavaScript;

    public AdBlockRuleSet(int version, AdBlockEngine networkEngine, String cosmeticCss, String scriptletJavaScript) {
        this.version = version;
        this.networkEngine = networkEngine;
        this.cosmeticCss = cosmeticCss;
        this.scriptletJavaScript = scriptletJavaScript;
    }

    /**
     * @return Conjunto vacío usado antes de que termine la primera carga
     */
    public static AdBlockRuleSet createEmpty() {
        return new AdBlockRuleSet(0, AdBlockEngine.createEmpty(), "", "");
    }

    public int getVersion() {
        return version;
    }

    public AdBlockEngine getNetworkEngine() {
        return networkEngine;
    }

    public String getCosmeticCss() {
        return cosmeticCss;
    }

    public String getScriptletJavaScript() {
        return scriptletJavaScript;
    }
}
