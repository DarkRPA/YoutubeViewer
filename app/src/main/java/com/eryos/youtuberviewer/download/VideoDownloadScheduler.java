package com.eryos.youtuberviewer.download;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

/**
 * Punto de entrada para encolar descargas de vídeo.
 */
public final class VideoDownloadScheduler {

    private static final String UNIQUE_WORK_PREFIX = "download-";
    /** Etiqueta común a todas las descargas (la usa la pestaña Descargas para listarlas). */
    public static final String ALL_DOWNLOADS_TAG = UNIQUE_WORK_PREFIX + "all";

    private VideoDownloadScheduler() {
    }

    /**
     * Encola la descarga. Si ese vídeo ya se está descargando no se duplica.
     * @param context Contexto
     * @param videoId Identificador del vídeo
     * @param title Título para las notificaciones (puede ser null)
     */
    public static void enqueue(Context context, String videoId, String title) {
        Data inputData = new Data.Builder()
                .putString(VideoDownloadWorker.KEY_VIDEO_ID, videoId)
                .putString(VideoDownloadWorker.KEY_TITLE, title)
                .build();
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(VideoDownloadWorker.class)
                .setInputData(inputData)
                .setConstraints(constraints)
                .addTag(ALL_DOWNLOADS_TAG)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK_PREFIX + videoId, ExistingWorkPolicy.KEEP, request);
    }
}
