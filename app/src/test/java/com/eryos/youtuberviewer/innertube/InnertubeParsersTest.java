package com.eryos.youtuberviewer.innertube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.eryos.youtuberviewer.innertube.model.CommentsPage;
import com.eryos.youtuberviewer.innertube.model.FeedPage;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.innertube.model.WatchPage;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * Pruebas de los parsers con respuestas reales de Innertube (anónimas, diciembre de 2026)
 * guardadas en {@code src/test/resources/innertube}. Si YouTube cambia su estructura, regenerar
 * las fixtures y ajustar {@code innertube-rules.json} o los parsers.
 */
public class InnertubeParsersTest {

    private final InnertubeRules rules = new InnertubeRules();

    @Test
    public void searchReturnsVideosAndShortsWithMetadataAndContinuation() throws IOException {
        FeedPage page = new RendererWalker(rules).extractFeedPage(loadFixture("search.json"));

        assertTrue("Se esperaban resultados", page.items.size() >= 15);
        assertTrue(page.hasMore());

        int regularVideos = 0;
        int shorts = 0;
        Set<String> ids = new HashSet<>();
        for (VideoItem item : page.items) {
            assertTrue("Ids duplicados", ids.add(item.videoId));
            assertNotNull(item.title);
            assertNotNull(item.thumbnailUrl);
            if (item.isShort) {
                shorts++;
                assertNotNull("Los Shorts deben traer sequenceParams", item.shortsSequenceParams);
            } else {
                regularVideos++;
                assertNotNull(item.channelName);
            }
        }
        assertTrue(regularVideos >= 10);
        assertTrue(shorts >= 5);
    }

    @Test
    public void watchPageHasMainInfoRelatedAndCommentsToken() throws IOException {
        WatchPage page = new WatchPageParser(rules).parse("dQw4w9WgXcQ", loadFixture("next.json"));

        assertTrue(page.title.startsWith("Rick Astley - Never Gonna Give You Up"));
        assertEquals("Rick Astley", page.channelName);
        assertNotNull(page.channelAvatarUrl);
        assertNotNull(page.viewCountText);
        assertNotNull(page.subscriberCountText);
        assertEquals("19\u00a0M", page.likeCountText);
        assertTrue(page.description.contains("Never Gonna Give You Up"));
        assertNotNull(page.commentsContinuationToken);
        assertEquals("UCuAXFkgsw1L7xaCfnd5JJOw", page.channelId);
        assertFalse(page.isSubscribed);
        assertEquals("EgIIAxgAIgtkUXc0dzlXZ1hjUQ%3D%3D", page.subscribeParams);
        assertEquals("CgIIAxILZFF3NHc5V2dYY1EYAA%3D%3D", page.unsubscribeParams);

        assertTrue(page.related.items.size() >= 15);
        assertTrue(page.related.hasMore());
        VideoItem firstRelated = page.related.items.get(0);
        assertNotNull(firstRelated.title);
        assertNotNull(firstRelated.channelName);
        assertNotNull(firstRelated.viewCountText);
        assertFalse("dQw4w9WgXcQ".equals(firstRelated.videoId));
    }

    @Test
    public void commentsPageJoinsThreadsWithPayloads() throws IOException {
        CommentsPage page = new CommentsParser().parse(loadFixture("comments.json"));

        assertEquals(20, page.comments.size());
        assertNotNull(page.totalCountText);
        assertTrue(page.hasMore());
        assertEquals("My algebra teacher said that this was a link to the test answers", page.comments.get(0).text);
        assertEquals("76\u00a0K", page.comments.get(0).likeCountText);
        assertNotNull(page.comments.get(0).authorAvatarUrl);
    }

    @Test
    public void commentsExposeRepliesTokenAndRepliesPageIsParsed() throws IOException {
        CommentsPage comments = new CommentsParser().parse(loadFixture("comments.json"));
        assertNotNull("El primer comentario tiene respuestas", comments.comments.get(0).repliesContinuationToken);
        assertEquals("Sin sesión no se puede comentar", null, comments.createCommentParams);

        CommentsPage replies = new CommentsParser().parse(loadFixture("replies.json"));
        assertEquals(10, replies.comments.size());
        assertTrue(replies.comments.get(0).isReply);
        assertEquals("Nice troll 👌", replies.comments.get(0).text);
        assertTrue("Hay botón de más respuestas", replies.hasMore());
    }

    @Test
    public void createCommentParamsAreFoundWhenPresent() {
        JsonElement loggedIn = JsonParser.parseString("{\"onResponseReceivedEndpoints\":[{\"reloadContinuationItemsCommand\":"
                + "{\"continuationItems\":[{\"commentsHeaderRenderer\":{\"countText\":{\"simpleText\":\"3\"},"
                + "\"createRenderer\":{\"commentSimpleboxRenderer\":{\"submitButton\":{\"buttonRenderer\":"
                + "{\"serviceEndpoint\":{\"createCommentEndpoint\":{\"createCommentParams\":\"PARAMS\"}}}}}}}}]}}]}");
        assertEquals("PARAMS", new CommentsParser().parse(loggedIn).createCommentParams);
    }

    @Test
    public void replyParamsAreReadFromTheCommentToolbarOnlyWhenLoggedIn() throws IOException {
        CommentsPage loggedOut = new CommentsParser().parse(loadFixture("comments.json"));
        assertNull("Sin sesión el comando de responder pide iniciar sesión", loggedOut.comments.get(0).createReplyParams);

        JsonElement loggedIn = JsonParser.parseString("{\"onResponseReceivedEndpoints\":[{\"reloadContinuationItemsCommand\":"
                + "{\"continuationItems\":[{\"commentThreadRenderer\":{\"commentViewModel\":{\"commentViewModel\":"
                + "{\"commentKey\":\"CK\",\"toolbarSurfaceKey\":\"TK\"}}}}]}}],"
                + "\"frameworkUpdates\":{\"entityBatchUpdate\":{\"mutations\":["
                + "{\"entityKey\":\"CK\",\"payload\":{\"commentEntityPayload\":{\"key\":\"CK\","
                + "\"properties\":{\"commentId\":\"C1\",\"content\":{\"content\":\"Hola\"}}}}},"
                + "{\"entityKey\":\"TK\",\"payload\":{\"engagementToolbarSurfaceEntityPayload\":{\"replyCommand\":"
                + "{\"innertubeCommand\":{\"createCommentReplyDialogEndpoint\":{\"dialog\":{\"commentReplyDialogRenderer\":"
                + "{\"replyButton\":{\"buttonRenderer\":{\"serviceEndpoint\":{\"createCommentReplyEndpoint\":"
                + "{\"createReplyParams\":\"REPLY_PARAMS\"}}}}}}}}}}}}]}}}");
        CommentsPage page = new CommentsParser().parse(loggedIn);
        assertEquals(1, page.comments.size());
        assertEquals("REPLY_PARAMS", page.comments.get(0).createReplyParams);
    }

    @Test
    public void shortsSequenceListsShortsWithContinuation() throws IOException {
        FeedPage page = new ShortsSequenceParser().parse(loadFixture("reel_seq.json"));

        assertEquals(12, page.items.size());
        assertTrue(page.items.get(0).isShort);
        assertTrue(page.hasMore());
    }

    @Test
    public void anonymousHomeFeedIsEmptyButDoesNotFail() throws IOException {
        FeedPage page = new RendererWalker(rules).extractFeedPage(loadFixture("browse_home.json"));
        assertTrue(page.items.isEmpty());
    }

    @Test
    public void titledShelfVideosAreMarkedAndItsInnerContinuationIsNotThePageOne() {
        String json = "{\"contents\":["
                + "{\"richItemRenderer\":{\"content\":{\"videoRenderer\":{\"videoId\":\"solo1\",\"title\":{\"simpleText\":\"A\"}}}}},"
                + "{\"richSectionRenderer\":{\"content\":{\"richShelfRenderer\":{"
                + "\"title\":{\"runs\":[{\"text\":\"Últimas noticias\"}]},\"contents\":["
                + "{\"richItemRenderer\":{\"content\":{\"videoRenderer\":{\"videoId\":\"news1\",\"title\":{\"simpleText\":\"N1\"}}}}},"
                + "{\"richItemRenderer\":{\"content\":{\"videoRenderer\":{\"videoId\":\"news2\",\"title\":{\"simpleText\":\"N2\"}}}}},"
                + "{\"continuationItemRenderer\":{\"continuationEndpoint\":{\"continuationCommand\":{\"token\":\"SHELF\"}}}}"
                + "]}}}},"
                + "{\"continuationItemRenderer\":{\"continuationEndpoint\":{\"continuationCommand\":{\"token\":\"PAGE\"}}}}"
                + "]}";
        FeedPage page = new RendererWalker(rules).extractFeedPage(JsonParser.parseString(json));

        assertEquals(3, page.items.size());
        assertEquals(null, page.items.get(0).shelfId);
        assertEquals("Últimas noticias", page.items.get(1).shelfTitle);
        assertEquals(page.items.get(1).shelfId, page.items.get(2).shelfId);
        assertEquals("PAGE", page.continuationToken);
    }

    @Test
    public void lockupThatOpensTheShortsPlayerIsAShort() {
        String json = "{\"lockupViewModel\":{\"contentType\":\"LOCKUP_CONTENT_TYPE_VIDEO\",\"contentId\":\"abc\","
                + "\"rendererContext\":{\"commandContext\":{\"onTap\":{\"innertubeCommand\":{\"reelWatchEndpoint\":"
                + "{\"videoId\":\"abc\",\"sequenceParams\":\"SEQ\"}}}}}}}";
        FeedPage page = new RendererWalker(rules).extractFeedPage(JsonParser.parseString(json));
        assertTrue(page.items.get(0).isShort);
        assertEquals("SEQ", page.items.get(0).shortsSequenceParams);
    }

    @Test
    public void rulesJsonOverridesOnlyGivenFields() {
        InnertubeRules overridden = InnertubeRules.fromJson("{\"lockupKeys\":[\"newLockupModel\"]}");
        assertEquals(1, overridden.lockupKeys.size());
        assertEquals("newLockupModel", overridden.lockupKeys.get(0));
        assertTrue(overridden.videoRendererKeys.contains("videoRenderer"));
        assertTrue(InnertubeRules.fromJson("{no json").adKeys.contains("adSlotRenderer"));
    }

    private JsonElement loadFixture(String fileName) throws IOException {
        InputStream input = getClass().getClassLoader().getResourceAsStream("innertube/" + fileName);
        assertNotNull("Falta la fixture " + fileName, input);
        try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        }
    }
}
