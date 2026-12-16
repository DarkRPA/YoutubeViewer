package com.eryos.youtuberviewer.ui.feed;

import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Fila visible del feed: una tarjeta de vídeo, una estantería horizontal de Shorts o el indicador de carga.
 */
public class FeedRow {

    public static final int TYPE_VIDEO = 0;
    public static final int TYPE_SHORTS_SHELF = 1;
    public static final int TYPE_LOADING_FOOTER = 2;

    public final int type;
    public final VideoItem video;
    public final List<VideoItem> shorts;

    private FeedRow(int type, VideoItem video, List<VideoItem> shorts) {
        this.type = type;
        this.video = video;
        this.shorts = shorts;
    }

    public static FeedRow video(VideoItem video) {
        return new FeedRow(TYPE_VIDEO, video, null);
    }

    public static FeedRow shortsShelf(List<VideoItem> shorts) {
        return new FeedRow(TYPE_SHORTS_SHELF, null, shorts);
    }

    public static FeedRow loadingFooter() {
        return new FeedRow(TYPE_LOADING_FOOTER, null, null);
    }

    /**
     * Agrupa los vídeos en filas: los vídeos normales en tarjetas y todos los Shorts de la página en una
     * única estantería horizontal, colocada donde aparece el primero (como hace YouTube).
     * @param items Vídeos de una página en el orden recibido
     * @return Filas a mostrar
     */
    public static List<FeedRow> groupIntoRows(List<VideoItem> items) {
        List<FeedRow> rows = new ArrayList<>();
        List<VideoItem> pageShorts = new ArrayList<>();
        int shelfPosition = -1;
        for (VideoItem item : items) {
            if (item.isShort) {
                if (shelfPosition < 0) shelfPosition = rows.size();
                pageShorts.add(item);
            } else {
                rows.add(video(item));
            }
        }
        if (!pageShorts.isEmpty()) rows.add(shelfPosition, shortsShelf(pageShorts));
        return rows;
    }
}
