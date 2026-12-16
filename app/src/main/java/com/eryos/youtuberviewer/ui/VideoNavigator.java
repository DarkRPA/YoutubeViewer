package com.eryos.youtuberviewer.ui;

import android.content.Context;

import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.player.WatchActivity;
import com.eryos.youtuberviewer.ui.shorts.ShortsActivity;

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
    public static void openShorts(Context context, VideoItem selectedShort, List<VideoItem> shelf) {
        context.startActivity(ShortsActivity.createIntent(context, selectedShort, shelf));
    }
}
