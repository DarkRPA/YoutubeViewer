package com.eryos.youtuberviewer.innertube.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Una página de un listado paginado (feed, búsqueda, relacionados o secuencia de Shorts).
 */
public class FeedPage {

    public final List<VideoItem> items = new ArrayList<>();
    /** Token para pedir la página siguiente o null si no hay más. */
    public String continuationToken;

    /**
     * @return true si existe una página siguiente
     */
    public boolean hasMore() {
        return continuationToken != null && !continuationToken.isEmpty();
    }
}
