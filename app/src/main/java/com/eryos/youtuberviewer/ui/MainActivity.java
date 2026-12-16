package com.eryos.youtuberviewer.ui;

import android.Manifest;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.browser.YoutubeUrls;
import com.eryos.youtuberviewer.session.LoginActivity;
import com.eryos.youtuberviewer.session.YoutubeSession;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.settings.SettingsActivity;
import com.eryos.youtuberviewer.ui.downloads.DownloadsFragment;
import com.eryos.youtuberviewer.ui.feed.FeedFragment;
import com.eryos.youtuberviewer.ui.feed.FeedType;
import com.eryos.youtuberviewer.ui.search.SearchActivity;
import com.eryos.youtuberviewer.ui.shorts.ShortsFragment;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationBarView;

/**
 * Pantalla principal del cliente nativo: barra superior (búsqueda, cuenta, ajustes) y navegación
 * inferior entre Inicio, Shorts, Suscripciones y Descargas. Cada pestaña es un fragmento que se
 * conserva al cambiar de pestaña para no perder la posición de scroll.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG_HOME = "tab_home";
    private static final String TAG_SHORTS = "tab_shorts";
    private static final String TAG_SUBSCRIPTIONS = "tab_subscriptions";
    private static final String TAG_DOWNLOADS = "tab_downloads";
    private static final String STATE_CURRENT_TAB = "current_tab";
    private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 1001;

    private BottomNavigationView bottomNavigation;
    private AppPreferences preferences;
    private String currentTabTag = TAG_HOME;
    private Boolean lastShortsHiddenSetting;
    private MiniPlayerController miniPlayer;
    private ActivityResultLauncher<Intent> loginLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Mismo comportamiento de borde a borde en todas las versiones (en Android 15+ es obligatorio)
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);
        preferences = new AppPreferences(this);
        View root = findViewById(R.id.main_root);
        new SystemBarsInsetsApplier(findViewById(R.id.main_app_bar), findViewById(R.id.bottom_navigation), root)
                .installOn(root);

        MaterialToolbar toolbar = findViewById(R.id.main_toolbar);
        toolbar.setOnMenuItemClickListener(new ToolbarMenuClickListener());

        miniPlayer = new MiniPlayerController(this, findViewById(R.id.mini_player));
        bottomNavigation = findViewById(R.id.bottom_navigation);
        bottomNavigation.setOnItemSelectedListener(new BottomNavigationSelectionListener());
        bottomNavigation.setOnItemReselectedListener(new BottomNavigationReselectionListener());

        loginLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                new LoginResultCallback());

        if (savedInstanceState != null) {
            currentTabTag = savedInstanceState.getString(STATE_CURRENT_TAB, TAG_HOME);
        }
        showTab(currentTabTag);
        requestNotificationPermissionIfNeeded();
        openSharedVideoIfPresent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        openSharedVideoIfPresent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyShortsVisibility();
        miniPlayer.onResume();
    }

    @Override
    protected void onPause() {
        miniPlayer.onPause();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_CURRENT_TAB, currentTabTag);
    }

    /**
     * Muestra el fragmento de la pestaña indicada, creándolo la primera vez y ocultando el resto.
     * @param tabTag Etiqueta de la pestaña
     */
    private void showTab(String tabTag) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        FragmentTransaction transaction = fragmentManager.beginTransaction();
        transaction.setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out);

        for (String existingTag : new String[]{TAG_HOME, TAG_SHORTS, TAG_SUBSCRIPTIONS, TAG_DOWNLOADS}) {
            Fragment existing = fragmentManager.findFragmentByTag(existingTag);
            if (existing != null && !existingTag.equals(tabTag)) transaction.hide(existing);
        }

        Fragment target = fragmentManager.findFragmentByTag(tabTag);
        if (target == null) {
            transaction.add(R.id.main_fragment_container, createTabFragment(tabTag), tabTag);
        } else {
            transaction.show(target);
        }
        transaction.commit();
        currentTabTag = tabTag;
    }

    private Fragment createTabFragment(String tabTag) {
        if (TAG_SHORTS.equals(tabTag)) return new ShortsFragment();
        if (TAG_SUBSCRIPTIONS.equals(tabTag)) return FeedFragment.newInstance(FeedType.SUBSCRIPTIONS, null);
        if (TAG_DOWNLOADS.equals(tabTag)) return new DownloadsFragment();
        return FeedFragment.newInstance(FeedType.HOME, null);
    }

    private String tabTagForMenuItem(int itemId) {
        if (itemId == R.id.nav_shorts) return TAG_SHORTS;
        if (itemId == R.id.nav_subscriptions) return TAG_SUBSCRIPTIONS;
        if (itemId == R.id.nav_downloads) return TAG_DOWNLOADS;
        return TAG_HOME;
    }

    /**
     * Oculta la pestaña de Shorts si el usuario los ha desactivado en Ajustes.
     */
    private void applyShortsVisibility() {
        boolean shortsHidden = preferences.areShortsHidden();
        // Si el ajuste ha cambiado, los feeds ya cargados se rehacen para quitar (o volver a mostrar) los Shorts
        if (lastShortsHiddenSetting != null && lastShortsHiddenSetting != shortsHidden) reloadAllTabs();
        lastShortsHiddenSetting = shortsHidden;
        bottomNavigation.getMenu().findItem(R.id.nav_shorts).setVisible(!shortsHidden);
        if (shortsHidden && TAG_SHORTS.equals(currentTabTag)) {
            bottomNavigation.setSelectedItemId(R.id.nav_home);
        }
    }

    /**
     * Pide a todas las pestañas creadas que recarguen su contenido (por ejemplo, tras iniciar sesión).
     */
    private void reloadAllTabs() {
        for (Fragment fragment : getSupportFragmentManager().getFragments()) {
            if (fragment instanceof ReloadableContent) ((ReloadableContent) fragment).reloadContent();
        }
    }

    /**
     * Si la app se abrió desde un enlace de YouTube compartido, abre directamente el vídeo.
     */
    private void openSharedVideoIfPresent(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        Uri sharedUrl = intent.getData();
        String videoId = YoutubeUrls.extractVideoId(sharedUrl);
        intent.setData(null);
        if (videoId == null) return;
        boolean isShortLink = sharedUrl.getPath() != null && sharedUrl.getPath().startsWith("/shorts/");
        if (isShortLink && !preferences.areShortsHidden()) {
            VideoNavigator.openSingleShort(this, videoId);
        } else {
            VideoNavigator.openVideo(this, videoId, null);
        }
    }

    /**
     * Abre la pantalla de inicio de sesión; al volver con éxito se recargan todas las pestañas.
     */
    public void startLogin() {
        loginLauncher.launch(new Intent(this, LoginActivity.class));
    }

    private void onAccountClicked() {
        if (!YoutubeSession.isLoggedIn()) {
            startLogin();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.account_logged_in_title)
                .setMessage(R.string.account_logout_question)
                .setPositiveButton(R.string.account_logout, new LogoutConfirmedListener())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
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

    private class ToolbarMenuClickListener implements MaterialToolbar.OnMenuItemClickListener {
        @Override
        public boolean onMenuItemClick(MenuItem item) {
            int itemId = item.getItemId();
            if (itemId == R.id.action_search) {
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
                return true;
            }
            if (itemId == R.id.action_account) {
                onAccountClicked();
                return true;
            }
            if (itemId == R.id.action_settings) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                return true;
            }
            return false;
        }
    }

    private class BottomNavigationSelectionListener implements NavigationBarView.OnItemSelectedListener {
        @Override
        public boolean onNavigationItemSelected(@NonNull MenuItem item) {
            showTab(tabTagForMenuItem(item.getItemId()));
            return true;
        }
    }

    /**
     * Volver a pulsar la pestaña activa sube al principio de la lista, como en YouTube.
     */
    private class BottomNavigationReselectionListener implements NavigationBarView.OnItemReselectedListener {
        @Override
        public void onNavigationItemReselected(@NonNull MenuItem item) {
            Fragment current = getSupportFragmentManager().findFragmentByTag(currentTabTag);
            if (current instanceof ReloadableContent) ((ReloadableContent) current).scrollToTop();
        }
    }

    private class LoginResultCallback implements ActivityResultCallback<ActivityResult> {
        @Override
        public void onActivityResult(ActivityResult result) {
            if (result.getResultCode() == RESULT_OK) reloadAllTabs();
        }
    }

    private class LogoutConfirmedListener implements DialogInterface.OnClickListener {
        @Override
        public void onClick(DialogInterface dialog, int which) {
            YoutubeSession.logout();
            reloadAllTabs();
        }
    }
}
