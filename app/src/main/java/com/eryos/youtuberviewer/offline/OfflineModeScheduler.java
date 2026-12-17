package com.eryos.youtuberviewer.offline;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.PreferenceManager;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.eryos.youtuberviewer.settings.AppPreferences;

import java.util.Random;

/**
 * Planifica las descargas del modo sin conexión: mientras la app está abierta (alguna pantalla visible) y el modo
 * está activado, encola un {@link OfflineCacheWorker} cada 5-10 minutos (al azar), solo con Wi-Fi.
 *
 * El momento de la siguiente descarga se guarda en las preferencias, así que cerrar y abrir la app no adelanta las
 * descargas. Al activar el modo en Ajustes se descarga uno enseguida; al desactivarlo se cancela lo pendiente.
 */
public class OfflineModeScheduler {

    public static final String UNIQUE_WORK_NAME = "offline-cache-download";
    private static final String STATE_PREFERENCES = "offline_mode_state";
    private static final String KEY_NEXT_DOWNLOAD_AT = "next_download_at";

    private static OfflineModeScheduler instance;
    private static volatile boolean appInForeground;

    private final Context context;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final DownloadTick downloadTick = new DownloadTick();
    private final SettingsChangeListener settingsChangeListener = new SettingsChangeListener();
    private int startedActivities;

    private OfflineModeScheduler(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Arranca el planificador; se llama una vez desde la clase Application.
     */
    public static synchronized void install(Application application) {
        if (instance != null) return;
        instance = new OfflineModeScheduler(application);
        application.registerActivityLifecycleCallbacks(instance.new ForegroundTracker());
        PreferenceManager.getDefaultSharedPreferences(application)
                .registerOnSharedPreferenceChangeListener(instance.settingsChangeListener);
    }

    /**
     * @return true si alguna pantalla de la app está visible ahora mismo
     */
    public static boolean isAppInForeground() {
        return appInForeground;
    }

    // ---------------------------------------------------------------- Ciclo de vida

    private void onAppForeground() {
        appInForeground = true;
        scheduleNextTick();
    }

    private void onAppBackground() {
        appInForeground = false;
        mainHandler.removeCallbacks(downloadTick);
    }

    /** Programa la siguiente vuelta según el momento guardado (o ya mismo si ese momento ha pasado). */
    private void scheduleNextTick() {
        mainHandler.removeCallbacks(downloadTick);
        if (!appInForeground || !isOfflineModeEnabled()) return;
        long waitMillis = Math.max(0, getStatePreferences().getLong(KEY_NEXT_DOWNLOAD_AT, 0) - System.currentTimeMillis());
        mainHandler.postDelayed(downloadTick, waitMillis);
    }

    /** Encola una descarga y fija la siguiente dentro de 5-10 minutos. */
    private void runTick() {
        if (!appInForeground || !isOfflineModeEnabled()) return;
        enqueueDownload();
        long nextDownloadAt = System.currentTimeMillis() + OfflineCachePolicy.randomDownloadDelayMillis(random);
        getStatePreferences().edit().putLong(KEY_NEXT_DOWNLOAD_AT, nextDownloadAt).apply();
        scheduleNextTick();
    }

    /**
     * Encola la descarga con Wi-Fi (red sin límite de datos). Si ya hay una pendiente o en curso no se duplica.
     */
    private void enqueueDownload() {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresStorageNotLow(true)
                .setRequiresBatteryNotLow(true)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(OfflineCacheWorker.class)
                .setConstraints(constraints)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, request);
    }

    private void onOfflineModeChanged() {
        if (isOfflineModeEnabled()) {
            // Recién activado: la primera descarga empieza ya
            getStatePreferences().edit().putLong(KEY_NEXT_DOWNLOAD_AT, 0).apply();
            scheduleNextTick();
        } else {
            mainHandler.removeCallbacks(downloadTick);
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME);
        }
    }

    private boolean isOfflineModeEnabled() {
        return new AppPreferences(context).isOfflineModeEnabled();
    }

    private SharedPreferences getStatePreferences() {
        return context.getSharedPreferences(STATE_PREFERENCES, Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- Clases internas

    private class DownloadTick implements Runnable {
        @Override
        public void run() {
            runTick();
        }
    }

    private class SettingsChangeListener implements SharedPreferences.OnSharedPreferenceChangeListener {
        @Override
        public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
            if (AppPreferences.KEY_OFFLINE_MODE_ENABLED.equals(key)) onOfflineModeChanged();
        }
    }

    /**
     * Cuenta las pantallas visibles: con la primera la app pasa a primer plano y sin ninguna, a segundo plano
     * (los giros de pantalla no cuentan).
     */
    private class ForegroundTracker implements Application.ActivityLifecycleCallbacks {
        @Override
        public void onActivityStarted(Activity activity) {
            startedActivities++;
            if (startedActivities == 1) onAppForeground();
        }

        @Override
        public void onActivityStopped(Activity activity) {
            startedActivities = Math.max(0, startedActivities - 1);
            if (startedActivities == 0 && !activity.isChangingConfigurations()) onAppBackground();
        }

        @Override
        public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        }

        @Override
        public void onActivityResumed(Activity activity) {
        }

        @Override
        public void onActivityPaused(Activity activity) {
        }

        @Override
        public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
        }

        @Override
        public void onActivityDestroyed(Activity activity) {
        }
    }
}
