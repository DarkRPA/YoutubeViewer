package com.eryos.youtuberviewer.offline;

import android.content.Context;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.ForegroundInfo;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.eryos.youtuberviewer.browser.YoutubeUrls;
import com.eryos.youtuberviewer.extractor.HardwareCodecSupport;
import com.eryos.youtuberviewer.extractor.YtDlpRuntime;
import com.eryos.youtuberviewer.extractor.YtDlpStreamExtractor;
import com.eryos.youtuberviewer.innertube.YoutubeRepository;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.network.HttpClients;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLException;
import com.yausername.youtubedl_android.YoutubeDLRequest;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Random;
import java.util.concurrent.locks.ReentrantLock;

import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Guarda un vídeo al azar en 480p en la caché del modo sin conexión: limpia lo caducado, elige el vídeo, lo
 * descarga con yt-dlp (vídeo + audio unidos con ffmpeg), hace sitio si la caché está llena y lo registra con su
 * miniatura. Lo encola {@link OfflineModeScheduler} cada 5-10 minutos, solo con Wi-Fi: con la app abierta, o
 * como cadena en segundo plano si el usuario lo ha activado (cada ejecución de la cadena programa la siguiente).
 * Un cerrojo impide que dos descargas (la de primer plano y la de la cadena) coincidan.
 *
 * Los errores no se reintentan: la siguiente vuelta del planificador ya probará con otro vídeo.
 */
public class OfflineCacheWorker extends Worker {

    /** Dato de entrada: true si el trabajo pertenece a la cadena de segundo plano. */
    public static final String KEY_BACKGROUND_CHAIN = "background_chain";
    private static final ReentrantLock DOWNLOAD_LOCK = new ReentrantLock();

    private static final String TAG = "OfflineCacheWorker";
    private static final String PROCESS_ID = "offline-cache-download";
    private static final String WORKING_DIRECTORY = "offline_download";
    /** Espacio libre mínimo que se deja en el dispositivo antes de descargar otro vídeo. */
    private static final long MIN_FREE_BYTES = 1536L * 1024 * 1024;
    private static final String TEMPORARY_SUFFIX_PART = ".part";
    private static final String TEMPORARY_SUFFIX_YTDL = ".ytdl";

    private final OfflineNotificationHelper notificationHelper;

    public OfflineCacheWorker(@NonNull Context context, @NonNull WorkerParameters workerParameters) {
        super(context, workerParameters);
        this.notificationHelper = new OfflineNotificationHelper(context);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        AppPreferences preferences = new AppPreferences(context);
        if (!preferences.isOfflineModeEnabled()) return Result.success();
        boolean backgroundChain = getInputData().getBoolean(KEY_BACKGROUND_CHAIN, false);
        boolean appInForeground = OfflineModeScheduler.isAppInForeground();
        boolean backgroundAllowed = preferences.isOfflineBackgroundDownloadEnabled();

        // Con la app abierta manda el temporizador de primer plano: la cadena se detiene hasta que se vuelva a salir
        if (backgroundChain && (appInForeground || !backgroundAllowed)) return Result.success();
        // Una descarga de primer plano que esperaba al Wi-Fi solo sigue con la app cerrada si se permite
        if (!backgroundChain && !appInForeground && !backgroundAllowed) return Result.success();

        if (!DOWNLOAD_LOCK.tryLock()) {
            if (backgroundChain) OfflineModeScheduler.scheduleNextBackgroundDownload(context);
            return Result.success();
        }
        try {
            return downloadOneVideo(context);
        } finally {
            DOWNLOAD_LOCK.unlock();
            if (backgroundChain && !isStopped() && !OfflineModeScheduler.isAppInForeground()) {
                OfflineModeScheduler.scheduleNextBackgroundDownload(context);
            }
        }
    }

    /** Limpia la caché y guarda un vídeo nuevo (si hay sitio en el dispositivo y se encuentra alguno). */
    private Result downloadOneVideo(Context context) {
        OfflineCacheStore store = OfflineCacheStore.getInstance(context);
        store.applyPolicy(System.currentTimeMillis(), 0);
        File workingDirectory = new File(context.getCacheDir(), WORKING_DIRECTORY);
        try {
            if (store.getVideosDirectory().getUsableSpace() < MIN_FREE_BYTES) {
                Log.i(TAG, "Poco espacio libre: no se guarda ningún vídeo");
                return Result.success();
            }
            VideoItem video = new OfflineCandidateSource(YoutubeRepository.getInstance(context), new Random())
                    .findVideoToCache(store.getVideoIds());
            if (video == null) return Result.success();

            showForegroundNotification(video.title);
            resetDirectory(workingDirectory);
            YtDlpRuntime.ensureInitialized(context);
            YoutubeDL.getInstance().execute(buildRequest(video.videoId, workingDirectory), PROCESS_ID, null);
            File downloadedFile = findDownloadedFile(workingDirectory);
            if (isStopped()) return Result.failure();

            store.applyPolicy(System.currentTimeMillis(), 1);
            saveIntoCache(store, video, downloadedFile);
            return Result.success();
        } catch (YoutubeDL.CanceledException | InterruptedException canceled) {
            return Result.failure();
        } catch (YoutubeDLException | IOException | RuntimeException downloadError) {
            Log.w(TAG, "No se ha podido guardar un vídeo sin conexión", downloadError);
            return Result.success();
        } finally {
            deleteRecursively(workingDirectory);
        }
    }

    @Override
    public void onStopped() {
        super.onStopped();
        YoutubeDL.getInstance().destroyProcessById(PROCESS_ID);
    }

    /**
     * Orden de yt-dlp: vídeo de hasta 480p con el mejor audio (o un formato combinado si no hay separados),
     * prefiriendo justo 480p y el códec más eficiente que el dispositivo reproduce.
     */
    private YoutubeDLRequest buildRequest(String videoId, File workingDirectory) {
        int height = OfflineCachePolicy.VIDEO_HEIGHT;
        YoutubeDLRequest request = new YoutubeDLRequest(YoutubeUrls.buildWatchUrl(videoId));
        request.addOption("-f", "bv*[height<=" + height + "]+ba/b[height<=" + height + "]/wv*+ba/w");
        request.addOption("-S", "res:" + height + ",vcodec:" + HardwareCodecSupport.getYtDlpCodecSortValue() + ",br");
        request.addOption("--merge-output-format", "mp4/mkv");
        request.addOption("--no-playlist");
        request.addOption("--no-mtime");
        request.addOption("-o", new File(workingDirectory, videoId + ".%(ext)s").getAbsolutePath());
        new YtDlpStreamExtractor(getApplicationContext()).appendCookiesIfEnabled(request);
        return request;
    }

    /** Mueve el vídeo a la caché, descarga la miniatura y lo registra en el índice. */
    private void saveIntoCache(OfflineCacheStore store, VideoItem video, File downloadedFile) throws IOException {
        File videoFile = new File(store.getVideosDirectory(), downloadedFile.getName());
        moveFile(downloadedFile, videoFile);

        OfflineVideo entry = new OfflineVideo();
        entry.videoId = video.videoId;
        entry.title = video.title;
        entry.channelName = video.channelName;
        entry.durationText = video.durationText;
        entry.videoFileName = videoFile.getName();
        entry.thumbnailFileName = downloadThumbnail(video, store.getThumbnailsDirectory());
        entry.downloadedAtMillis = System.currentTimeMillis();
        entry.sizeBytes = videoFile.length();
        store.add(entry);
    }

    /**
     * @return Nombre del fichero de la miniatura guardada, o null si no se ha podido descargar (no es grave)
     */
    private String downloadThumbnail(VideoItem video, File thumbnailsDirectory) {
        if (video.thumbnailUrl == null) return null;
        File thumbnailFile = new File(thumbnailsDirectory, video.videoId + ".jpg");
        Request request = new Request.Builder().url(video.thumbnailUrl).build();
        try (Response response = HttpClients.fastPathClient().newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) return null;
            try (InputStream input = body.byteStream(); OutputStream output = new FileOutputStream(thumbnailFile)) {
                copy(input, output);
            }
            return thumbnailFile.getName();
        } catch (IOException | IllegalArgumentException thumbnailError) {
            thumbnailFile.delete();
            return null;
        }
    }

    private void showForegroundNotification(String videoTitle) {
        ForegroundInfo foregroundInfo;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            foregroundInfo = new ForegroundInfo(OfflineNotificationHelper.NOTIFICATION_ID,
                    notificationHelper.buildProgressNotification(videoTitle), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            foregroundInfo = new ForegroundInfo(OfflineNotificationHelper.NOTIFICATION_ID,
                    notificationHelper.buildProgressNotification(videoTitle));
        }
        try {
            setForegroundAsync(foregroundInfo).get();
        } catch (Exception foregroundNotAllowed) {
            // Sin servicio en primer plano la descarga sigue; solo puede cortarse si tarda más de 10 minutos
            Log.w(TAG, "No se ha podido pasar a primer plano", foregroundNotAllowed);
        }
    }

    // ---------------------------------------------------------------- Ficheros

    /**
     * @return El fichero final (el mayor que no sea temporal) del directorio de trabajo
     */
    private static File findDownloadedFile(File workingDirectory) throws IOException {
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

    private static void moveFile(File source, File target) throws IOException {
        if (source.renameTo(target)) return;
        try (InputStream input = new FileInputStream(source); OutputStream output = new FileOutputStream(target)) {
            copy(input, output);
        }
        source.delete();
    }

    private static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        int read;
        while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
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
}
