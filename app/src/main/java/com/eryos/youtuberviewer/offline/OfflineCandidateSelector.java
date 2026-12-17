package com.eryos.youtuberviewer.offline;

import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Elige al azar qué vídeo guardar entre los de una lista (Inicio, relacionados o búsqueda): descarta Shorts,
 * directos, vídeos sin duración (estrenos, emisiones) y los que ya están guardados.
 */
public final class OfflineCandidateSelector {

    private OfflineCandidateSelector() {
    }

    /**
     * @param items Vídeos obtenidos de YouTube
     * @param cachedVideoIds Ids ya guardados en la caché
     * @return Los vídeos que se pueden guardar, sin repetidos
     */
    public static List<VideoItem> filterCandidates(List<VideoItem> items, Set<String> cachedVideoIds) {
        List<VideoItem> candidates = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        for (VideoItem item : items) {
            if (!isDownloadable(item)) continue;
            if (cachedVideoIds.contains(item.videoId) || !seenIds.add(item.videoId)) continue;
            candidates.add(item);
        }
        return candidates;
    }

    /**
     * @return Un candidato al azar, o null si no hay ninguno
     */
    public static VideoItem pickRandom(List<VideoItem> items, Set<String> cachedVideoIds, Random random) {
        List<VideoItem> candidates = filterCandidates(items, cachedVideoIds);
        if (candidates.isEmpty()) return null;
        return candidates.get(random.nextInt(candidates.size()));
    }

    private static boolean isDownloadable(VideoItem item) {
        if (item == null || item.videoId == null || item.videoId.isEmpty()) return false;
        if (item.isShort || item.isLive) return false;
        return item.durationText != null && !item.durationText.trim().isEmpty();
    }
}
