package com.eryos.youtuberviewer.browser;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.eryos.youtuberviewer.adblock.AdBlockEngine;
import com.eryos.youtuberviewer.adblock.AdBlockRulesRepository;
import com.eryos.youtuberviewer.adblock.CosmeticScriptInjector;

import java.io.ByteArrayInputStream;

/**
 * Controla la navegación del WebView: mantiene YouTube dentro de la aplicación, envía los enlaces
 * externos al navegador del sistema y aplica el AdBlock (bloqueo de red e inyección cosmética).
 */
public class YoutubeWebViewClient extends WebViewClient {

    private static final String PAUSE_ALL_VIDEOS_SCRIPT =
            "(function(){var videos=document.querySelectorAll('video');"
                    + "for(var index=0;index<videos.length;index++){videos[index].pause();}})();";

    private final Context context;
    private final AdBlockRulesRepository adBlockRulesRepository;
    private final CosmeticScriptInjector cosmeticScriptInjector;
    private final VideoNavigationInterceptor videoNavigationInterceptor;

    /**
     * @param context Contexto usado para lanzar enlaces externos
     * @param adBlockRulesRepository Repositorio con las reglas activas
     * @param cosmeticScriptInjector Inyector del CSS/JS del AdBlock
     * @param videoNavigationInterceptor Redirige los vídeos al reproductor nativo
     */
    public YoutubeWebViewClient(Context context, AdBlockRulesRepository adBlockRulesRepository,
                                CosmeticScriptInjector cosmeticScriptInjector,
                                VideoNavigationInterceptor videoNavigationInterceptor) {
        this.context = context;
        this.adBlockRulesRepository = adBlockRulesRepository;
        this.cosmeticScriptInjector = cosmeticScriptInjector;
        this.videoNavigationInterceptor = videoNavigationInterceptor;
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        Uri url = request.getUrl();
        if (request.isForMainFrame() && videoNavigationInterceptor.openInNativePlayerIfVideo(url)) return true;
        if (YoutubeUrls.isInternalUrl(url)) return false;
        openInExternalBrowser(url);
        return true;
    }

    /**
     * m.youtube.com es una aplicación de una sola página: al abrir un vídeo cambia la URL con
     * history.pushState sin pasar por shouldOverrideUrlLoading. Este método sí se invoca, así que
     * aquí se detecta la apertura del vídeo, se abre el reproductor nativo y se vuelve atrás.
     */
    @Override
    public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
        super.doUpdateVisitedHistory(view, url, isReload);
        if (url == null) return;
        if (!videoNavigationInterceptor.openInNativePlayerIfVideo(Uri.parse(url))) return;

        view.evaluateJavascript(PAUSE_ALL_VIDEOS_SCRIPT, null);
        if (view.canGoBack()) {
            view.goBack();
        } else {
            view.loadUrl(YoutubeUrls.MOBILE_HOME_URL);
        }
    }

    /**
     * Se ejecuta en un hilo de fondo del WebView para cada petición de red.
     * Si el AdBlock la bloquea se devuelve una respuesta vacía.
     */
    @Override
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        Uri url = request.getUrl();
        AdBlockEngine engine = adBlockRulesRepository.getActiveRuleSet().getNetworkEngine();
        if (engine.shouldBlock(url.getHost(), url.toString())) {
            return createEmptyResponse();
        }
        return null;
    }

    @Override
    public void onPageStarted(WebView view, String url, Bitmap favicon) {
        super.onPageStarted(view, url, favicon);
        cosmeticScriptInjector.injectIntoCurrentPage(view);
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        super.onPageFinished(view, url);
        cosmeticScriptInjector.injectIntoCurrentPage(view);
    }

    private WebResourceResponse createEmptyResponse() {
        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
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
