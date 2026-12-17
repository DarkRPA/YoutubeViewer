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
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.eryos.youtuberviewer.settings.AppPreferences;

import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Planifica las descargas del modo sin conexión (solo con Wi-Fi, una cada 5-10 minutos al azar):
 * - Con la app abierta (alguna pantalla visible), un temporizador encola un {@link OfflineCacheWorker}.
 * - Con la app cerrada, solo si está activado "Descargar también en segundo plano": al salir de la app se encola
 *   una cadena de WorkManager en la que cada descarga programa la siguiente
 *   ({@link #scheduleNextBackgroundDownload}). Android puede retrasarla con el móvil en reposo.
 *
 * El momento de la siguiente descarga se guarda en las preferencias, así que cerrar y abrir la app no adelanta las
 * descargas. Al activar el modo en Ajustes se descarga uno enseguida; al desactivarlo se cancela lo pendiente.
 */
public class OfflineModeScheduler {

    public static final String UNIQUE_WORK_NAME = "offline-cache-download";
    public static final String BACKGROUND_WORK_NAME = "offline-cache-background";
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
        AppPreferences preferences = new AppPreferences(context);
        if (!preferences.isOfflineModeEnabled() || !preferences.isOfflineBackgroundDownloadEnabled()) return;
        // La cadena en segundo plano empieza cuando tocaba la siguiente descarga (si ya hay una, se respeta)
        long waitMillis = Math.max(0, getNextDownloadAt(context) - System.currentTimeMillis());
        WorkManager.getInstance(context).enqueueUniqueWork(BACKGROUND_WORK_NAME, ExistingWorkPolicy.KEEP,
                buildDownloadRequest(waitMillis, true));
    }

    /**
     * Programa la siguiente descarga de la cadena en segundo plano dentro de 5-10 minutos. La llama el worker de la
     * cadena al terminar: se añade detrás de él para no cancelarse a sí mismo.
     */
    public static void scheduleNextBackgroundDownload(Context context) {
        long delayMillis = OfflineCachePolicy.randomDownloadDelayMillis(new Random());
        setNextDownloadAt(context, System.currentTimeMillis() + delayMillis);
        WorkManager.getInstance(context).enqueueUniqueWork(BACKGROUND_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE,
                buildDownloadRequest(delayMillis, true));
    }

    /**
     * @param delayMillis Espera antes de empezar
     * @param backgroundChain true si es de la cadena de segundo plano (con la app cerrada)
     * @return Descarga con Wi-Fi (red sin límite de datos), almacenamiento y batería no bajos
     */
    private static OneTimeWorkRequest buildDownloadRequest(long delayMillis, boolean backgroundChain) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresStorageNotLow(true)
                .setRequiresBatteryNotLow(true)
                .build();
        Data inputData = new Data.Builder().putBoolean(OfflineCacheWorker.KEY_BACKGROUND_CHAIN, backgroundChain).build();
        return new OneTimeWorkRequest.Builder(OfflineCacheWorker.class)
                .setConstraints(constraints)
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(inputData)
                .build();
    }

    /** Programa la siguiente vuelta según el momento guardado (o ya mismo si ese momento ha pasado). */
    private void scheduleNextTick() {
        mainHandler.removeCallbacks(downloadTick);
        if (!appInForeground || !isOfflineModeEnabled()) return;
        long waitMillis = Math.max(0, getNextDownloadAt(context) - System.currentTimeMillis());
        mainHandler.postDelayed(downloadTick, waitMillis);
    }

    /** Encola una descarga y fija la siguiente dentro de 5-10 minutos. */
    private void runTick() {
        if (!appInForeground || !isOfflineModeEnabled()) return;
        enqueueDownload();
        setNextDownloadAt(context, System.currentTimeMillis() + OfflineCachePolicy.randomDownloadDelayMillis(random));
        scheduleNextTick();
    }

    /** Encola una descarga ya. Si hay una pendiente o en curso no se duplica. */
    private void enqueueDownload() {
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP,
                buildDownloadRequest(0, false));
    }

    private void onOfflineModeChanged() {
        if (isOfflineModeEnabled()) {
            // Recién activado: la primera descarga empieza ya
            setNextDownloadAt(context, 0);
            scheduleNextTick();
        } else {
            mainHandler.removeCallbacks(downloadTick);
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME);
            WorkManager.getInstance(context).cancelUniqueWork(BACKGROUND_WORK_NAME);
        }
    }

    /** Al desactivar las descargas en segundo plano se cancela la cadena (la app está abierta: sigue el temporizador). */
    private void onBackgroundDownloadChanged() {
        if (!new AppPreferences(context).isOfflineBackgroundDownloadEnabled()) {
            WorkManager.getInstance(context).cancelUniqueWork(BACKGROUND_WORK_NAME);
        }
    }

    private boolean isOfflineModeEnabled() {
        return new AppPreferences(context).isOfflineModeEnabled();
    }

    private static long getNextDownloadAt(Context context) {
        return getStatePreferences(context).getLong(KEY_NEXT_DOWNLOAD_AT, 0);
    }

    private static void setNextDownloadAt(Context context, long nextDownloadAtMillis) {
        getStatePreferences(context).edit().putLong(KEY_NEXT_DOWNLOAD_AT, nextDownloadAtMillis).apply();
    }

    private static SharedPreferences getStatePreferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(STATE_PREFERENCES, Context.MODE_PRIVATE);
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
            if (AppPreferences.KEY_OFFLINE_BACKGROUND_DOWNLOAD.equals(key)) onBackgroundDownloadChanged();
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
