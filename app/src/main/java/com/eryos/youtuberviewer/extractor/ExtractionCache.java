package com.eryos.youtuberviewer.extractor;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Caché en memoria de extracciones de yt-dlp. Las URLs de googlevideo caducan a las ~6 horas,
 * por lo que cada entrada se considera válida durante 4 horas.
 */
public class ExtractionCache {

    private static final long ENTRY_TIME_TO_LIVE_MILLIS = TimeUnit.HOURS.toMillis(4);
    private static final int MAX_ENTRIES = 30;

    private final Map<String, CachedExtraction> entriesByVideoId = new BoundedLinkedHashMap();

    /**
     * @param videoId Identificador del vídeo
     * @return Información cacheada y aún válida, o null
     */
    public synchronized StreamInfo get(String videoId) {
        CachedExtraction cached = entriesByVideoId.get(videoId);
        if (cached == null) return null;
        if (System.currentTimeMillis() - cached.createdAtMillis > ENTRY_TIME_TO_LIVE_MILLIS) {
            entriesByVideoId.remove(videoId);
            return null;
        }
        return cached.streamInfo;
    }

    /**
     * @param videoId Identificador del vídeo
     * @param streamInfo Resultado de la extracción
     */
    public synchronized void put(String videoId, StreamInfo streamInfo) {
        entriesByVideoId.put(videoId, new CachedExtraction(streamInfo, System.currentTimeMillis()));
    }

    /**
     * Elimina una entrada, por ejemplo cuando la reproducción falla con una URL caducada.
     * @param videoId Identificador del vídeo
     */
    public synchronized void invalidate(String videoId) {
        entriesByVideoId.remove(videoId);
    }

    private static class CachedExtraction {
        final StreamInfo streamInfo;
        final long createdAtMillis;

        CachedExtraction(StreamInfo streamInfo, long createdAtMillis) {
            this.streamInfo = streamInfo;
            this.createdAtMillis = createdAtMillis;
        }
    }

    /**
     * Mapa en orden de acceso que descarta la entrada menos usada al superar {@link #MAX_ENTRIES}.
     */
    private static class BoundedLinkedHashMap extends LinkedHashMap<String, CachedExtraction> {
        BoundedLinkedHashMap() {
            super(16, 0.75f, true);
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CachedExtraction> eldest) {
            return size() > MAX_ENTRIES;
        }
    }
}
