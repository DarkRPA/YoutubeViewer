package com.eryos.youtuberviewer.ui;

import android.content.Context;

import com.eryos.youtuberviewer.player.NativePlayerActivity;

/**
 * Punto único para abrir un vídeo desde cualquier pantalla.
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
        context.startActivity(NativePlayerActivity.createIntent(context, videoId));
    }
}
