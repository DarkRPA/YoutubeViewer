package com.eryos.youtuberviewer.offline;

import com.eryos.youtuberviewer.innertube.YoutubeRepository;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.session.YoutubeSession;
import com.eryos.youtuberviewer.ui.feed.FeedType;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Busca un vídeo al azar para guardar:
 * - Con sesión iniciada, de las recomendaciones del Inicio.
 * - Sin sesión, de los relacionados de un vídeo ya guardado (la mitad de las veces) o de la búsqueda de un tema
 *   general al azar.
 * Si la primera fuente no da ningún candidato nuevo se prueba con la búsqueda.
 */
public class OfflineCandidateSource {

    private static final String[] GENERAL_TOPICS = {
            "música", "documental", "ciencia", "humor", "cocina", "viajes", "tecnología", "historia",
            "videojuegos", "deportes", "naturaleza", "curiosidades", "entrevista", "tutorial", "podcast"
    };

    private final YoutubeRepository repository;
    private final Random random;

    public OfflineCandidateSource(YoutubeRepository repository, Random random) {
        this.repository = repository;
        this.random = random;
    }

    /**
     * @param cachedVideoIds Vídeos ya guardados (no se repiten)
     * @return Un vídeo nuevo para guardar o null si no se ha encontrado ninguno
     */
    public VideoItem findVideoToCache(Set<String> cachedVideoIds) throws IOException {
        VideoItem chosen = OfflineCandidateSelector.pickRandom(loadPrimaryItems(cachedVideoIds), cachedVideoIds, random);
        if (chosen != null) return chosen;
        return OfflineCandidateSelector.pickRandom(loadSearchItems(), cachedVideoIds, random);
    }

    private List<VideoItem> loadPrimaryItems(Set<String> cachedVideoIds) throws IOException {
        if (YoutubeSession.isLoggedIn()) return repository.loadFreshHomeFeed().items;
        if (!cachedVideoIds.isEmpty() && random.nextBoolean()) {
            List<String> ids = new ArrayList<>(cachedVideoIds);
            String seedVideoId = ids.get(random.nextInt(ids.size()));
            return repository.loadWatchPage(seedVideoId).related.items;
        }
        return loadSearchItems();
    }

    private List<VideoItem> loadSearchItems() throws IOException {
        String topic = GENERAL_TOPICS[random.nextInt(GENERAL_TOPICS.length)];
        return repository.loadFeed(FeedType.SEARCH, topic).items;
    }
}
