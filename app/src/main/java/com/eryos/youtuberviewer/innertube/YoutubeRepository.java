package com.eryos.youtuberviewer.innertube;

import android.content.Context;
import android.content.SharedPreferences;

import com.eryos.youtuberviewer.rules.RuleSet;
import com.eryos.youtuberviewer.rules.RemoteRulesRepository;
import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.innertube.model.CommentsPage;
import com.eryos.youtuberviewer.innertube.model.FeedPage;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.innertube.model.WatchPage;
import com.eryos.youtuberviewer.session.YoutubeSession;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.ui.feed.FeedType;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Fachada de datos de YouTube para la interfaz: pide a {@link InnertubeClient}, interpreta con los
 * parsers y aplica las preferencias del usuario (ocultar Shorts). Todos los métodos bloquean el hilo:
 * deben llamarse en segundo plano.
 */
public class YoutubeRepository {

    private static final String BROWSE_ID_HOME = "FEwhat_to_watch";
    private static final String BROWSE_ID_SUBSCRIPTIONS = "FEsubscriptions";
    private static final String SHORTS_SEED_QUERY = "#shorts";
    /** Al recargar el Inicio se buscan al menos estas recomendaciones nuevas... */
    private static final int MIN_FRESH_RECOMMENDATIONS = 10;
    /** ...pidiendo como máximo este número de páginas. */
    private static final int MAX_PAGES_FOR_FRESH_FEED = 4;
    /** Si incluso así quedan menos que esto, se muestra la primera página tal cual (mejor que un inicio vacío). */
    private static final int MIN_USEFUL_FRESH_RECOMMENDATIONS = 3;

    private static YoutubeRepository instance;

    private final InnertubeClient client;
    private final AppPreferences preferences;
    private final RemoteRulesRepository rulesRepository;
    private final RecommendationHistory recommendationHistory = new RecommendationHistory();
    private InnertubeRules cachedRules;
    private int cachedRulesVersion = -1;

    private YoutubeRepository(Context context) {
        Context applicationContext = context.getApplicationContext();
        this.client = new InnertubeClient(new WebViewSessionCookieProvider(),
                new SharedPreferencesConfigStore(applicationContext));
        this.preferences = new AppPreferences(applicationContext);
        this.rulesRepository = RemoteRulesRepository.getInstance(applicationContext);
    }

    public static synchronized YoutubeRepository getInstance(Context context) {
        if (instance == null) instance = new YoutubeRepository(context);
        return instance;
    }

    /**
     * Primera página de un feed.
     * @param feedType Inicio, suscripciones o búsqueda
     * @param query Texto de búsqueda (solo {@link FeedType#SEARCH})
     */
    public FeedPage loadFeed(FeedType feedType, String query) throws IOException {
        JsonObject response;
        if (feedType == FeedType.SEARCH) {
            response = client.search(query);
        } else if (feedType == FeedType.SUBSCRIPTIONS) {
            response = client.browse(BROWSE_ID_SUBSCRIPTIONS);
        } else {
            response = client.browse(BROWSE_ID_HOME);
        }
        return applyContentPreferences(new RendererWalker(getRules()).extractFeedPage(response));
    }

    /**
     * Inicio con recomendaciones nuevas (para la recarga): descarta las ya mostradas y, si quedan pocas,
     * sigue pidiendo páginas del feed.
     */
    public FeedPage loadFreshHomeFeed() throws IOException {
        Set<String> alreadyShown = recommendationHistory.snapshot();
        FeedPage firstPage = loadFeed(FeedType.HOME, null);
        FeedPage fresh = new FeedPage();
        fresh.items.addAll(RecommendationHistory.removeAlreadyShown(firstPage.items, alreadyShown));
        fresh.continuationToken = firstPage.continuationToken;

        int pagesRequested = 1;
        while (RecommendationHistory.countRecommendations(fresh.items) < MIN_FRESH_RECOMMENDATIONS
                && fresh.hasMore() && pagesRequested < MAX_PAGES_FOR_FRESH_FEED) {
            FeedPage nextPage = loadMoreFeed(FeedType.HOME, fresh.continuationToken);
            fresh.items.addAll(RecommendationHistory.removeAlreadyShown(nextPage.items, alreadyShown));
            fresh.continuationToken = nextPage.continuationToken;
            pagesRequested++;
        }
        if (RecommendationHistory.countRecommendations(fresh.items) < MIN_USEFUL_FRESH_RECOMMENDATIONS) return firstPage;
        return fresh;
    }

    /**
     * Registra los vídeos que se han mostrado en el Inicio (para no repetirlos al recargar).
     */
    public void recordHomeItemsShown(List<VideoItem> items) {
        recommendationHistory.recordShown(items);
    }

    /**
     * Página siguiente de un feed.
     * @param feedType Tipo del feed original
     * @param continuationToken Token de la página anterior
     */
    public FeedPage loadMoreFeed(FeedType feedType, String continuationToken) throws IOException {
        JsonObject response = feedType == FeedType.SEARCH
                ? client.searchContinuation(continuationToken)
                : client.browseContinuation(continuationToken);
        return applyContentPreferences(new RendererWalker(getRules()).extractFeedPage(response));
    }

    /** Información del vídeo, relacionados y token de comentarios. */
    public WatchPage loadWatchPage(String videoId) throws IOException {
        WatchPage page = new WatchPageParser(getRules()).parse(videoId, client.next(videoId));
        applyContentPreferences(page.related);
        return page;
    }

    /** Más vídeos relacionados. */
    public FeedPage loadMoreRelated(String continuationToken) throws IOException {
        JsonObject response = client.nextContinuation(continuationToken);
        return applyContentPreferences(new RendererWalker(getRules()).extractFeedPage(response));
    }

    /** Página de comentarios (la primera usa el token de {@link WatchPage#commentsContinuationToken}). */
    public CommentsPage loadComments(String continuationToken) throws IOException {
        return new CommentsParser().parse(client.nextContinuation(continuationToken));
    }

    /**
     * Publica un comentario en el vídeo con la cuenta del usuario.
     * @throws IOException Si falla la red o YouTube no lo acepta
     */
    public void postComment(String createCommentParams, String commentText) throws IOException {
        ensureActionSucceeded(client.createComment(createCommentParams, commentText),
                "YouTube no ha aceptado el comentario");
    }

    /**
     * Publica una respuesta a un comentario con la cuenta del usuario.
     * @throws IOException Si falla la red o YouTube no la acepta
     */
    public void postReply(String createReplyParams, String replyText) throws IOException {
        ensureActionSucceeded(client.createCommentReply(createReplyParams, replyText),
                "YouTube no ha aceptado la respuesta");
    }

    /**
     * Suscribe o anula la suscripción al canal de un vídeo con la cuenta del usuario.
     * @param page Página del vídeo (canal y parámetros)
     * @param subscribe true para suscribirse, false para anular la suscripción
     * @throws IOException Si falla la red o YouTube responde con error
     */
    public void setSubscribed(WatchPage page, boolean subscribe) throws IOException {
        if (page.channelId == null) throw new IOException("Canal desconocido");
        if (subscribe) {
            client.subscribe(page.channelId, page.subscribeParams);
        } else {
            client.unsubscribe(page.channelId, page.unsubscribeParams);
        }
    }

    /**
     * Comprueba la respuesta de una acción de comentarios: vale si el estado es correcto o si devuelve el
     * comentario creado.
     * @param defaultError Mensaje si YouTube no explica el motivo del rechazo
     */
    private void ensureActionSucceeded(JsonObject response, String defaultError) throws IOException {
        String status = JsonNavigator.string(response, "actionResult", "status");
        boolean created = CommentsParser.findFirstString(response, "commentId") != null;
        if (!"STATUS_SUCCEEDED".equals(status) && !created) {
            String feedback = JsonNavigator.textAt(response, "actionResult", "feedback");
            throw new IOException(feedback != null ? feedback : defaultError);
        }
    }

    /**
     * Primera página de la pestaña Shorts: se toma un Short del inicio (si hay sesión) o de una búsqueda
     * como semilla y se pide a YouTube la secuencia recomendada a partir de él.
     */
    public FeedPage loadShortsFeed() throws IOException {
        VideoItem seed = null;
        if (YoutubeSession.isLoggedIn()) seed = findFirstShortWithSequence(loadFeedIgnoringPreferences(FeedType.HOME));
        if (seed == null) seed = findFirstShortWithSequence(loadFeedIgnoringPreferences(FeedType.SEARCH));
        if (seed == null) return new FeedPage();

        FeedPage page = loadMoreShorts(seed.shortsSequenceParams);
        page.items.add(0, seed);
        return page;
    }

    /**
     * Obtiene los streams de un vídeo directamente de Innertube (unos 300 ms frente a los 2-5 s de yt-dlp).
     * Pensado para los Shorts; si falla, el llamador debe recurrir a yt-dlp.
     * @param videoId Vídeo
     * @return Información con formatos directos
     * @throws IOException Si la vía rápida está desactivada o el vídeo no se puede obtener por ella
     */
    public StreamInfo resolveStreamFast(String videoId) throws IOException {
        FastPlayerClientConfig clientConfig = getRules().fastPlayerClient;
        if (clientConfig == null || !clientConfig.enabled) throw new IOException("Vía rápida desactivada en las reglas");
        if (FastPathHealth.isTemporarilyDisabled()) throw new IOException("Vía rápida desactivada por fallos de descarga en este dispositivo");
        JsonObject response = client.playerWithClient(videoId, clientConfig);
        return new PlayerResponseConverter().convert(videoId, response, clientConfig.userAgent);
    }

    /** Siguientes Shorts de la secuencia. */
    public FeedPage loadMoreShorts(String sequenceParams) throws IOException {
        return new ShortsSequenceParser().parse(client.reelWatchSequence(sequenceParams));
    }

    private FeedPage loadFeedIgnoringPreferences(FeedType feedType) throws IOException {
        JsonObject response = feedType == FeedType.SEARCH ? client.search(SHORTS_SEED_QUERY) : client.browse(BROWSE_ID_HOME);
        return new RendererWalker(getRules()).extractFeedPage(response);
    }

    private VideoItem findFirstShortWithSequence(FeedPage page) {
        for (VideoItem item : page.items) {
            if (item.isShort && item.shortsSequenceParams != null) return item;
        }
        return null;
    }

    /**
     * Elimina los Shorts si el usuario los ha desactivado.
     */
    private FeedPage applyContentPreferences(FeedPage page) {
        if (!preferences.areShortsHidden()) return page;
        Iterator<VideoItem> iterator = page.items.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().isShort) iterator.remove();
        }
        return page;
    }

    /**
     * Reglas de interpretación activas (las del repositorio de reglas actualizable).
     */
    private synchronized InnertubeRules getRules() {
        RuleSet ruleSet = rulesRepository.getActiveRuleSet();
        if (cachedRules == null || cachedRulesVersion != ruleSet.getVersion()) {
            cachedRules = InnertubeRules.fromJson(ruleSet.getInnertubeRulesJson());
            cachedRulesVersion = ruleSet.getVersion();
        }
        return cachedRules;
    }

    /**
     * Toma las cookies de la sesión iniciada en {@code LoginActivity}.
     */
    private static class WebViewSessionCookieProvider implements InnertubeClient.CookieProvider {
        @Override
        public String getYoutubeCookieHeader() {
            return YoutubeSession.getCookieHeader();
        }
    }

    /**
     * Guarda la versión del cliente web en SharedPreferences para no descargar la portada en cada arranque.
     */
    private static class SharedPreferencesConfigStore implements InnertubeClient.ClientConfigStore {
        private static final String PREFERENCES_NAME = "innertube_client";
        private final SharedPreferences sharedPreferences;

        SharedPreferencesConfigStore(Context context) {
            this.sharedPreferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        }

        @Override
        public InnertubeClient.ClientConfig load() {
            String clientVersion = sharedPreferences.getString("client_version", null);
            if (clientVersion == null) return null;
            InnertubeClient.ClientConfig config = new InnertubeClient.ClientConfig();
            config.clientVersion = clientVersion;
            config.visitorData = sharedPreferences.getString("visitor_data", null);
            config.fetchedAtMillis = sharedPreferences.getLong("fetched_at", 0);
            return config;
        }

        @Override
        public void save(InnertubeClient.ClientConfig config) {
            sharedPreferences.edit()
                    .putString("client_version", config.clientVersion)
                    .putString("visitor_data", config.visitorData)
                    .putLong("fetched_at", config.fetchedAtMillis)
                    .apply();
        }
    }
}
