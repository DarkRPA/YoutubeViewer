package com.eryos.youtuberviewer.innertube;

import com.eryos.youtuberviewer.innertube.model.CommentItem;
import com.eryos.youtuberviewer.innertube.model.CommentsPage;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

/**
 * Interpreta una página de comentarios ({@code next} con token de continuación).
 *
 * Desde 2024 YouTube separa la estructura de la lista ({@code commentThreadRenderer}, que solo contiene
 * claves) de los datos ({@code commentEntityPayload} dentro de {@code frameworkUpdates}). Aquí se unen
 * ambos por la clave del comentario para conservar el orden de la lista.
 */
public class CommentsParser {

    /**
     * @param commentsResponse Respuesta de la petición de comentarios
     * @return Página de comentarios
     */
    public CommentsPage parse(JsonElement commentsResponse) {
        Map<String, JsonObject> payloadsByKey = indexCommentPayloads(commentsResponse);
        CommentsPage page = new CommentsPage();

        for (JsonElement endpoint : JsonNavigator.array(commentsResponse, "onResponseReceivedEndpoints")) {
            JsonElement items = JsonNavigator.path(endpoint, "reloadContinuationItemsCommand", "continuationItems");
            if (items == null) items = JsonNavigator.path(endpoint, "appendContinuationItemsAction", "continuationItems");

            for (JsonElement item : JsonNavigator.array(items)) {
                String totalCount = JsonNavigator.textAt(item, "commentsHeaderRenderer", "countText");
                if (totalCount != null) page.totalCountText = totalCount;

                String commentKey = JsonNavigator.string(item, "commentThreadRenderer", "commentViewModel",
                        "commentViewModel", "commentKey");
                JsonObject payload = commentKey == null ? null : payloadsByKey.get(commentKey);
                if (payload != null) page.comments.add(toCommentItem(payload));

                String token = JsonNavigator.string(item, "continuationItemRenderer", "continuationEndpoint",
                        "continuationCommand", "token");
                if (token == null) {
                    token = JsonNavigator.string(item, "continuationItemRenderer", "button", "buttonRenderer",
                            "command", "continuationCommand", "token");
                }
                if (token != null) page.continuationToken = token;
            }
        }
        return page;
    }

    private Map<String, JsonObject> indexCommentPayloads(JsonElement commentsResponse) {
        Map<String, JsonObject> payloadsByKey = new HashMap<>();
        for (JsonElement mutation : JsonNavigator.array(commentsResponse, "frameworkUpdates", "entityBatchUpdate", "mutations")) {
            JsonObject payload = JsonNavigator.object(mutation, "payload", "commentEntityPayload");
            String key = JsonNavigator.string(payload, "key");
            if (payload != null && key != null) payloadsByKey.put(key, payload);
        }
        return payloadsByKey;
    }

    private CommentItem toCommentItem(JsonObject payload) {
        CommentItem comment = new CommentItem();
        comment.commentId = JsonNavigator.string(payload, "properties", "commentId");
        comment.text = JsonNavigator.textAt(payload, "properties", "content");
        comment.publishedText = JsonNavigator.string(payload, "properties", "publishedTime");
        comment.authorName = JsonNavigator.string(payload, "author", "displayName");
        comment.authorAvatarUrl = JsonNavigator.string(payload, "author", "avatarThumbnailUrl");
        JsonElement isCreator = JsonNavigator.path(payload, "author", "isCreator");
        comment.isCreator = isCreator != null && isCreator.isJsonPrimitive() && isCreator.getAsBoolean();
        comment.likeCountText = emptyToNull(JsonNavigator.string(payload, "toolbar", "likeCountNotliked"));
        comment.replyCountText = emptyToNull(JsonNavigator.string(payload, "toolbar", "replyCount"));
        return comment;
    }

    private static String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
