package com.eryos.youtuberviewer.browser;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.adblock.AdBlockRuleSet;
import com.eryos.youtuberviewer.adblock.AdBlockRulesRepository;
import com.eryos.youtuberviewer.adblock.CosmeticScriptInjector;
import com.eryos.youtuberviewer.download.VideoDownloadScheduler;
import com.eryos.youtuberviewer.settings.SettingsActivity;

/**
 * Pantalla principal: muestra m.youtube.com dentro de un WebView configurado para la aplicación.
 */
public class MainBrowserActivity extends AppCompatActivity {

    private static final String EXTRA_WEBVIEW_PLAYBACK_VIDEO_ID = "webview_playback_video_id";
    private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 1001;

    private WebView youtubeWebView;
    private VideoNavigationInterceptor videoNavigationInterceptor;
    private YoutubeChromeClient chromeClient;
    private AdBlockRulesRepository adBlockRulesRepository;
    private final CosmeticScriptInjector cosmeticScriptInjector = new CosmeticScriptInjector();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_browser);

        youtubeWebView = findViewById(R.id.youtube_web_view);
        FrameLayout fullscreenContainer = findViewById(R.id.fullscreen_video_container);
        chromeClient = new YoutubeChromeClient(this, fullscreenContainer);
        adBlockRulesRepository = AdBlockRulesRepository.getInstance(this);
        videoNavigationInterceptor = new VideoNavigationInterceptor(this);

        configureWebView();
        cosmeticScriptInjector.installIfChanged(youtubeWebView, adBlockRulesRepository.getActiveRuleSet());
        configureMenuButton();
        requestNotificationPermissionIfNeeded();
        getOnBackPressedDispatcher().addCallback(this, new BrowserBackPressedCallback());

        if (savedInstanceState != null) {
            youtubeWebView.restoreState(savedInstanceState);
        } else {
            youtubeWebView.loadUrl(resolveInitialUrl(getIntent()));
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        boolean hasUrlToOpen = intent.getData() != null || intent.hasExtra(EXTRA_WEBVIEW_PLAYBACK_VIDEO_ID);
        if (hasUrlToOpen) youtubeWebView.loadUrl(resolveInitialUrl(intent));
    }

    /**
     * Crea el intent para reproducir un vídeo dentro del WebView, saltándose el reproductor nativo
     * (se usa como alternativa cuando el reproductor nativo falla).
     * @param context Contexto de origen
     * @param videoId Identificador del vídeo
     * @return Intent hacia esta actividad
     */
    public static Intent createWebViewPlaybackIntent(Context context, String videoId) {
        Intent intent = new Intent(context, MainBrowserActivity.class);
        intent.putExtra(EXTRA_WEBVIEW_PLAYBACK_VIDEO_ID, videoId);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return intent;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        youtubeWebView.saveState(outState);
    }

    @Override
    protected void onStart() {
        super.onStart();
        adBlockRulesRepository.setRuleSetChangeListener(new AdBlockRulesChangedListener());
        applyRuleSetIfChanged(adBlockRulesRepository.getActiveRuleSet());
    }

    @Override
    protected void onStop() {
        adBlockRulesRepository.setRuleSetChangeListener(null);
        super.onStop();
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onDestroy() {
        youtubeWebView.destroy();
        super.onDestroy();
    }

    /**
     * Aplica la configuración del WebView necesaria para que YouTube funcione igual que en un navegador.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView() {
        WebSettings settings = youtubeWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setUserAgentString(buildBrowserLikeUserAgent(settings.getUserAgentString()));

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(youtubeWebView, true);

        youtubeWebView.setWebViewClient(new YoutubeWebViewClient(this, adBlockRulesRepository,
                cosmeticScriptInjector, videoNavigationInterceptor));
        youtubeWebView.setWebChromeClient(chromeClient);
    }

    /**
     * Instala el nuevo conjunto de reglas del AdBlock y recarga la página para que los scripts de
     * inicio de documento se apliquen desde el principio.
     * @param ruleSet Conjunto de reglas activo
     */
    private void applyRuleSetIfChanged(AdBlockRuleSet ruleSet) {
        boolean installed = cosmeticScriptInjector.installIfChanged(youtubeWebView, ruleSet);
        if (installed && youtubeWebView.getUrl() != null) youtubeWebView.reload();
    }

    /**
     * Elimina las marcas de WebView del user agent para que Google trate la aplicación como un
     * navegador móvil normal (necesario para poder iniciar sesión).
     * @param defaultUserAgent User agent original del WebView
     * @return User agent equivalente al de Chrome para Android
     */
    private String buildBrowserLikeUserAgent(String defaultUserAgent) {
        return defaultUserAgent
                .replace("; wv", "")
                .replaceAll("Version/\\d+\\.\\d+ ", "");
    }

    /**
     * Obtiene la URL que debe cargarse al abrir la pantalla: un enlace compartido o la portada.
     * @param intent Intent que ha abierto la actividad
     * @return URL a cargar
     */
    private String resolveInitialUrl(Intent intent) {
        if (intent == null) return YoutubeUrls.MOBILE_HOME_URL;
        String webViewPlaybackVideoId = intent.getStringExtra(EXTRA_WEBVIEW_PLAYBACK_VIDEO_ID);
        if (webViewPlaybackVideoId != null) {
            intent.removeExtra(EXTRA_WEBVIEW_PLAYBACK_VIDEO_ID);
            videoNavigationInterceptor.bypassNextInterceptionFor(webViewPlaybackVideoId);
            return YoutubeUrls.buildMobileWatchUrl(webViewPlaybackVideoId);
        }
        Uri sharedUrl = intent.getData();
        if (sharedUrl == null || !YoutubeUrls.isInternalUrl(sharedUrl)) return YoutubeUrls.MOBILE_HOME_URL;
        return sharedUrl.toString();
    }

    private void configureMenuButton() {
        View menuButton = findViewById(R.id.browser_menu_button);
        menuButton.setOnClickListener(new MenuButtonClickListener());
    }

    /**
     * Ejecuta la acción asociada a una opción del menú flotante.
     * @param itemId Identificador de la opción pulsada
     * @return true si la opción se ha gestionado
     */
    private boolean handleMenuAction(int itemId) {
        if (itemId == R.id.action_reload) {
            youtubeWebView.reload();
            return true;
        }
        if (itemId == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        if (itemId == R.id.action_download) {
            downloadCurrentVideo();
            return true;
        }
        return false;
    }

    /**
     * Descarga el vídeo que se está viendo en el WebView (modo sin reproductor nativo).
     */
    private void downloadCurrentVideo() {
        String currentUrl = youtubeWebView.getUrl();
        String videoId = currentUrl == null ? null : YoutubeUrls.extractVideoId(Uri.parse(currentUrl));
        if (videoId == null) {
            Toast.makeText(this, R.string.download_no_video, Toast.LENGTH_SHORT).show();
            return;
        }
        VideoDownloadScheduler.enqueue(this, videoId, youtubeWebView.getTitle());
        Toast.makeText(this, R.string.download_enqueued, Toast.LENGTH_SHORT).show();
    }

    /**
     * Android 13+ exige permiso explícito para mostrar las notificaciones de progreso de descarga.
     */
    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        boolean granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    NOTIFICATION_PERMISSION_REQUEST_CODE);
        }
    }

    /**
     * Abre el menú flotante con las acciones de la aplicación.
     */
    private class MenuButtonClickListener implements View.OnClickListener {
        @Override
        public void onClick(View anchor) {
            PopupMenu popupMenu = new PopupMenu(MainBrowserActivity.this, anchor);
            popupMenu.getMenuInflater().inflate(R.menu.browser_menu, popupMenu.getMenu());
            popupMenu.setOnMenuItemClickListener(new MenuItemClickListener());
            popupMenu.show();
        }
    }

    private class MenuItemClickListener implements PopupMenu.OnMenuItemClickListener {
        @Override
        public boolean onMenuItemClick(MenuItem item) {
            return handleMenuAction(item.getItemId());
        }
    }

    private class AdBlockRulesChangedListener implements AdBlockRulesRepository.RuleSetChangeListener {
        @Override
        public void onRuleSetChanged(AdBlockRuleSet newRuleSet) {
            applyRuleSetIfChanged(newRuleSet);
        }
    }

    /**
     * Prioriza salir de pantalla completa, después retroceder en el historial y, por último, cerrar la app.
     */
    private class BrowserBackPressedCallback extends OnBackPressedCallback {
        BrowserBackPressedCallback() {
            super(true);
        }

        @Override
        public void handleOnBackPressed() {
            if (chromeClient.isShowingFullscreen()) {
                chromeClient.onHideCustomView();
            } else if (youtubeWebView.canGoBack()) {
                youtubeWebView.goBack();
            } else {
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        }
    }
}
