package com.eryos.youtuberviewer.browser;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.adblock.AdBlockRuleSet;
import com.eryos.youtuberviewer.adblock.AdBlockRulesRepository;
import com.eryos.youtuberviewer.adblock.CosmeticScriptInjector;

/**
 * Pantalla principal: muestra m.youtube.com dentro de un WebView configurado para la aplicación.
 */
public class MainBrowserActivity extends AppCompatActivity {

    private WebView youtubeWebView;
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

        configureWebView();
        cosmeticScriptInjector.installIfChanged(youtubeWebView, adBlockRulesRepository.getActiveRuleSet());
        configureMenuButton();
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
        youtubeWebView.loadUrl(resolveInitialUrl(intent));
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

        youtubeWebView.setWebViewClient(new YoutubeWebViewClient(this, adBlockRulesRepository, cosmeticScriptInjector));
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
        return false;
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
