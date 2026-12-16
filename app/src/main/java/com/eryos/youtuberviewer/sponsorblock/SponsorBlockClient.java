package com.eryos.youtuberviewer.sponsorblock;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Cliente de la API pública de SponsorBlock (https://sponsor.ajay.app).
 *
 * Por privacidad se usa la consulta por prefijo de hash: solo se envían los 4 primeros caracteres
 * del SHA-256 del identificador del vídeo y el filtrado final se hace en el dispositivo, de modo que
 * el servidor no sabe qué vídeo se está viendo.
 */
public class SponsorBlockClient {

    private static final String API_HOST = "sponsor.ajay.app";
    private static final int HASH_PREFIX_LENGTH = 4;
    private static final int HTTP_NOT_FOUND = 404;

    private final OkHttpClient httpClient;
    private final Gson gson = new Gson();

    public SponsorBlockClient() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build();
    }

    /**
     * Respuesta de la API por prefijo de hash: un elemento por vídeo que comparte el prefijo.
     */
    static class VideoSegments {
        String videoID;
        List<SponsorSegment> segments;
    }

    /**
     * Descarga los segmentos saltables del vídeo. Bloquea el hilo: llamar en segundo plano.
     * @param videoId Identificador del vídeo
     * @param categories Categorías a consultar (sponsor, selfpromo, interaction...)
     * @return Segmentos saltables; lista vacía si el vídeo no tiene ninguno
     * @throws IOException Si falla la red o la respuesta no es válida
     */
    public List<SponsorSegment> fetchSkippableSegments(String videoId, Collection<String> categories) throws IOException {
        if (categories.isEmpty()) return new ArrayList<>();

        HttpUrl url = new HttpUrl.Builder()
                .scheme("https")
                .host(API_HOST)
                .addPathSegments("api/skipSegments")
                .addPathSegment(sha256Prefix(videoId))
                .addQueryParameter("categories", gson.toJson(categories))
                .addQueryParameter("actionTypes", "[\"" + SponsorSegment.ACTION_SKIP + "\"]")
                .build();

        Request request = new Request.Builder().url(url).build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (response.code() == HTTP_NOT_FOUND) return new ArrayList<>();
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) throw new IOException("SponsorBlock HTTP " + response.code());
            return parseHashPrefixResponse(body.string(), videoId);
        }
    }

    /**
     * Extrae de la respuesta por prefijo los segmentos saltables del vídeo indicado.
     * @param responseJson JSON devuelto por la API
     * @param videoId Vídeo buscado
     * @return Segmentos saltables del vídeo
     * @throws IOException Si el JSON no es válido
     */
    List<SponsorSegment> parseHashPrefixResponse(String responseJson, String videoId) throws IOException {
        Type listType = new TypeToken<List<VideoSegments>>() { }.getType();
        List<VideoSegments> videos;
        try {
            videos = gson.fromJson(responseJson, listType);
        } catch (JsonSyntaxException invalidJson) {
            throw new IOException("Respuesta de SponsorBlock no válida", invalidJson);
        }

        List<SponsorSegment> skippableSegments = new ArrayList<>();
        if (videos == null) return skippableSegments;
        for (VideoSegments video : videos) {
            if (!videoId.equals(video.videoID) || video.segments == null) continue;
            for (SponsorSegment segment : video.segments) {
                if (segment.isSkippable()) skippableSegments.add(segment);
            }
        }
        return skippableSegments;
    }

    private static String sha256Prefix(String value) throws IOException {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte hashByte : hash) hex.append(String.format("%02x", hashByte));
            return hex.substring(0, HASH_PREFIX_LENGTH);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IOException(impossible);
        }
    }
}
