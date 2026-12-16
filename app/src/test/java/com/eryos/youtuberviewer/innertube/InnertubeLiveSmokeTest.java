package com.eryos.youtuberviewer.innertube;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.eryos.youtuberviewer.innertube.model.CommentsPage;
import com.eryos.youtuberviewer.innertube.model.FeedPage;
import com.eryos.youtuberviewer.innertube.model.WatchPage;

import org.junit.Assume;
import org.junit.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.util.concurrent.TimeUnit;

import okhttp3.Authenticator;
import okhttp3.Credentials;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;

/**
 * Prueba de humo contra la API real de YouTube (sin cuenta). Solo se ejecuta si la variable de entorno
 * {@code INNERTUBE_LIVE_TEST=1} está definida, para no depender de la red en las pruebas normales.
 * Si existen {@code https_proxy_host/port/user/password} en el entorno se usan como proxy.
 */
public class InnertubeLiveSmokeTest {

    @Test
    public void searchWatchCommentsAndShortsAgainstRealYoutube() throws IOException {
        Assume.assumeTrue("1".equals(System.getenv("INNERTUBE_LIVE_TEST")));
        InnertubeClient client = new InnertubeClient(new NoSessionCookies(), new InMemoryConfigStore(), buildHttpClient());
        InnertubeRules rules = new InnertubeRules();

        FeedPage search = new RendererWalker(rules).extractFeedPage(client.search("documental naturaleza"));
        assertTrue(search.items.size() > 5);
        FeedPage searchPage2 = new RendererWalker(rules).extractFeedPage(client.searchContinuation(search.continuationToken));
        assertTrue(searchPage2.items.size() > 5);

        WatchPage watch = new WatchPageParser(rules).parse("dQw4w9WgXcQ", client.next("dQw4w9WgXcQ"));
        assertNotNull(watch.title);
        assertTrue(watch.related.items.size() > 5);
        FeedPage moreRelated = new RendererWalker(rules).extractFeedPage(client.nextContinuation(watch.related.continuationToken));
        assertTrue(moreRelated.items.size() > 3);

        CommentsPage comments = new CommentsParser().parse(client.nextContinuation(watch.commentsContinuationToken));
        assertTrue(comments.comments.size() > 5);
        CommentsPage moreComments = new CommentsParser().parse(client.nextContinuation(comments.continuationToken));
        assertTrue(moreComments.comments.size() > 5);

        String sequenceParams = null;
        for (com.eryos.youtuberviewer.innertube.model.VideoItem item : search.items) {
            if (item.isShort && item.shortsSequenceParams != null) sequenceParams = item.shortsSequenceParams;
        }
        if (sequenceParams == null) {
            FeedPage shortsSearch = new RendererWalker(rules).extractFeedPage(client.search("#shorts"));
            for (com.eryos.youtuberviewer.innertube.model.VideoItem item : shortsSearch.items) {
                if (item.isShort && item.shortsSequenceParams != null) sequenceParams = item.shortsSequenceParams;
            }
        }
        assertNotNull(sequenceParams);
        FeedPage shorts = new ShortsSequenceParser().parse(client.reelWatchSequence(sequenceParams));
        assertTrue(shorts.items.size() > 3);
        FeedPage moreShorts = new ShortsSequenceParser().parse(client.reelWatchSequence(shorts.continuationToken));
        assertTrue(moreShorts.items.size() > 3);

        // Vía rápida de los Shorts: streams directos con el cliente iOS
        FastPlayerClientConfig fastClient = new FastPlayerClientConfig();
        com.eryos.youtuberviewer.extractor.StreamInfo fastStream = new PlayerResponseConverter().convert(
                shorts.items.get(0).videoId, client.playerWithClient(shorts.items.get(0).videoId, fastClient), fastClient.userAgent);
        assertTrue(fastStream.getFormatsOrEmpty().size() > 3);
    }

    private OkHttpClient buildHttpClient() {
        OkHttpClient.Builder builder = new OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS);
        String proxyHost = System.getenv("TEST_PROXY_HOST");
        if (proxyHost != null) {
            int proxyPort = Integer.parseInt(System.getenv("TEST_PROXY_PORT"));
            builder.proxy(new Proxy(Proxy.Type.HTTP, new InetSocketAddress(proxyHost, proxyPort)));
            builder.proxyAuthenticator(new EnvironmentProxyAuthenticator());
        }
        return builder.build();
    }

    private static class EnvironmentProxyAuthenticator implements Authenticator {
        @Override
        public Request authenticate(Route route, Response response) {
            String credential = Credentials.basic(System.getenv("TEST_PROXY_USER"), System.getenv("TEST_PROXY_PASSWORD"));
            return response.request().newBuilder().header("Proxy-Authorization", credential).build();
        }
    }

    private static class NoSessionCookies implements InnertubeClient.CookieProvider {
        @Override
        public String getYoutubeCookieHeader() {
            return "";
        }
    }

    private static class InMemoryConfigStore implements InnertubeClient.ClientConfigStore {
        private InnertubeClient.ClientConfig stored;

        @Override
        public InnertubeClient.ClientConfig load() {
            return stored;
        }

        @Override
        public void save(InnertubeClient.ClientConfig config) {
            stored = config;
        }
    }
}
