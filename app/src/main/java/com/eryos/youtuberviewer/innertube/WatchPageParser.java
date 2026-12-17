package com.eryos.youtuberviewer.innertube;

import com.eryos.youtuberviewer.innertube.model.WatchPage;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Interpreta la respuesta de {@code youtubei/v1/next} para un vídeo: datos principales,
 * relacionados y token de comentarios.
 */
public class WatchPageParser {

    private static final String COMMENTS_SECTION_ID = "comment-item-section";

    private final RendererWalker rendererWalker;

    public WatchPageParser(InnertubeRules rules) {
        this.rendererWalker = new RendererWalker(rules);
    }

    /**
     * @param videoId Vídeo consultado
     * @param nextResponse Respuesta completa de {@code next}
     * @return Página del vídeo
     */
    public WatchPage parse(String videoId, JsonElement nextResponse) {
        WatchPage page = new WatchPage();
        page.videoId = videoId;

        JsonObject watchResults = JsonNavigator.object(nextResponse, "contents", "twoColumnWatchNextResults");
        JsonElement primaryContents = JsonNavigator.path(watchResults, "results", "results", "contents");

        JsonObject primaryInfo = findFirstObjectWithKey(primaryContents, "videoPrimaryInfoRenderer");
        page.title = JsonNavigator.textAt(primaryInfo, "title");
        page.viewCountText = JsonNavigator.textAt(primaryInfo, "viewCount", "videoViewCountRenderer", "viewCount");
        page.publishedText = JsonNavigator.textAt(primaryInfo, "relativeDateText");
        if (page.publishedText == null) page.publishedText = JsonNavigator.textAt(primaryInfo, "dateText");

        JsonObject secondaryInfo = findFirstObjectWithKey(primaryContents, "videoSecondaryInfoRenderer");
        page.description = JsonNavigator.textAt(secondaryInfo, "attributedDescription");
        JsonObject owner = JsonNavigator.object(secondaryInfo, "owner", "videoOwnerRenderer");
        page.channelName = JsonNavigator.textAt(owner, "title");
        page.channelId = JsonNavigator.string(owner, "title", "runs", 0, "navigationEndpoint", "browseEndpoint", "browseId");
        page.channelAvatarUrl = JsonNavigator.largestImageUrl(JsonNavigator.array(owner, "thumbnail", "thumbnails"));
        page.subscriberCountText = JsonNavigator.textAt(owner, "subscriberCountText");
        readSubscription(page, JsonNavigator.path(secondaryInfo, "subscribeButton"));

        page.likeCountText = CommentsParser.findFirstString(
                findFirstObjectWithKeyDeep(primaryInfo, "likeButtonViewModel"), "title");
        page.commentsContinuationToken = findCommentsToken(primaryContents);
        page.related = rendererWalker.extractFeedPage(JsonNavigator.path(watchResults, "secondaryResults"));
        return page;
    }

    /**
     * El token de comentarios está en la sección {@code itemSectionRenderer} con identificador
     * {@code comment-item-section}.
     */
    private String findCommentsToken(JsonElement primaryContents) {
        for (JsonElement content : JsonNavigator.array(primaryContents)) {
            JsonObject section = JsonNavigator.object(content, "itemSectionRenderer");
            if (section == null) continue;
            if (!COMMENTS_SECTION_ID.equals(JsonNavigator.string(section, "sectionIdentifier"))) continue;
            for (JsonElement sectionContent : JsonNavigator.array(section, "contents")) {
                String token = JsonNavigator.string(sectionContent, "continuationItemRenderer",
                        "continuationEndpoint", "continuationCommand", "token");
                if (token != null) return token;
            }
        }
        return null;
    }

    /**
     * Estado de la suscripción al canal y parámetros para suscribirse y anularla. Se buscan a cualquier
     * profundidad para valer tanto con {@code subscribeButtonRenderer} como con {@code subscribeButtonViewModel}.
     */
    private void readSubscription(WatchPage page, JsonElement subscribeButton) {
        if (subscribeButton == null) return;
        JsonElement subscribed = findFirstObjectWithKeyDeep(subscribeButton, "subscribed");
        page.isSubscribed = subscribed != null && subscribed.isJsonPrimitive() && subscribed.getAsBoolean();
        page.subscribeParams = JsonNavigator.string(findFirstObjectWithKeyDeep(subscribeButton, "subscribeEndpoint"), "params");
        page.unsubscribeParams = JsonNavigator.string(findFirstObjectWithKeyDeep(subscribeButton, "unsubscribeEndpoint"), "params");
        if (page.channelId == null) {
            page.channelId = JsonNavigator.string(findFirstObjectWithKeyDeep(subscribeButton, "subscribeEndpoint"),
                    "channelIds", 0);
        }
    }

    /**
     * Busca a cualquier profundidad el primer objeto con esa clave.
     */
    private JsonElement findFirstObjectWithKeyDeep(JsonElement node, String key) {
        if (node == null || node.isJsonNull() || node.isJsonPrimitive()) return null;
        if (node.isJsonArray()) {
            for (JsonElement child : node.getAsJsonArray()) {
                JsonElement found = findFirstObjectWithKeyDeep(child, key);
                if (found != null) return found;
            }
            return null;
        }
        JsonObject object = node.getAsJsonObject();
        if (object.has(key)) return object.get(key);
        for (String childKey : object.keySet()) {
            JsonElement found = findFirstObjectWithKeyDeep(object.get(childKey), key);
            if (found != null) return found;
        }
        return null;
    }

    private JsonObject findFirstObjectWithKey(JsonElement contents, String key) {
        for (JsonElement content : JsonNavigator.array(contents)) {
            JsonObject found = JsonNavigator.object(content, key);
            if (found != null) return found;
        }
        return null;
    }
}
