package com.eryos.youtuberviewer.ui.feed;

import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.util.List;

/**
 * Recibe las pulsaciones sobre los elementos del feed.
 */
public interface VideoClickListener {

    /** Se ha pulsado un vídeo normal. */
    void onVideoClicked(VideoItem video);

    /**
     * Se ha pulsado un Short dentro de una estantería.
     * @param shortItem Short pulsado
     * @param shelf Todos los Shorts de la estantería (para continuar deslizando)
     */
    void onShortClicked(VideoItem shortItem, List<VideoItem> shelf);
}
