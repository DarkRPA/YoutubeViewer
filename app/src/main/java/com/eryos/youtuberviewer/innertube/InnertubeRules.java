package com.eryos.youtuberviewer.innertube;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Nombres de las estructuras de Innertube que reconoce el cliente. YouTube cambia estos nombres con
 * frecuencia (por ejemplo {@code videoRenderer} → {@code lockupViewModel}), por eso se publican en el
 * repositorio de reglas ({@code adblock-rules/innertube-rules.json}) y se actualizan sin nueva versión de la app.
 * Los valores por defecto corresponden a la estructura de diciembre de 2026.
 */
public class InnertubeRules {

    /** Renderers clásicos de vídeo (búsqueda, relacionados antiguos, cuadrículas). */
    public List<String> videoRendererKeys = Arrays.asList(
            "videoRenderer", "compactVideoRenderer", "gridVideoRenderer", "playlistVideoRenderer");

    /** Renderers genéricos de "lockup" (inicio, suscripciones, relacionados). */
    public List<String> lockupKeys = Arrays.asList("lockupViewModel");

    /** Tipos de contenido de lockup que son vídeos reproducibles. */
    public List<String> lockupVideoContentTypes = Arrays.asList("LOCKUP_CONTENT_TYPE_VIDEO");

    /**
     * Estanterías con título ("Últimas noticias", "Para ti"...): sus vídeos se agrupan en un carrusel
     * horizontal en lugar de mezclarse uno a uno en el feed.
     */
    public List<String> shelfKeys = Arrays.asList("richShelfRenderer", "shelfRenderer", "horizontalCardListRenderer");

    /** Renderers de Shorts. */
    public List<String> shortsKeys = Arrays.asList("shortsLockupViewModel", "reelItemRenderer");

    /** Cliente para pedir los streams de los Shorts directamente, sin yt-dlp. */
    public FastPlayerClientConfig fastPlayerClient = new FastPlayerClientConfig();

    /** Renderers de anuncios y promociones: se descartan junto con todo su contenido. */
    public List<String> adKeys = Arrays.asList(
            "adSlotRenderer", "adSlotAndLayoutViewModel", "promotedSparklesWebRenderer", "promotedVideoRenderer",
            "compactPromotedVideoRenderer", "searchPyvRenderer", "inFeedAdLayoutRenderer", "statementBannerRenderer",
            "bannerPromoRenderer", "brandVideoShelfRenderer", "brandVideoSingletonRenderer", "movieOfferModuleRenderer",
            "primetimePromoRenderer", "mealbarPromoRenderer");

    /** Subárboles que nunca contienen elementos del feed (menús, cabeceras, paneles, pantallas finales). */
    public List<String> skippedSubtreeKeys = Arrays.asList(
            "engagementPanels", "playerOverlays", "topbar", "header", "frameworkUpdates", "menu", "replies",
            "responseContext", "endScreen", "overlay");

    /**
     * @param json Contenido de {@code innertube-rules.json}; vacío o null para usar los valores por defecto
     * @return Reglas leídas (los campos que falten conservan su valor por defecto)
     */
    public static InnertubeRules fromJson(String json) {
        if (json == null || json.trim().isEmpty()) return new InnertubeRules();
        try {
            InnertubeRules rules = new Gson().fromJson(json, InnertubeRules.class);
            return rules == null ? new InnertubeRules() : rules;
        } catch (JsonSyntaxException invalidJson) {
            return new InnertubeRules();
        }
    }

    Set<String> videoRendererKeySet() {
        return new HashSet<>(videoRendererKeys);
    }

    Set<String> lockupKeySet() {
        return new HashSet<>(lockupKeys);
    }

    Set<String> shelfKeySet() {
        return new HashSet<>(shelfKeys);
    }

    Set<String> shortsKeySet() {
        return new HashSet<>(shortsKeys);
    }

    Set<String> adKeySet() {
        return new HashSet<>(adKeys);
    }

    Set<String> skippedSubtreeKeySet() {
        return new HashSet<>(skippedSubtreeKeys);
    }
}
