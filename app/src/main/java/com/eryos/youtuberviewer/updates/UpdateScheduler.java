package com.eryos.youtuberviewer.updates;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * Programa las actualizaciones independientes de yt-dlp y de las reglas del AdBlock.
 */
public final class UpdateScheduler {

    public static final String MANUAL_UPDATE_TAG = "manual-update";

    private static final String PERIODIC_YTDLP_WORK = "periodic-ytdlp-update";
    private static final String PERIODIC_ADBLOCK_WORK = "periodic-adblock-update";
    private static final String MANUAL_YTDLP_WORK = "manual-ytdlp-update";
    private static final String MANUAL_ADBLOCK_WORK = "manual-adblock-update";
    private static final long UPDATE_INTERVAL_HOURS = 24;

    private UpdateScheduler() {
    }

    /**
     * Programa la comprobación diaria (si ya estaba programada se mantiene).
     * @param context Contexto
     */
    public static void schedulePeriodicUpdates(Context context) {
        WorkManager workManager = WorkManager.getInstance(context);
        PeriodicWorkRequest ytDlpRequest = new PeriodicWorkRequest.Builder(YtDlpUpdateWorker.class,
                UPDATE_INTERVAL_HOURS, TimeUnit.HOURS).setConstraints(networkConstraints()).build();
        PeriodicWorkRequest adBlockRequest = new PeriodicWorkRequest.Builder(AdBlockRulesUpdateWorker.class,
                UPDATE_INTERVAL_HOURS, TimeUnit.HOURS).setConstraints(networkConstraints()).build();

        workManager.enqueueUniquePeriodicWork(PERIODIC_YTDLP_WORK, ExistingPeriodicWorkPolicy.KEEP, ytDlpRequest);
        workManager.enqueueUniquePeriodicWork(PERIODIC_ADBLOCK_WORK, ExistingPeriodicWorkPolicy.KEEP, adBlockRequest);
    }

    /**
     * Lanza ahora mismo la comprobación de ambas actualizaciones (botón "Actualizar ahora").
     * @param context Contexto
     */
    public static void runUpdatesNow(Context context) {
        WorkManager workManager = WorkManager.getInstance(context);
        OneTimeWorkRequest ytDlpRequest = new OneTimeWorkRequest.Builder(YtDlpUpdateWorker.class)
                .setConstraints(networkConstraints()).addTag(MANUAL_UPDATE_TAG).build();
        OneTimeWorkRequest adBlockRequest = new OneTimeWorkRequest.Builder(AdBlockRulesUpdateWorker.class)
                .setConstraints(networkConstraints()).addTag(MANUAL_UPDATE_TAG).build();

        workManager.enqueueUniqueWork(MANUAL_YTDLP_WORK, ExistingWorkPolicy.REPLACE, ytDlpRequest);
        workManager.enqueueUniqueWork(MANUAL_ADBLOCK_WORK, ExistingWorkPolicy.REPLACE, adBlockRequest);
    }

    private static Constraints networkConstraints() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }
}
