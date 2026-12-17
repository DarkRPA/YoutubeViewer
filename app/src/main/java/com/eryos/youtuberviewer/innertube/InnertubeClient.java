package com.eryos.youtuberviewer.innertube;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.eryos.youtuberviewer.network.HttpClients;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Cliente de la API interna de YouTube (Innertube, {@code youtubei/v1}), la misma que usa la web.
 * Si hay sesión iniciada envía las cookies y la firma {@code SAPISIDHASH}, de modo que las respuestas
 * son las personalizadas de la cuenta del usuario. No contiene lógica de interpretación: devuelve el JSON.
 */
public class InnertubeClient {

    public static final String YOUTUBE_ORIGIN = "https://www.youtube.com";
    private static final String API_BASE_URL = YOUTUBE_ORIGIN + "/youtubei/v1/";
    private static final String WEB_CLIENT_NAME = "WEB";
    private static final String WEB_CLIENT_NAME_ID = "1";
    /** Versión conocida del cliente web por si no se puede leer la actual. */
    static final String FALLBACK_CLIENT_VERSION = "2.20261216.00.00";
    private static final String DESKTOP_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");
    private static final Pattern CLIENT_VERSION_PATTERN = Pattern.compile("\"INNERTUBE_CLIENT_VERSION\":\"([^\"]+)\"");
    private static final Pattern VISITOR_DATA_PATTERN = Pattern.compile("\"VISITOR_DATA\":\"([^\"]+)\"");
    private static final long CLIENT_CONFIG_MAX_AGE_MILLIS = TimeUnit.HOURS.toMillis(24);

    /** Proporciona las cookies de la sesión del usuario (cadena vacía si no hay sesión). */
    public interface CookieProvider {
        String getYoutubeCookieHeader();
    }

    /** Persiste la configuración del cliente (versión y visitorData) entre ejecuciones. */
    public interface ClientConfigStore {
        ClientConfig load();

        void save(ClientConfig config);
    }

    /** Versión del cliente web e identificador de visitante que exige Innertube. */
    public static class ClientConfig {
        public String clientVersion;
        public String visitorData;
        public long fetchedAtMillis;
    }

    private final OkHttpClient httpClient;
    private final OkHttpClient fastPathHttpClient;
    private final CookieProvider cookieProvider;
    private final ClientConfigStore configStore;
    private ClientConfig clientConfig;

    public InnertubeClient(CookieProvider cookieProvider, ClientConfigStore configStore) {
        this(cookieProvider, configStore, new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build());
    }

    /**
     * Constructor con cliente HTTP propio (pruebas, proxys).
     */
    InnertubeClient(CookieProvider cookieProvider, ClientConfigStore configStore, OkHttpClient httpClient) {
        this.cookieProvider = cookieProvider;
        this.configStore = configStore;
        this.httpClient = httpClient;
        this.fastPathHttpClient = HttpClients.fastPathClient();
    }

    /** Página de exploración por identificador (FEwhat_to_watch = inicio, FEsubscriptions = suscripciones). */
    public JsonObject browse(String browseId) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("browseId", browseId);
        return post("browse", body);
    }

    /** Página siguiente de cualquier {@code browse}. */
    public JsonObject browseContinuation(String continuationToken) throws IOException {
        return post("browse", continuationBody(continuationToken));
    }

    /** Búsqueda de texto. */
    public JsonObject search(String query) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("query", query);
        return post("search", body);
    }

    /** Página siguiente de una búsqueda. */
    public JsonObject searchContinuation(String continuationToken) throws IOException {
        return post("search", continuationBody(continuationToken));
    }

    /** Página de un vídeo: información, relacionados y token de comentarios. */
    public JsonObject next(String videoId) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("videoId", videoId);
        return post("next", body);
    }

    /** Continuación de {@code next}: comentarios o más relacionados. */
    public JsonObject nextContinuation(String continuationToken) throws IOException {
        return post("next", continuationBody(continuationToken));
    }

    /**
     * Pide el reproductor de un vídeo con un cliente alternativo (por defecto el de iOS), que devuelve
     * URLs de stream directas. No se envían las cookies de la web: ese cliente no las acepta.
     * @param videoId Vídeo
     * @param clientConfig Cliente con el que identificarse
     * @return Respuesta del endpoint player
     */
    public JsonObject playerWithClient(String videoId, FastPlayerClientConfig clientConfig) throws IOException {
        JsonObject client = new JsonObject();
        client.addProperty("clientName", clientConfig.clientName);
        client.addProperty("clientVersion", clientConfig.clientVersion);
        client.addProperty("deviceMake", clientConfig.deviceMake);
        client.addProperty("deviceModel", clientConfig.deviceModel);
        client.addProperty("osName", clientConfig.osName);
        client.addProperty("osVersion", clientConfig.osVersion);
        client.addProperty("hl", Locale.getDefault().getLanguage());
        String country = Locale.getDefault().getCountry();
        if (!country.isEmpty()) client.addProperty("gl", country);
        JsonObject context = new JsonObject();
        context.add("client", client);

        JsonObject body = new JsonObject();
        body.add("context", context);
        body.addProperty("videoId", videoId);
        body.addProperty("contentCheckOk", true);
        body.addProperty("racyCheckOk", true);

        Request request = new Request.Builder()
                .url(API_BASE_URL + "player?prettyPrint=false")
                .post(RequestBody.create(body.toString(), JSON_MEDIA_TYPE))
                .header("User-Agent", clientConfig.userAgent)
                .build();
        // Mismo cliente (solo IPv4) que descargará el stream: la URL queda ligada a esa IP
        try (Response response = fastPathHttpClient.newCall(request).execute()) {
            ResponseBody responseBody = response.body();
            if (!response.isSuccessful() || responseBody == null) {
                throw new IOException("Innertube player respondió HTTP " + response.code());
            }
            JsonElement parsed = JsonParser.parseString(responseBody.string());
            if (!parsed.isJsonObject()) throw new IOException("Respuesta de Innertube no válida");
            return parsed.getAsJsonObject();
        } catch (JsonParseException invalidJson) {
            throw new IOException("Respuesta de Innertube no válida", invalidJson);
        }
    }

    /**
     * Publica un comentario con la cuenta del usuario.
     * @param createCommentParams Parámetro de la página de comentarios ({@code CommentsPage.createCommentParams})
     * @param commentText Texto del comentario
     * @return Respuesta del endpoint
     */
    public JsonObject createComment(String createCommentParams, String commentText) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("createCommentParams", createCommentParams);
        body.addProperty("commentText", commentText);
        return post("comment/create_comment", body);
    }

    /**
     * Publica una respuesta a un comentario con la cuenta del usuario.
     * @param createReplyParams Parámetro del comentario ({@code CommentItem.createReplyParams})
     * @param replyText Texto de la respuesta
     * @return Respuesta del endpoint
     */
    public JsonObject createCommentReply(String createReplyParams, String replyText) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("createReplyParams", createReplyParams);
        body.addProperty("commentText", replyText);
        return post("comment/create_comment_reply", body);
    }

    /**
     * Suscribe al usuario a un canal.
     * @param channelId Canal ({@code UC…})
     * @param params Parámetro del botón de suscripción ({@code WatchPage.subscribeParams}); puede ser null
     */
    public JsonObject subscribe(String channelId, String params) throws IOException {
        return post("subscription/subscribe", subscriptionBody(channelId, params));
    }

    /**
     * Anula la suscripción del usuario a un canal.
     * @param params Parámetro del botón ({@code WatchPage.unsubscribeParams}); puede ser null
     */
    public JsonObject unsubscribe(String channelId, String params) throws IOException {
        return post("subscription/unsubscribe", subscriptionBody(channelId, params));
    }

    private JsonObject subscriptionBody(String channelId, String params) {
        JsonObject body = new JsonObject();
        JsonArray channelIds = new JsonArray();
        channelIds.add(channelId);
        body.add("channelIds", channelIds);
        if (params != null) body.addProperty("params", params);
        return body;
    }

    /** Secuencia de Shorts recomendada a partir de unos {@code sequenceParams}. */
    public JsonObject reelWatchSequence(String sequenceParams) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("sequenceParams", sequenceParams);
        return post("reel/reel_watch_sequence", body);
    }

    private JsonObject continuationBody(String continuationToken) {
        JsonObject body = new JsonObject();
        body.addProperty("continuation", continuationToken);
        return body;
    }

    /**
     * Envía la petición añadiendo el contexto del cliente y, si hay sesión, la autenticación.
     * @param endpoint Ruta relativa a {@code youtubei/v1/}
     * @param body Cuerpo específico del endpoint
     * @return JSON de respuesta
     * @throws IOException Si falla la red, el servidor responde con error o el JSON no es válido
     */
    private JsonObject post(String endpoint, JsonObject body) throws IOException {
        ClientConfig config = getClientConfig();
        body.add("context", buildContext(config));

        Request.Builder requestBuilder = new Request.Builder()
                .url(API_BASE_URL + endpoint + "?prettyPrint=false")
                .post(RequestBody.create(body.toString(), JSON_MEDIA_TYPE))
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Origin", YOUTUBE_ORIGIN)
                .header("Referer", YOUTUBE_ORIGIN + "/")
                .header("X-YouTube-Client-Name", WEB_CLIENT_NAME_ID)
                .header("X-YouTube-Client-Version", config.clientVersion);
        if (config.visitorData != null) requestBuilder.header("X-Goog-Visitor-Id", config.visitorData);
        appendAuthenticationHeaders(requestBuilder);

        try (Response response = httpClient.newCall(requestBuilder.build()).execute()) {
            ResponseBody responseBody = response.body();
            if (!response.isSuccessful() || responseBody == null) {
                throw new IOException("Innertube " + endpoint + " respondió HTTP " + response.code());
            }
            JsonElement parsed = JsonParser.parseString(responseBody.string());
            if (!parsed.isJsonObject()) throw new IOException("Respuesta de Innertube no válida");
            return parsed.getAsJsonObject();
        } catch (JsonParseException invalidJson) {
            throw new IOException("Respuesta de Innertube no válida", invalidJson);
        }
    }

    private JsonObject buildContext(ClientConfig config) {
        JsonObject client = new JsonObject();
        client.addProperty("clientName", WEB_CLIENT_NAME);
        client.addProperty("clientVersion", config.clientVersion);
        client.addProperty("hl", Locale.getDefault().getLanguage());
        String country = Locale.getDefault().getCountry();
        if (!country.isEmpty()) client.addProperty("gl", country);
        if (config.visitorData != null) client.addProperty("visitorData", config.visitorData);

        JsonObject context = new JsonObject();
        context.add("client", client);
        return context;
    }

    /**
     * Añade las cookies y la cabecera {@code Authorization} con las firmas SAPISIDHASH
     * (y sus variantes 1P/3P si existen las cookies correspondientes).
     */
    private void appendAuthenticationHeaders(Request.Builder requestBuilder) {
        String cookieHeader = cookieProvider.getYoutubeCookieHeader();
        if (cookieHeader == null || cookieHeader.isEmpty()) return;
        requestBuilder.header("Cookie", cookieHeader);

        String authorization = buildAuthorizationHeader(cookieHeader, System.currentTimeMillis() / 1000);
        if (authorization == null) return;
        requestBuilder.header("Authorization", authorization)
                .header("X-Origin", YOUTUBE_ORIGIN)
                .header("X-Goog-AuthUser", "0")
                .header("X-Youtube-Bootstrap-Logged-In", "true");
    }

    /**
     * @param cookieHeader Cookies de youtube.com
     * @param timestampSeconds Momento actual en segundos
     * @return Valor de {@code Authorization} o null si no hay cookie SAPISID
     */
    static String buildAuthorizationHeader(String cookieHeader, long timestampSeconds) {
        String sapisid = findCookie(cookieHeader, "SAPISID");
        String secure1p = findCookie(cookieHeader, "__Secure-1PAPISID");
        String secure3p = findCookie(cookieHeader, "__Secure-3PAPISID");
        if (sapisid == null) sapisid = secure3p;
        if (sapisid == null) return null;

        StringBuilder header = new StringBuilder("SAPISIDHASH ").append(signature(sapisid, timestampSeconds));
        if (secure1p != null) header.append(" SAPISID1PHASH ").append(signature(secure1p, timestampSeconds));
        if (secure3p != null) header.append(" SAPISID3PHASH ").append(signature(secure3p, timestampSeconds));
        return header.toString();
    }

    /**
     * Firma de Google: {@code <ts>_<sha1("<ts> <cookie> <origen>")>}.
     */
    static String signature(String cookieValue, long timestampSeconds) {
        String input = timestampSeconds + " " + cookieValue + " " + YOUTUBE_ORIGIN;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-1").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte hashByte : hash) hex.append(String.format("%02x", hashByte));
            return timestampSeconds + "_" + hex;
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String findCookie(String cookieHeader, String cookieName) {
        for (String cookiePair : cookieHeader.split(";")) {
            int separator = cookiePair.indexOf('=');
            if (separator <= 0) continue;
            if (cookiePair.substring(0, separator).trim().equals(cookieName)) {
                return cookiePair.substring(separator + 1).trim();
            }
        }
        return null;
    }

    /**
     * Obtiene la versión actual del cliente web (cacheada 24 h). Si no se puede leer se usa la conocida.
     */
    private synchronized ClientConfig getClientConfig() {
        if (clientConfig == null) clientConfig = configStore.load();
        boolean expired = clientConfig == null
                || System.currentTimeMillis() - clientConfig.fetchedAtMillis > CLIENT_CONFIG_MAX_AGE_MILLIS;
        if (expired) {
            ClientConfig fetched = fetchClientConfigFromHomepage();
            if (fetched != null) {
                clientConfig = fetched;
                configStore.save(fetched);
            }
        }
        if (clientConfig == null) {
            clientConfig = new ClientConfig();
            clientConfig.clientVersion = FALLBACK_CLIENT_VERSION;
        }
        return clientConfig;
    }

    private ClientConfig fetchClientConfigFromHomepage() {
        Request request = new Request.Builder()
                .url(YOUTUBE_ORIGIN + "/?hl=" + Locale.getDefault().getLanguage())
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Cookie", "CONSENT=YES+1")
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) return null;
            return parseClientConfig(body.string());
        } catch (IOException networkError) {
            return null;
        }
    }

    /**
     * @param homepageHtml HTML de youtube.com
     * @return Configuración leída de {@code ytcfg} o null si no aparece la versión
     */
    static ClientConfig parseClientConfig(String homepageHtml) {
        Matcher versionMatcher = CLIENT_VERSION_PATTERN.matcher(homepageHtml);
        if (!versionMatcher.find()) return null;
        ClientConfig config = new ClientConfig();
        config.clientVersion = versionMatcher.group(1);
        Matcher visitorMatcher = VISITOR_DATA_PATTERN.matcher(homepageHtml);
        if (visitorMatcher.find()) config.visitorData = visitorMatcher.group(1);
        config.fetchedAtMillis = System.currentTimeMillis();
        return config;
    }
}
