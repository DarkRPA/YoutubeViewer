package com.eryos.youtuberviewer.browser;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Controla la navegación del WebView: mantiene YouTube dentro de la aplicación y
 * envía los enlaces externos al navegador del sistema.
 */
public class YoutubeWebViewClient extends WebViewClient {

    private final Context context;

    /**
     * @param context Contexto usado para lanzar enlaces externos
     */
    public YoutubeWebViewClient(Context context) {
        this.context = context;
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        Uri url = request.getUrl();
        if (YoutubeUrls.isInternalUrl(url)) return false;
        openInExternalBrowser(url);
        return true;
    }

    private void openInExternalBrowser(Uri url) {
        Intent externalIntent = new Intent(Intent.ACTION_VIEW, url);
        externalIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(externalIntent);
        } catch (ActivityNotFoundException ignored) {
            // No hay aplicación capaz de abrir el enlace: lo ignoramos
        }
    }
}
