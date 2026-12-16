package com.eryos.youtuberviewer.browser;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import com.eryos.youtuberviewer.player.NativePlayerActivity;
import com.eryos.youtuberviewer.settings.AppPreferences;

/**
 * Decide si la apertura de un vídeo en el WebView debe redirigirse al reproductor nativo.
 * Los Shorts se mantienen en el WebView porque su navegación vertical depende de la web.
 */
public class VideoNavigationInterceptor {

    private final Context context;
    private final AppPreferences preferences;
    private String bypassedVideoId;

    public VideoNavigationInterceptor(Context context) {
        this.context = context;
        this.preferences = new AppPreferences(context);
    }

    /**
     * Permite que el vídeo indicado se reproduzca una vez en el WebView (por ejemplo, si el
     * reproductor nativo falló y el usuario eligió verlo en la web).
     * @param videoId Identificador del vídeo
     */
    public void bypassNextInterceptionFor(String videoId) {
        this.bypassedVideoId = videoId;
    }

    /**
     * Abre el reproductor nativo si la URL es de un vídeo y la función está activada.
     * @param url URL a la que navega el WebView
     * @return true si se ha abierto el reproductor nativo y el WebView no debe mostrar el vídeo
     */
    public boolean openInNativePlayerIfVideo(Uri url) {
        if (!preferences.isNativePlayerEnabled()) return false;
        if (url.getPath() != null && url.getPath().startsWith("/shorts/")) return false;

        String videoId = YoutubeUrls.extractVideoId(url);
        if (videoId == null) return false;
        if (videoId.equals(bypassedVideoId)) return false;

        Intent playerIntent = NativePlayerActivity.createIntent(context, videoId);
        context.startActivity(playerIntent);
        return true;
    }
}
