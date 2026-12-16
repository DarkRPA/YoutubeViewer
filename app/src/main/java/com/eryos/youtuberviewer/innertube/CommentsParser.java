package com.eryos.youtuberviewer.innertube;

import com.eryos.youtuberviewer.innertube.model.CommentItem;
import com.eryos.youtuberviewer.innertube.model.CommentsPage;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

/**
 * Interpreta una página de comentarios ({@code next} con token de continuación) o de respuestas a un comentario.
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

                // Comentario de primer nivel (dentro de un hilo) o respuesta (viewModel suelto)
                JsonObject thread = JsonNavigator.object(item, "commentThreadRenderer");
                String commentKey = thread != null
                        ? JsonNavigator.string(thread, "commentViewModel", "commentViewModel", "commentKey")
                        : JsonNavigator.string(item, "commentViewModel", "commentKey");
                JsonObject payload = commentKey == null ? null : payloadsByKey.get(commentKey);
                if (payload != null) {
                    CommentItem comment = toCommentItem(payload);
                    if (thread != null) comment.repliesContinuationToken = findRepliesToken(thread);
                    page.comments.add(comment);
                }

                String token = JsonNavigator.string(item, "continuationItemRenderer", "continuationEndpoint",
                        "continuationCommand", "token");
                if (token == null) {
                    token = JsonNavigator.string(item, "continuationItemRenderer", "button", "buttonRenderer",
                            "command", "continuationCommand", "token");
                }
                if (token != null) page.continuationToken = token;
            }
        }
        page.createCommentParams = findFirstString(commentsResponse, "createCommentParams");
        return page;
    }

    /**
     * El token de las respuestas está en {@code replies.commentRepliesRenderer} del hilo.
     */
    private String findRepliesToken(JsonObject thread) {
        JsonElement repliesRenderer = JsonNavigator.path(thread, "replies", "commentRepliesRenderer");
        return findFirstString(repliesRenderer, "token");
    }

    /**
     * Busca recursivamente el primer valor de texto con esa clave (la ruta exacta cambia con frecuencia).
     */
    static String findFirstString(JsonElement node, String key) {
        if (node == null || node.isJsonNull() || node.isJsonPrimitive()) return null;
        if (node.isJsonArray()) {
            for (JsonElement child : node.getAsJsonArray()) {
                String found = findFirstString(child, key);
                if (found != null) return found;
            }
            return null;
        }
        for (Map.Entry<String, JsonElement> entry : node.getAsJsonObject().entrySet()) {
            JsonElement value = entry.getValue();
            if (entry.getKey().equals(key) && value.isJsonPrimitive()) return value.getAsString();
            String found = findFirstString(value, key);
            if (found != null) return found;
        }
        return null;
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
        JsonElement replyLevel = JsonNavigator.path(payload, "properties", "replyLevel");
        comment.isReply = replyLevel != null && replyLevel.isJsonPrimitive() && replyLevel.getAsInt() > 0;
        return comment;
    }

    private static String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
