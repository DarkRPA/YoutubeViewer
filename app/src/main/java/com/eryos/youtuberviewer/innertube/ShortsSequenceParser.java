package com.eryos.youtuberviewer.innertube;

import com.eryos.youtuberviewer.innertube.model.FeedPage;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Interpreta la respuesta de {@code youtubei/v1/reel/reel_watch_sequence}: la lista de Shorts que
 * YouTube recomienda a continuación de uno dado. Solo trae identificadores y miniaturas; el título y el
 * canal se obtienen al extraer el stream con yt-dlp.
 */
public class ShortsSequenceParser {

    /**
     * @param sequenceResponse Respuesta de la secuencia
     * @return Página de Shorts; su token sirve como {@code sequenceParams} de la siguiente petición
     */
    public FeedPage parse(JsonElement sequenceResponse) {
        FeedPage page = new FeedPage();
        for (JsonElement entry : JsonNavigator.array(sequenceResponse, "entries")) {
            JsonObject reelEndpoint = JsonNavigator.object(entry, "command", "reelWatchEndpoint");
            String videoId = JsonNavigator.string(reelEndpoint, "videoId");
            if (videoId == null) continue;

            VideoItem item = new VideoItem();
            item.videoId = videoId;
            item.isShort = true;
            item.thumbnailUrl = JsonNavigator.largestImageUrl(JsonNavigator.array(reelEndpoint, "thumbnail", "thumbnails"));
            item.shortsSequenceParams = JsonNavigator.string(reelEndpoint, "sequenceParams");
            page.items.add(item);
        }
        page.continuationToken = JsonNavigator.string(sequenceResponse, "continuationEndpoint",
                "continuationCommand", "token");
        return page;
    }
}
