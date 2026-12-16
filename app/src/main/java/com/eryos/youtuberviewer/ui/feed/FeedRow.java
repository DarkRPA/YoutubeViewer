package com.eryos.youtuberviewer.ui.feed;

import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fila visible del feed: una tarjeta de vídeo, una estantería horizontal (Shorts o vídeos con título,
 * como "Últimas noticias") o el indicador de carga.
 */
public class FeedRow {

    public static final int TYPE_VIDEO = 0;
    public static final int TYPE_SHORTS_SHELF = 1;
    public static final int TYPE_LOADING_FOOTER = 2;
    public static final int TYPE_VIDEO_SHELF = 3;

    public final int type;
    public final VideoItem video;
    /** Vídeos de la estantería (Shorts o vídeos normales). */
    public final List<VideoItem> shelfItems;
    /** Título de la estantería de vídeos, o null. */
    public final String shelfTitle;

    private FeedRow(int type, VideoItem video, List<VideoItem> shelfItems, String shelfTitle) {
        this.type = type;
        this.video = video;
        this.shelfItems = shelfItems;
        this.shelfTitle = shelfTitle;
    }

    public static FeedRow video(VideoItem video) {
        return new FeedRow(TYPE_VIDEO, video, null, null);
    }

    public static FeedRow shortsShelf(List<VideoItem> shorts) {
        return new FeedRow(TYPE_SHORTS_SHELF, null, shorts, null);
    }

    public static FeedRow videoShelf(String title, List<VideoItem> videos) {
        return new FeedRow(TYPE_VIDEO_SHELF, null, videos, title);
    }

    public static FeedRow loadingFooter() {
        return new FeedRow(TYPE_LOADING_FOOTER, null, null, null);
    }

    /**
     * Agrupa los vídeos de una página en filas:
     * <ul>
     *     <li>Todos los Shorts de la página en una única estantería, donde aparece el primero.</li>
     *     <li>Los vídeos de cada estantería con título (mismo {@code shelfId}) en un carrusel propio,
     *     donde aparece su primer vídeo.</li>
     *     <li>El resto, como tarjetas sueltas en su orden.</li>
     * </ul>
     * @param items Vídeos de una página en el orden recibido
     * @return Filas a mostrar
     */
    public static List<FeedRow> groupIntoRows(List<VideoItem> items) {
        List<FeedRow> rows = new ArrayList<>();
        List<VideoItem> pageShorts = new ArrayList<>();
        Map<String, FeedRow> videoShelvesById = new LinkedHashMap<>();
        int shortsShelfPosition = -1;

        for (VideoItem item : items) {
            if (item.isShort) {
                if (shortsShelfPosition < 0) shortsShelfPosition = rows.size();
                pageShorts.add(item);
            } else if (item.shelfId != null) {
                FeedRow shelf = videoShelvesById.get(item.shelfId);
                if (shelf == null) {
                    shelf = videoShelf(item.shelfTitle, new ArrayList<VideoItem>());
                    videoShelvesById.put(item.shelfId, shelf);
                    rows.add(shelf);
                }
                shelf.shelfItems.add(item);
            } else {
                rows.add(video(item));
            }
        }
        if (!pageShorts.isEmpty()) rows.add(shortsShelfPosition, shortsShelf(pageShorts));
        return rows;
    }
}
