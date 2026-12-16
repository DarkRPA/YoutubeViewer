package com.eryos.youtuberviewer.extractor;

import android.content.Context;
import android.util.Log;

import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLException;

/**
 * Inicializa una sola vez el runtime de Python + yt-dlp + ffmpeg empaquetado por youtubedl-android.
 * La librería ya pasa a yt-dlp el runtime JavaScript QuickJS incluido ({@code --js-runtimes quickjs:...})
 * y la ruta de ffmpeg, necesarios para resolver los retos de YouTube y unir vídeo y audio.
 */
public final class YtDlpRuntime {

    private static final String TAG = "YtDlpRuntime";
    private static volatile boolean initialized;

    private YtDlpRuntime() {
    }

    /**
     * Inicializa el runtime si aún no lo está. La primera llamada extrae Python al disco y tarda
     * varios segundos, por lo que debe llamarse desde un hilo de fondo.
     * @param context Contexto de la aplicación
     * @throws YoutubeDLException Si la inicialización falla
     */
    public static synchronized void ensureInitialized(Context context) throws YoutubeDLException {
        if (initialized) return;
        Context applicationContext = context.getApplicationContext();
        YoutubeDL.getInstance().init(applicationContext);
        FFmpeg.getInstance().init(applicationContext);
        initialized = true;
        Log.i(TAG, "yt-dlp listo, versión " + YoutubeDL.getInstance().versionName(applicationContext));
    }

    /**
     * @param context Contexto de la aplicación
     * @return Versión instalada de yt-dlp o "desconocida"
     */
    public static String getInstalledVersion(Context context) {
        String version = YoutubeDL.getInstance().versionName(context.getApplicationContext());
        return version == null ? "desconocida" : version;
    }
}
