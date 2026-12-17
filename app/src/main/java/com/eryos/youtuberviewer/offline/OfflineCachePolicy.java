package com.eryos.youtuberviewer.offline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Reglas de la caché del modo sin conexión: cuántos vídeos caben, cuándo caducan y cada cuánto se descarga uno.
 * No depende de Android para poder probarse en la JVM.
 */
public final class OfflineCachePolicy {

    /** Máximo de vídeos guardados a la vez. */
    public static final int MAX_VIDEOS = 150;
    /** Un vídeo se borra a los 30 días de descargarse. */
    public static final long MAX_AGE_MILLIS = 30L * 24 * 60 * 60 * 1000;
    /** Resolución máxima de los vídeos guardados. */
    public static final int VIDEO_HEIGHT = 480;
    public static final long MIN_DOWNLOAD_DELAY_MILLIS = 5L * 60 * 1000;
    public static final long MAX_DOWNLOAD_DELAY_MILLIS = 10L * 60 * 1000;

    private OfflineCachePolicy() {
    }

    /**
     * @param video Vídeo guardado
     * @param nowMillis Momento actual
     * @return true si el vídeo tiene más de 30 días
     */
    public static boolean isExpired(OfflineVideo video, long nowMillis) {
        return nowMillis - video.downloadedAtMillis >= MAX_AGE_MILLIS;
    }

    /**
     * Decide qué vídeos hay que borrar: los caducados y, si aún no queda sitio para {@code slotsNeeded} vídeos
     * nuevos, los más antiguos.
     * @param videos Vídeos guardados ahora
     * @param nowMillis Momento actual
     * @param slotsNeeded Vídeos que se van a añadir (0 si solo se quiere limpiar)
     * @return Vídeos a borrar, del más antiguo al más reciente
     */
    public static List<OfflineVideo> findVideosToRemove(List<OfflineVideo> videos, long nowMillis, int slotsNeeded) {
        List<OfflineVideo> oldestFirst = new ArrayList<>(videos);
        Collections.sort(oldestFirst, new OldestFirstComparator());

        List<OfflineVideo> toRemove = new ArrayList<>();
        List<OfflineVideo> kept = new ArrayList<>();
        for (OfflineVideo video : oldestFirst) {
            if (isExpired(video, nowMillis)) {
                toRemove.add(video);
            } else {
                kept.add(video);
            }
        }
        int excess = kept.size() + slotsNeeded - MAX_VIDEOS;
        for (int index = 0; index < excess && index < kept.size(); index++) toRemove.add(kept.get(index));
        return toRemove;
    }

    /**
     * @return Espera al azar entre 5 y 10 minutos hasta la siguiente descarga
     */
    public static long randomDownloadDelayMillis(Random random) {
        long range = MAX_DOWNLOAD_DELAY_MILLIS - MIN_DOWNLOAD_DELAY_MILLIS;
        return MIN_DOWNLOAD_DELAY_MILLIS + (long) (random.nextDouble() * range);
    }

    /** Ordena del vídeo descargado hace más tiempo al más reciente. */
    static class OldestFirstComparator implements Comparator<OfflineVideo> {
        @Override
        public int compare(OfflineVideo first, OfflineVideo second) {
            return Long.compare(first.downloadedAtMillis, second.downloadedAtMillis);
        }
    }
}
