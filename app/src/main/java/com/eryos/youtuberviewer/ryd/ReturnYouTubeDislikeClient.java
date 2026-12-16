package com.eryos.youtuberviewer.ryd;

import com.eryos.youtuberviewer.network.HttpClients;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

import java.io.IOException;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Cliente de la API pública de Return YouTube Dislike (https://returnyoutubedislike.com), la extensión
 * que recupera el número de "no me gusta" que YouTube ocultó. Los dislikes son una estimación basada en
 * datos históricos y en los usuarios de la extensión.
 */
public class ReturnYouTubeDislikeClient {

    private static final String API_HOST = "returnyoutubedislikeapi.com";
    /**
     * La API está detrás de Cloudflare, que puede rechazar el User-Agent por defecto de OkHttp:
     * se identifica como un navegador, igual que la extensión.
     */
    private static final String BROWSER_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";

    /** Resiste a filtros de DNS que bloquean el dominio (ver {@link HttpClients#blockedDomainResistantClient()}). */
    private final OkHttpClient httpClient = HttpClients.blockedDomainResistantClient();
    private final Gson gson = new Gson();

    /**
     * Consulta los votos de un vídeo. Bloquea el hilo: llamar en segundo plano.
     * @param videoId Identificador del vídeo
     * @return Votos del vídeo
     * @throws IOException Si falla la red o la respuesta no es válida
     */
    public VideoVotes fetchVotes(String videoId) throws IOException {
        HttpUrl url = new HttpUrl.Builder()
                .scheme("https")
                .host(API_HOST)
                .addPathSegment("votes")
                .addQueryParameter("videoId", videoId)
                .build();
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "application/json")
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) throw new IOException("Return YouTube Dislike HTTP " + response.code());
            return parseVotes(body.string());
        }
    }

    /**
     * @param json Respuesta de {@code /votes}
     * @return Votos
     * @throws IOException Si el JSON no es válido
     */
    VideoVotes parseVotes(String json) throws IOException {
        try {
            VideoVotes votes = gson.fromJson(json, VideoVotes.class);
            if (votes == null) throw new IOException("Respuesta vacía de Return YouTube Dislike");
            return votes;
        } catch (JsonSyntaxException invalidJson) {
            throw new IOException("Respuesta de Return YouTube Dislike no válida", invalidJson);
        }
    }
}
