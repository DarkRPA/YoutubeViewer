package com.eryos.youtuberviewer.innertube;

import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Convierte cada tipo de renderer de Innertube en un {@link VideoItem}.
 * Cada método devuelve null si el renderer no describe un vídeo reproducible.
 */
public class VideoItemParser {

    private static final String LIVE_BADGE_STYLE = "BADGE_STYLE_TYPE_LIVE_NOW";

    private final InnertubeRules rules;

    public VideoItemParser(InnertubeRules rules) {
        this.rules = rules;
    }

    /**
     * Renderers clásicos: {@code videoRenderer}, {@code compactVideoRenderer}, {@code gridVideoRenderer}...
     * @param renderer Objeto del renderer
     * @return Vídeo o null
     */
    public VideoItem parseClassicVideoRenderer(JsonElement renderer) {
        String videoId = JsonNavigator.string(renderer, "videoId");
        if (videoId == null) return null;

        VideoItem item = new VideoItem();
        item.videoId = videoId;
        item.title = JsonNavigator.textAt(renderer, "title");
        item.thumbnailUrl = JsonNavigator.largestImageUrl(JsonNavigator.array(renderer, "thumbnail", "thumbnails"));
        item.durationText = JsonNavigator.textAt(renderer, "lengthText");
        item.viewCountText = firstNonEmpty(JsonNavigator.textAt(renderer, "shortViewCountText"),
                JsonNavigator.textAt(renderer, "viewCountText"));
        item.publishedText = JsonNavigator.textAt(renderer, "publishedTimeText");

        JsonElement ownerRuns = firstNonNull(JsonNavigator.path(renderer, "ownerText"),
                JsonNavigator.path(renderer, "longBylineText"), JsonNavigator.path(renderer, "shortBylineText"));
        item.channelName = JsonNavigator.text(ownerRuns);
        item.channelId = JsonNavigator.string(ownerRuns, "runs", 0, "navigationEndpoint", "browseEndpoint", "browseId");

        JsonArray avatarThumbnails = JsonNavigator.array(renderer, "channelThumbnailSupportedRenderers",
                "channelThumbnailWithLinkRenderer", "thumbnail", "thumbnails");
        if (avatarThumbnails.size() == 0) avatarThumbnails = JsonNavigator.array(renderer, "channelThumbnail", "thumbnails");
        item.channelAvatarUrl = JsonNavigator.largestImageUrl(avatarThumbnails);

        item.isLive = hasLiveBadge(JsonNavigator.array(renderer, "badges"));
        item.isShort = isShortsUrl(JsonNavigator.string(renderer, "navigationEndpoint", "commandMetadata",
                "webCommandMetadata", "url"));
        markAsShortIfReelEndpoint(item, JsonNavigator.object(renderer, "navigationEndpoint", "reelWatchEndpoint"));
        return item;
    }

    /**
     * Renderer moderno {@code lockupViewModel}: solo se aceptan los de tipo vídeo (no listas ni mixes).
     * @param lockup Objeto del lockup
     * @return Vídeo o null
     */
    public VideoItem parseLockupViewModel(JsonElement lockup) {
        String contentType = JsonNavigator.string(lockup, "contentType");
        if (contentType == null || !rules.lockupVideoContentTypes.contains(contentType)) return null;
        String videoId = JsonNavigator.string(lockup, "contentId");
        if (videoId == null) return null;

        VideoItem item = new VideoItem();
        item.videoId = videoId;
        JsonObject metadata = JsonNavigator.object(lockup, "metadata", "lockupMetadataViewModel");
        item.title = JsonNavigator.textAt(metadata, "title");

        JsonObject avatar = JsonNavigator.object(metadata, "image", "decoratedAvatarViewModel");
        item.channelAvatarUrl = JsonNavigator.largestImageUrl(
                JsonNavigator.array(avatar, "avatar", "avatarViewModel", "image", "sources"));
        item.channelId = JsonNavigator.string(avatar, "rendererContext", "commandContext", "onTap",
                "innertubeCommand", "browseEndpoint", "browseId");

        List<List<String>> rows = readMetadataRows(JsonNavigator.array(metadata, "metadata",
                "contentMetadataViewModel", "metadataRows"));
        if (rows.size() > 0 && rows.get(0).size() > 0) item.channelName = rows.get(0).get(0);
        if (rows.size() > 1) {
            List<String> statsRow = rows.get(1);
            if (statsRow.size() > 0) item.viewCountText = statsRow.get(0);
            if (statsRow.size() > 1) item.publishedText = statsRow.get(1);
        }

        JsonObject thumbnail = JsonNavigator.object(lockup, "contentImage", "thumbnailViewModel");
        item.thumbnailUrl = JsonNavigator.largestImageUrl(JsonNavigator.array(thumbnail, "image", "sources"));
        String badgeText = findFirstBadgeText(JsonNavigator.array(thumbnail, "overlays"));
        if (badgeText != null && badgeText.matches("[0-9:]+")) {
            item.durationText = badgeText;
        } else if (badgeText != null) {
            item.isLive = true;
        }
        markAsShortIfReelEndpoint(item, JsonNavigator.object(lockup, "rendererContext", "commandContext", "onTap",
                "innertubeCommand", "reelWatchEndpoint"));
        return item;
    }

    /**
     * Algunos Shorts llegan en tarjetas genéricas y solo se distinguen porque al tocarlos abren el
     * reproductor de Shorts ({@code reelWatchEndpoint}): se marcan como Shorts para abrirlos en vertical.
     */
    private void markAsShortIfReelEndpoint(VideoItem item, JsonObject reelWatchEndpoint) {
        if (reelWatchEndpoint == null) return;
        item.isShort = true;
        item.durationText = null;
        item.shortsSequenceParams = JsonNavigator.string(reelWatchEndpoint, "sequenceParams");
    }

    /**
     * Renderers de Shorts: {@code shortsLockupViewModel} y el antiguo {@code reelItemRenderer}.
     * @param shortsRenderer Objeto del renderer
     * @return Short o null
     */
    public VideoItem parseShortsRenderer(JsonElement shortsRenderer) {
        JsonObject reelEndpoint = JsonNavigator.object(shortsRenderer, "onTap", "innertubeCommand", "reelWatchEndpoint");
        if (reelEndpoint == null) reelEndpoint = JsonNavigator.object(shortsRenderer, "navigationEndpoint", "reelWatchEndpoint");

        String videoId = JsonNavigator.string(reelEndpoint, "videoId");
        if (videoId == null) videoId = JsonNavigator.string(shortsRenderer, "videoId");
        if (videoId == null) return null;

        VideoItem item = new VideoItem();
        item.videoId = videoId;
        item.isShort = true;
        item.shortsSequenceParams = JsonNavigator.string(reelEndpoint, "sequenceParams");
        item.title = firstNonEmpty(JsonNavigator.textAt(shortsRenderer, "overlayMetadata", "primaryText"),
                JsonNavigator.textAt(shortsRenderer, "headline"));
        item.viewCountText = firstNonEmpty(JsonNavigator.textAt(shortsRenderer, "overlayMetadata", "secondaryText"),
                JsonNavigator.textAt(shortsRenderer, "viewCountText"));

        JsonArray thumbnails = JsonNavigator.array(shortsRenderer, "thumbnailViewModel", "thumbnailViewModel", "image", "sources");
        if (thumbnails.size() == 0) thumbnails = JsonNavigator.array(shortsRenderer, "thumbnail", "thumbnails");
        item.thumbnailUrl = JsonNavigator.largestImageUrl(thumbnails);
        if (item.thumbnailUrl == null) item.thumbnailUrl = "https://i.ytimg.com/vi/" + videoId + "/oar2.jpg";
        return item;
    }

    private List<List<String>> readMetadataRows(JsonArray metadataRows) {
        List<List<String>> rows = new ArrayList<>();
        for (JsonElement row : metadataRows) {
            List<String> parts = new ArrayList<>();
            for (JsonElement part : JsonNavigator.array(row, "metadataParts")) {
                String partText = JsonNavigator.textAt(part, "text");
                if (partText != null && !partText.trim().isEmpty()) parts.add(partText.trim());
            }
            rows.add(parts);
        }
        return rows;
    }

    private String findFirstBadgeText(JsonArray overlays) {
        for (JsonElement overlay : overlays) {
            for (JsonElement badge : JsonNavigator.array(overlay, "thumbnailBottomOverlayViewModel", "badges")) {
                String badgeText = JsonNavigator.string(badge, "thumbnailBadgeViewModel", "text");
                if (badgeText != null) return badgeText;
            }
        }
        return null;
    }

    private boolean hasLiveBadge(JsonArray badges) {
        for (JsonElement badge : badges) {
            if (LIVE_BADGE_STYLE.equals(JsonNavigator.string(badge, "metadataBadgeRenderer", "style"))) return true;
        }
        return false;
    }

    private static boolean isShortsUrl(String url) {
        return url != null && url.startsWith("/shorts/");
    }

    private static String firstNonEmpty(String first, String second) {
        if (first != null && !first.trim().isEmpty()) return first;
        return second;
    }

    private static JsonElement firstNonNull(JsonElement... candidates) {
        for (JsonElement candidate : candidates) {
            if (candidate != null) return candidate;
        }
        return null;
    }
}
