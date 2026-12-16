package com.eryos.youtuberviewer.innertube;

import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Recuerda qué vídeos recomendados se han mostrado ya en el Inicio, para que al recargar se ofrezcan otros.
 *
 * YouTube devuelve casi la misma primera página si se recarga enseguida. Al recargar se descartan los vídeos
 * ya vistos y, si quedan pocos nuevos, se piden páginas más profundas del feed. No depende de Android.
 */
public class RecommendationHistory {

    static final int MAX_REMEMBERED = 800;

    private final LinkedHashSet<String> shownVideoIds = new LinkedHashSet<>();

    /** Registra los vídeos que se acaban de mostrar. */
    public synchronized void recordShown(List<VideoItem> items) {
        for (VideoItem item : items) {
            shownVideoIds.remove(item.videoId);
            shownVideoIds.add(item.videoId);
        }
        Iterator<String> oldest = shownVideoIds.iterator();
        while (shownVideoIds.size() > MAX_REMEMBERED && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
    }

    /** @return Copia de los identificadores ya mostrados */
    public synchronized Set<String> snapshot() {
        return new LinkedHashSet<>(shownVideoIds);
    }

    /**
     * Quita de una página los vídeos recomendados ya mostrados. Los Shorts y las estanterías (noticias...)
     * se mantienen: no forman parte de la lista de recomendaciones.
     * @param items Vídeos recibidos
     * @param alreadyShown Vídeos mostrados anteriormente
     * @return Vídeos que quedan
     */
    public static List<VideoItem> removeAlreadyShown(List<VideoItem> items, Set<String> alreadyShown) {
        List<VideoItem> fresh = new ArrayList<>();
        for (VideoItem item : items) {
            boolean recommendation = !item.isShort && item.shelfId == null;
            if (recommendation && alreadyShown.contains(item.videoId)) continue;
            fresh.add(item);
        }
        return fresh;
    }

    /** @return Número de recomendaciones normales (sin Shorts ni estanterías) de la lista */
    public static int countRecommendations(List<VideoItem> items) {
        int count = 0;
        for (VideoItem item : items) {
            if (!item.isShort && item.shelfId == null) count++;
        }
        return count;
    }
}
