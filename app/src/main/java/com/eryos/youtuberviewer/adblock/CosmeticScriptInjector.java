package com.eryos.youtuberviewer.adblock;

import android.webkit.WebView;

import androidx.webkit.ScriptHandler;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.google.gson.Gson;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Inyecta en las páginas de YouTube el CSS cosmético y los scriptlets JS del conjunto de reglas activo.
 *
 * Si el WebView lo soporta, el script se registra para ejecutarse al inicio del documento (antes que los
 * scripts de YouTube), lo que permite neutralizar los anuncios de vídeo modificando las respuestas del
 * reproductor. Como respaldo también se inyecta al empezar y terminar cada carga de página.
 */
public class CosmeticScriptInjector {

    private static final Set<String> YOUTUBE_ORIGIN_RULES =
            new HashSet<>(Collections.singletonList("https://*.youtube.com"));

    private final Gson gson = new Gson();
    private ScriptHandler documentStartScriptHandler;
    private int installedVersion = -1;
    private String currentScript = "";

    /**
     * Registra (o sustituye) el script de documento para el conjunto de reglas indicado.
     * Si la versión ya está instalada no hace nada.
     * @param webView WebView de YouTube
     * @param ruleSet Conjunto de reglas activo
     * @return true si se ha instalado una versión nueva y conviene recargar la página
     */
    public boolean installIfChanged(WebView webView, AdBlockRuleSet ruleSet) {
        if (ruleSet.getVersion() == installedVersion && !currentScript.isEmpty()) return false;

        currentScript = buildInjectionScript(ruleSet);
        installedVersion = ruleSet.getVersion();

        if (documentStartScriptHandler != null) {
            documentStartScriptHandler.remove();
            documentStartScriptHandler = null;
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            documentStartScriptHandler =
                    WebViewCompat.addDocumentStartJavaScript(webView, currentScript, YOUTUBE_ORIGIN_RULES);
        }
        return true;
    }

    /**
     * Inyecta el script en la página actual. Es idempotente: el propio script evita ejecutarse dos veces.
     * @param webView WebView de YouTube
     */
    public void injectIntoCurrentPage(WebView webView) {
        if (currentScript.isEmpty()) return;
        webView.evaluateJavascript(currentScript, null);
    }

    /**
     * Construye el JavaScript que aplica el CSS cosmético y ejecuta los scriptlets una sola vez por documento.
     * @param ruleSet Conjunto de reglas
     * @return Código JavaScript listo para inyectar
     */
    String buildInjectionScript(AdBlockRuleSet ruleSet) {
        String escapedCss = gson.toJson(ruleSet.getCosmeticCss());
        return "(function(){\n"
                + "  if (window.__youtuberViewerAdBlock === " + ruleSet.getVersion() + ") return;\n"
                + "  window.__youtuberViewerAdBlock = " + ruleSet.getVersion() + ";\n"
                + "  var cosmeticCss = " + escapedCss + ";\n"
                + "  function applyCosmeticStyle() {\n"
                + "    var root = document.head || document.documentElement;\n"
                + "    if (!root) return false;\n"
                + "    var style = document.getElementById('youtuber-viewer-adblock');\n"
                + "    if (!style) { style = document.createElement('style'); style.id = 'youtuber-viewer-adblock'; root.appendChild(style); }\n"
                + "    style.textContent = cosmeticCss;\n"
                + "    return true;\n"
                + "  }\n"
                + "  if (!applyCosmeticStyle()) document.addEventListener('DOMContentLoaded', applyCosmeticStyle);\n"
                + "  try {\n"
                + ruleSet.getScriptletJavaScript() + "\n"
                + "  } catch (scriptletError) { console.warn('YoutuberViewer scriptlets', scriptletError); }\n"
                + "})();";
    }
}
