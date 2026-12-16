package com.eryos.youtuberviewer.innertube;

import com.eryos.youtuberviewer.innertube.model.FeedPage;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.google.gson.JsonElement;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Recorre de forma genérica cualquier respuesta de Innertube y extrae los vídeos, Shorts y el token de
 * la página siguiente, sin depender de la ruta exacta donde YouTube los coloque. Así el parser sigue
 * funcionando aunque cambie el anidamiento (pestañas, estanterías, cuadrículas...).
 *
 * Reglas aplicadas (configurables en {@link InnertubeRules}):
 * <ul>
 *     <li>Los renderers de anuncios se descartan completos.</li>
 *     <li>Los subárboles de menús, cabeceras y paneles no se recorren.</li>
 *     <li>Los vídeos repetidos (mismo id) solo se añaden una vez.</li>
 * </ul>
 */
public class RendererWalker {

    private static final String CONTINUATION_ITEM_KEY = "continuationItemRenderer";

    private final VideoItemParser videoItemParser;
    private final Set<String> videoRendererKeys;
    private final Set<String> lockupKeys;
    private final Set<String> shortsKeys;
    private final Set<String> shelfKeys;
    private int shelfCounter;
    private final Set<String> adKeys;
    private final Set<String> skippedSubtreeKeys;

    public RendererWalker(InnertubeRules rules) {
        this.videoItemParser = new VideoItemParser(rules);
        this.videoRendererKeys = rules.videoRendererKeySet();
        this.lockupKeys = rules.lockupKeySet();
        this.shortsKeys = rules.shortsKeySet();
        this.shelfKeys = rules.shelfKeySet();
        this.adKeys = rules.adKeySet();
        this.skippedSubtreeKeys = rules.skippedSubtreeKeySet();
    }

    /**
     * @param root Respuesta (o parte de ella) a recorrer
     * @return Página con los vídeos encontrados en orden y el último token de continuación
     */
    public FeedPage extractFeedPage(JsonElement root) {
        FeedPage page = new FeedPage();
        visit(root, page, new HashSet<String>(), null);
        return page;
    }

    /**
     * Estantería en la que se está dentro durante el recorrido.
     */
    private static class ShelfContext {
        final String id;
        final String title;

        ShelfContext(String id, String title) {
            this.id = id;
            this.title = title;
        }
    }

    private void visit(JsonElement node, FeedPage page, Set<String> seenVideoIds, ShelfContext shelf) {
        if (node == null || node.isJsonNull() || node.isJsonPrimitive()) return;

        if (node.isJsonArray()) {
            for (JsonElement child : node.getAsJsonArray()) visit(child, page, seenVideoIds, shelf);
            return;
        }

        for (Map.Entry<String, JsonElement> entry : node.getAsJsonObject().entrySet()) {
            String key = entry.getKey();
            JsonElement value = entry.getValue();

            if (adKeys.contains(key) || skippedSubtreeKeys.contains(key)) continue;

            if (videoRendererKeys.contains(key)) {
                addIfNew(videoItemParser.parseClassicVideoRenderer(value), page, seenVideoIds, shelf);
            } else if (lockupKeys.contains(key)) {
                addIfNew(videoItemParser.parseLockupViewModel(value), page, seenVideoIds, shelf);
            } else if (shortsKeys.contains(key)) {
                addIfNew(videoItemParser.parseShortsRenderer(value), page, seenVideoIds, shelf);
            } else if (shelfKeys.contains(key)) {
                shelfCounter++;
                ShelfContext innerShelf = new ShelfContext("shelf-" + shelfCounter, JsonNavigator.textAt(value, "title"));
                visit(value, page, seenVideoIds, innerShelf);
            } else if (CONTINUATION_ITEM_KEY.equals(key)) {
                // Las continuaciones de dentro de una estantería no son la página siguiente del feed
                String token = JsonNavigator.string(value, "continuationEndpoint", "continuationCommand", "token");
                if (token != null && shelf == null) page.continuationToken = token;
            } else {
                visit(value, page, seenVideoIds, shelf);
            }
        }
    }

    private void addIfNew(VideoItem item, FeedPage page, Set<String> seenVideoIds, ShelfContext shelf) {
        if (item == null || seenVideoIds.contains(item.videoId)) return;
        seenVideoIds.add(item.videoId);
        if (shelf != null) {
            item.shelfId = shelf.id;
            item.shelfTitle = shelf.title;
        }
        page.items.add(item);
    }
}
