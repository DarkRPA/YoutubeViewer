package com.eryos.youtuberviewer.extractor;

import android.content.Context;
import android.util.Log;

import com.eryos.youtuberviewer.browser.YoutubeUrls;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLException;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import com.yausername.youtubedl_android.YoutubeDLResponse;

import java.io.File;
import java.io.IOException;

/**
 * Obtiene con yt-dlp la información y los streams de un vídeo de YouTube.
 * Las extracciones se guardan en una caché compartida para que abrir un vídeo ya pre-extraído sea inmediato.
 */
public class YtDlpStreamExtractor {

    private static final String TAG = "YtDlpExtractor";
    private static final ExtractionCache SHARED_CACHE = new ExtractionCache();

    private final Context applicationContext;
    private final AppPreferences preferences;
    private final Gson gson = new Gson();

    public YtDlpStreamExtractor(Context context) {
        this.applicationContext = context.getApplicationContext();
        this.preferences = new AppPreferences(applicationContext);
    }

    /**
     * Error de extracción con un mensaje apto para mostrar al usuario.
     */
    public static class ExtractionException extends Exception {
        public ExtractionException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * Devuelve la información del vídeo, usando la caché si es posible. Bloquea el hilo actual
     * (de 2 a 5 segundos si no está cacheado), así que nunca debe llamarse desde el hilo principal.
     * @param videoId Identificador del vídeo
     * @return Información del vídeo con todos sus formatos
     * @throws ExtractionException Si yt-dlp falla o su salida no es válida
     */
    public StreamInfo extract(String videoId) throws ExtractionException {
        StreamInfo cached = SHARED_CACHE.get(videoId);
        if (cached != null) return cached;

        try {
            YtDlpRuntime.ensureInitialized(applicationContext);
            YoutubeDLResponse response = YoutubeDL.getInstance().execute(buildRequest(videoId));
            StreamInfo streamInfo = gson.fromJson(response.getOut(), StreamInfo.class);
            if (streamInfo == null || streamInfo.getFormatsOrEmpty().isEmpty()) {
                throw new ExtractionException("yt-dlp no ha devuelto formatos para el vídeo", null);
            }
            SHARED_CACHE.put(videoId, streamInfo);
            return streamInfo;
        } catch (YoutubeDLException ytDlpError) {
            Log.e(TAG, "Fallo de yt-dlp extrayendo " + videoId, ytDlpError);
            throw new ExtractionException("yt-dlp no ha podido obtener el vídeo: " + ytDlpError.getMessage(), ytDlpError);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ExtractionException("Extracción cancelada", interrupted);
        } catch (YoutubeDL.CanceledException canceled) {
            throw new ExtractionException("Extracción cancelada", canceled);
        } catch (JsonSyntaxException invalidJson) {
            throw new ExtractionException("Respuesta de yt-dlp no válida", invalidJson);
        }
    }

    /**
     * Descarta la extracción cacheada (por ejemplo si las URLs han caducado y la reproducción falla).
     * @param videoId Identificador del vídeo
     */
    public void invalidateCache(String videoId) {
        SHARED_CACHE.invalidate(videoId);
    }

    /**
     * Construye la petición a yt-dlp. Se pide el JSON completo sin descargar nada.
     */
    private YoutubeDLRequest buildRequest(String videoId) {
        YoutubeDLRequest request = new YoutubeDLRequest(YoutubeUrls.buildWatchUrl(videoId));
        request.addOption("--dump-json");
        request.addOption("--no-playlist");
        request.addOption("--no-warnings");
        appendCookiesIfEnabled(request);
        return request;
    }

    /**
     * Añade las cookies de la sesión del WebView si el usuario lo permite en Ajustes.
     * @param request Petición a completar
     */
    public void appendCookiesIfEnabled(YoutubeDLRequest request) {
        if (!preferences.isSessionSharedWithYtDlp()) return;
        try {
            File cookieFile = YoutubeCookieExporter.exportToNetscapeFile(applicationContext);
            if (cookieFile != null) request.addOption("--cookies", cookieFile.getAbsolutePath());
        } catch (IOException cookieError) {
            Log.w(TAG, "No se han podido exportar las cookies; se continúa sin sesión", cookieError);
        }
    }
}
