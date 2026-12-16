package com.eryos.youtuberviewer.ui;

import android.content.Context;

import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.player.WatchActivity;
import com.eryos.youtuberviewer.ui.shorts.ShortsActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * Punto único para abrir vídeos y Shorts desde cualquier pantalla.
 */
public final class VideoNavigator {

    private VideoNavigator() {
    }

    /**
     * @param context Contexto de origen
     * @param videoId Identificador del vídeo
     * @param title Título conocido (para mostrarlo mientras carga) o null
     */
    public static void openVideo(Context context, String videoId, String title) {
        context.startActivity(WatchActivity.createIntent(context, videoId, title));
    }

    /**
     * Abre el reproductor vertical de Shorts empezando por el indicado.
     * @param context Contexto de origen
     * @param selectedShort Short pulsado
     * @param shelf Shorts de la estantería, para seguir deslizando
     */
    /**
     * Abre un Short suelto (por ejemplo, un enlace compartido) en el reproductor vertical.
     */
    public static void openSingleShort(Context context, String videoId) {
        VideoItem shortItem = new VideoItem();
        shortItem.videoId = videoId;
        shortItem.isShort = true;
        shortItem.thumbnailUrl = "https://i.ytimg.com/vi/" + videoId + "/oar2.jpg";
        List<VideoItem> single = new ArrayList<>();
        single.add(shortItem);
        openShorts(context, shortItem, single);
    }

    public static void openShorts(Context context, VideoItem selectedShort, List<VideoItem> shelf) {
        context.startActivity(ShortsActivity.createIntent(context, selectedShort, shelf));
    }
}
