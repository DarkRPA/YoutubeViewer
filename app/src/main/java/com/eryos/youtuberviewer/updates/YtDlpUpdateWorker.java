package com.eryos.youtuberviewer.updates;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.eryos.youtuberviewer.extractor.YtDlpRuntime;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLException;

/**
 * Actualiza yt-dlp a la última versión publicada en GitHub, independientemente de la versión de la app.
 * La librería descarga la nueva versión al almacenamiento privado y la usa a partir de ese momento.
 */
public class YtDlpUpdateWorker extends Worker {

    public static final String KEY_RESULT = "result";
    public static final String KEY_VERSION = "version";

    private static final String TAG = "YtDlpUpdate";

    public YtDlpUpdateWorker(@NonNull Context context, @NonNull WorkerParameters workerParameters) {
        super(context, workerParameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        try {
            YtDlpRuntime.ensureInitialized(context);
            YoutubeDL.UpdateStatus status = YoutubeDL.getInstance().updateYoutubeDL(context, resolveUpdateChannel(context));
            String version = YtDlpRuntime.getInstalledVersion(context);
            new UpdateStatusStore(context).recordYtDlpCheck(String.valueOf(status), version);
            Log.i(TAG, "Actualización de yt-dlp: " + status + " (versión " + version + ")");
            return Result.success(new Data.Builder()
                    .putString(KEY_RESULT, String.valueOf(status))
                    .putString(KEY_VERSION, version)
                    .build());
        } catch (YoutubeDLException updateError) {
            Log.w(TAG, "No se ha podido actualizar yt-dlp", updateError);
            new UpdateStatusStore(context).recordYtDlpCheck("ERROR: " + updateError.getMessage(),
                    YtDlpRuntime.getInstalledVersion(context));
            return Result.retry();
        }
    }

    private YoutubeDL.UpdateChannel resolveUpdateChannel(Context context) {
        String channel = new AppPreferences(context).getYtDlpUpdateChannel();
        if (AppPreferences.UPDATE_CHANNEL_NIGHTLY.equals(channel)) return YoutubeDL.UpdateChannel._NIGHTLY;
        return YoutubeDL.UpdateChannel._STABLE;
    }
}
