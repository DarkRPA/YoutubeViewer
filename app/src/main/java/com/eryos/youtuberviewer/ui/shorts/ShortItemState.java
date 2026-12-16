package com.eryos.youtuberviewer.ui.shorts;

import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.source.MediaSource;

import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.ryd.VideoVotes;

/**
 * Estado de un Short en el reproductor vertical: datos del feed, stream extraído y votos.
 */
public class ShortItemState {

    public final VideoItem item;
    /** Stream obtenido con yt-dlp (null hasta que termina la extracción). */
    public StreamInfo streamInfo;
    /** Votos de Return YouTube Dislike (null hasta que llegan). */
    public VideoVotes votes;
    /** true mientras hay una extracción en curso para este Short. */
    public boolean extracting;
    /** Mensaje de error de extracción o null. */
    public String errorMessage;
    /** Fuente registrada en el gestor de precarga (null si aún no hay stream o se ha liberado). */
    public MediaSource mediaSource;
    /** Clave con la que el gestor de precarga identifica la fuente. */
    public MediaItem mediaKey;

    public ShortItemState(VideoItem item) {
        this.item = item;
    }

    /**
     * @return Título del Short: el de yt-dlp si ya se conoce, si no el del feed
     */
    public String getTitle() {
        if (streamInfo != null && streamInfo.title != null) return streamInfo.title;
        return item.title;
    }

    /**
     * @return Nombre del canal con "@" delante, o null si aún no se conoce
     */
    public String getChannelLabel() {
        String channel = streamInfo != null ? streamInfo.uploader : item.channelName;
        if (channel == null) return null;
        return channel.startsWith("@") ? channel : "@" + channel;
    }
}
