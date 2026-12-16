package com.eryos.youtuberviewer.player;

import android.content.Context;
import android.net.Uri;

import com.eryos.youtuberviewer.extractor.SubtitleOption;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Descarga un subtítulo WebVTT a la caché antes de dárselo al reproductor. Así, si YouTube no lo sirve
 * (por ejemplo, un 429 por límite de peticiones), solo se avisa al usuario y el vídeo sigue reproduciéndose:
 * un subtítulo cargado directamente por el reproductor que fallase detendría toda la reproducción.
 */
public class SubtitleDownloader {

    private static final String WEBVTT_HEADER = "WEBVTT";

    private final File cacheDirectory;
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();

    public SubtitleDownloader(Context context) {
        this.cacheDirectory = new File(context.getCacheDir(), "subtitles");
    }

    /**
     * Bloquea el hilo: llamar en segundo plano.
     * @param videoId Vídeo al que pertenece
     * @param option Subtítulo elegido
     * @return URI del fichero local
     * @throws IOException Si no se puede descargar o no es WebVTT
     */
    public Uri download(String videoId, SubtitleOption option) throws IOException {
        File target = new File(cacheDirectory, videoId + "_" + option.languageCode.replaceAll("[^A-Za-z0-9-]", "")
                + (option.automatic ? "_auto" : "") + ".vtt");
        if (target.exists() && target.length() > 0) return Uri.fromFile(target);

        Request request = new Request.Builder().url(option.vttUrl).build();
        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) throw new IOException("Subtítulos: HTTP " + response.code());
            String content = body.string();
            if (!content.trim().toUpperCase(Locale.ROOT).startsWith(WEBVTT_HEADER)) {
                throw new IOException("La respuesta no es un subtítulo WebVTT");
            }
            if (!cacheDirectory.exists() && !cacheDirectory.mkdirs()) throw new IOException("No se puede crear la caché");
            try (OutputStream output = new FileOutputStream(target)) {
                output.write(content.getBytes(StandardCharsets.UTF_8));
            }
        }
        return Uri.fromFile(target);
    }
}
