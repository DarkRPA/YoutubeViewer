package com.eryos.youtuberviewer.session;

import android.annotation.SuppressLint;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.appcompat.app.AppCompatActivity;

import com.eryos.youtuberviewer.R;
import com.google.android.material.appbar.MaterialToolbar;

/**
 * Pantalla de inicio de sesión de Google. Es el único lugar de la app que usa un WebView:
 * cuando Google redirige a youtube.com con la cookie SAPISID creada, la sesión queda guardada
 * y la pantalla se cierra.
 */
public class LoginActivity extends AppCompatActivity {

    private static final String LOGIN_URL = "https://accounts.google.com/ServiceLogin?service=youtube&hl=es"
            + "&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26next%3D%252F";

    private WebView loginWebView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        MaterialToolbar toolbar = findViewById(R.id.login_toolbar);
        toolbar.setNavigationOnClickListener(new CloseClickListener());

        loginWebView = findViewById(R.id.login_web_view);
        configureWebView();
        loginWebView.loadUrl(LOGIN_URL);
    }

    @Override
    protected void onDestroy() {
        loginWebView.destroy();
        super.onDestroy();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView() {
        WebSettings settings = loginWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUserAgentString(buildBrowserLikeUserAgent(settings.getUserAgentString()));
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(loginWebView, true);
        loginWebView.setWebViewClient(new LoginWebViewClient());
    }

    /**
     * Google bloquea el login en WebViews identificados como tales: se elimina la marca {@code ; wv}.
     * @param defaultUserAgent User agent original del WebView
     * @return User agent equivalente al de Chrome para Android
     */
    private String buildBrowserLikeUserAgent(String defaultUserAgent) {
        return defaultUserAgent.replace("; wv", "").replaceAll("Version/\\d+\\.\\d+ ", "");
    }

    /**
     * Comprueba tras cada carga si el login ha terminado.
     */
    private void finishIfLoggedIn(String url) {
        if (url == null) return;
        String host = Uri.parse(url).getHost();
        if (host == null || !host.endsWith("youtube.com")) return;
        CookieManager.getInstance().flush();
        if (YoutubeSession.isLoggedIn()) {
            setResult(RESULT_OK);
            finish();
        }
    }

    private class LoginWebViewClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return false;
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            finishIfLoggedIn(url);
        }
    }

    private class CloseClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            finish();
        }
    }
}
