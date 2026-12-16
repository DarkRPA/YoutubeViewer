package com.eryos.youtuberviewer.adblock;

import java.util.ArrayList;
import java.util.List;

/**
 * Modelo del fichero {@code manifest.json} publicado en el repositorio de reglas.
 * Describe la versión del conjunto de reglas y los ficheros que lo componen.
 */
public class AdBlockManifest {

    public static final String TYPE_NETWORK = "network";
    public static final String TYPE_COSMETIC = "cosmetic";
    public static final String TYPE_SCRIPTLET = "scriptlet";
    /** Reglas de interpretación de Innertube ({@code InnertubeRules}) en JSON. */
    public static final String TYPE_INNERTUBE = "innertube";

    /** Versión monotónica del conjunto de reglas; solo se actualiza si la remota es mayor. */
    public int version;

    /** Versión mínima de la app requerida para estas reglas (permite romper compatibilidad de forma segura). */
    public int minAppVersionCode;

    public List<RuleFile> files = new ArrayList<>();

    /**
     * Un fichero de reglas dentro del manifest.
     */
    public static class RuleFile {
        /** Nombre local del fichero (sin rutas). */
        public String name;
        /** URL absoluta o relativa a la URL del manifest. */
        public String url;
        /** Hash SHA-256 en hexadecimal; null para listas de terceros que cambian sin versionado (EasyList). */
        public String sha256;
        /** network, cosmetic o scriptlet. */
        public String type;
        /** Solo para type=network: cargar únicamente reglas de dominio completo. */
        public boolean domainRulesOnly;
    }
}
