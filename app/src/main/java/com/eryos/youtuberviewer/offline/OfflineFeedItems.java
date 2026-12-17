package com.eryos.youtuberviewer.offline;

import android.content.Context;
import android.text.format.DateUtils;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Convierte los vídeos guardados en tarjetas del feed: miniatura local, "Guardado hace X" en lugar de la fecha
 * y la ruta del fichero para abrirlo con el reproductor sin conexión.
 */
public final class OfflineFeedItems {

    private OfflineFeedItems() {
    }

    /**
     * Lee la caché (acceso a disco: llamar fuera del hilo principal).
     * @return Vídeos guardados como tarjetas, del más reciente al más antiguo
     */
    public static List<VideoItem> load(Context context) {
        OfflineCacheStore store = OfflineCacheStore.getInstance(context);
        List<VideoItem> items = new ArrayList<>();
        for (OfflineVideo video : store.getVideos()) {
            VideoItem item = new VideoItem();
            item.videoId = video.videoId;
            item.title = video.title;
            item.channelName = video.channelName;
            item.durationText = video.durationText;
            File thumbnail = store.getThumbnailFile(video);
            item.thumbnailUrl = thumbnail == null ? null : thumbnail.getAbsolutePath();
            item.publishedText = context.getString(R.string.offline_saved_ago,
                    DateUtils.getRelativeTimeSpanString(video.downloadedAtMillis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
            item.localVideoPath = store.getVideoFile(video).getAbsolutePath();
            items.add(item);
        }
        return items;
    }
}
