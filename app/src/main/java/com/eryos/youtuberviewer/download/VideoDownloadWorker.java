package com.eryos.youtuberviewer.download;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.ForegroundInfo;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.eryos.youtuberviewer.browser.YoutubeUrls;
import com.eryos.youtuberviewer.extractor.HardwareCodecSupport;
import com.eryos.youtuberviewer.extractor.VideoCodecFamily;
import com.eryos.youtuberviewer.extractor.YtDlpRuntime;
import com.eryos.youtuberviewer.extractor.YtDlpStreamExtractor;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLException;
import com.yausername.youtubedl_android.YoutubeDLRequest;

import java.io.File;
import java.io.IOException;
import java.util.Set;

import kotlin.Unit;
import kotlin.jvm.functions.Function3;

/**
 * Descarga un vídeo con yt-dlp (vídeo y audio de mayor calidad hasta la altura máxima configurada,
 * unidos con ffmpeg) y lo publica en la carpeta de descargas. Se ejecuta como servicio en primer plano
 * con una notificación de progreso que permite cancelarla.
 */
public class VideoDownloadWorker extends Worker {

    public static final String KEY_VIDEO_ID = "video_id";
    public static final String KEY_TITLE = "title";
    public static final String KEY_PROGRESS = "progress";
    public static final String KEY_ERROR = "error";

    private static final String TAG = "VideoDownload";
    private static final String TEMPORARY_SUFFIX_PART = ".part";
    private static final String TEMPORARY_SUFFIX_YTDL = ".ytdl";

    private final DownloadNotificationHelper notificationHelper;
    private final String videoId;
    private final String title;
    private int lastReportedPercent = -1;

    public VideoDownloadWorker(@NonNull Context context, @NonNull WorkerParameters workerParameters) {
        super(context, workerParameters);
        this.notificationHelper = new DownloadNotificationHelper(context);
        this.videoId = workerParameters.getInputData().getString(KEY_VIDEO_ID);
        String inputTitle = workerParameters.getInputData().getString(KEY_TITLE);
        this.title = inputTitle == null || inputTitle.isEmpty() ? videoId : inputTitle;
    }

    @NonNull
    @Override
    public Result doWork() {
        if (videoId == null) return Result.failure();
        setForegroundAsync(createForegroundInfo(-1));
        setProgressAsync(buildProgressData(0));

        File workingDirectory = new File(getApplicationContext().getCacheDir(), "downloads/" + videoId);
        try {
            YtDlpRuntime.ensureInitialized(getApplicationContext());
            resetDirectory(workingDirectory);

            YoutubeDL.getInstance().execute(buildRequest(workingDirectory), processId(), new ProgressCallback());

            File downloadedFile = findDownloadedFile(workingDirectory);
            Uri publishedUri = new DownloadPublisher(getApplicationContext()).publish(downloadedFile);
            notificationHelper.showCompleted(videoId, title, publishedUri, DownloadPublisher.mimeTypeFor(downloadedFile.getName()));
            return Result.success();
        } catch (YoutubeDL.CanceledException | InterruptedException canceled) {
            return Result.failure();
        } catch (YoutubeDLException | IOException downloadError) {
            if (isStopped()) return Result.failure();
            Log.e(TAG, "Error descargando " + videoId, downloadError);
            notificationHelper.showFailed(videoId, title, String.valueOf(downloadError.getMessage()));
            return Result.failure(new Data.Builder().putString(KEY_ERROR, downloadError.getMessage()).build());
        } finally {
            deleteRecursively(workingDirectory);
        }
    }

    @Override
    public void onStopped() {
        super.onStopped();
        YoutubeDL.getInstance().destroyProcessById(processId());
    }

    /**
     * Construye la orden de yt-dlp: mejor vídeo + mejor audio, ordenados por resolución (hasta el máximo
     * configurado), fps, el códec más eficiente que el dispositivo decodifica por hardware y bitrate.
     */
    private YoutubeDLRequest buildRequest(File workingDirectory) {
        AppPreferences preferences = new AppPreferences(getApplicationContext());
        YoutubeDLRequest request = new YoutubeDLRequest(YoutubeUrls.buildWatchUrl(videoId));
        request.addOption("-f", "bv*+ba/b");
        request.addOption("-S", "res:" + preferences.getMaxVideoHeight() + ",fps,vcodec:" + bestDownloadCodecSortValue() + ",br");
        request.addOption("--merge-output-format", "mp4/mkv");
        request.addOption("--no-playlist");
        request.addOption("--no-mtime");
        request.addOption("-o", new File(workingDirectory, "%(title).150B [%(id)s].%(ext)s").getAbsolutePath());
        new YtDlpStreamExtractor(getApplicationContext()).appendCookiesIfEnabled(request);
        return request;
    }

    /**
     * Valor del criterio {@code vcodec} de {@code -S}: yt-dlp prefiere ese códec o cualquiera "peor",
     * así que se indica el mejor que el dispositivo puede reproducir con fluidez.
     */
    private String bestDownloadCodecSortValue() {
        Set<VideoCodecFamily> playableCodecs = HardwareCodecSupport.getPlayableCodecs();
        if (playableCodecs.contains(VideoCodecFamily.AV1)) return "av01";
        if (playableCodecs.contains(VideoCodecFamily.VP9)) return "vp9";
        return "h264";
    }

    private String processId() {
        return "download-" + videoId;
    }

    private ForegroundInfo createForegroundInfo(int progressPercent) {
        PendingIntent cancelIntent = WorkManager.getInstance(getApplicationContext()).createCancelPendingIntent(getId());
        Notification notification = notificationHelper.buildProgressNotification(title, progressPercent, cancelIntent);
        int notificationId = DownloadNotificationHelper.notificationIdFor(videoId);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return new ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        }
        return new ForegroundInfo(notificationId, notification);
    }

    /**
     * Actualiza la notificación solo cuando cambia el porcentaje entero, para no saturar el sistema.
     */
    private void reportProgress(float progressPercent) {
        int roundedPercent = Math.round(progressPercent);
        if (roundedPercent == lastReportedPercent) return;
        lastReportedPercent = roundedPercent;
        setProgressAsync(buildProgressData(roundedPercent));
        setForegroundAsync(createForegroundInfo(roundedPercent));
    }

    private Data buildProgressData(int percent) {
        return new Data.Builder()
                .putInt(KEY_PROGRESS, percent)
                .putString(KEY_TITLE, title)
                .putString(KEY_VIDEO_ID, videoId)
                .build();
    }

    /**
     * @return El fichero final (el mayor que no sea temporal) del directorio de trabajo
     */
    private File findDownloadedFile(File workingDirectory) throws IOException {
        File[] files = workingDirectory.listFiles();
        File largestFile = null;
        if (files != null) {
            for (File file : files) {
                String name = file.getName();
                if (name.endsWith(TEMPORARY_SUFFIX_PART) || name.endsWith(TEMPORARY_SUFFIX_YTDL)) continue;
                if (largestFile == null || file.length() > largestFile.length()) largestFile = file;
            }
        }
        if (largestFile == null) throw new IOException("yt-dlp no ha generado ningún fichero");
        return largestFile;
    }

    private static void resetDirectory(File directory) throws IOException {
        deleteRecursively(directory);
        if (!directory.mkdirs()) throw new IOException("No se puede crear " + directory);
    }

    private static void deleteRecursively(File file) {
        if (!file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) deleteRecursively(child);
        }
        file.delete();
    }

    /**
     * Recibe el progreso que yt-dlp imprime por consola.
     */
    private class ProgressCallback implements Function3<Float, Long, String, Unit> {
        @Override
        public Unit invoke(Float progressPercent, Long etaSeconds, String outputLine) {
            if (progressPercent != null && progressPercent >= 0) reportProgress(progressPercent);
            return Unit.INSTANCE;
        }
    }
}
