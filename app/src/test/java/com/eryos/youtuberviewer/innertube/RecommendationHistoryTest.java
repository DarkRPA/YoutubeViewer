package com.eryos.youtuberviewer.innertube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.eryos.youtuberviewer.innertube.model.VideoItem;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Pruebas del descarte de recomendaciones ya mostradas al recargar el Inicio.
 */
public class RecommendationHistoryTest {

    @Test
    public void removesShownRecommendationsButKeepsShortsAndShelves() {
        RecommendationHistory history = new RecommendationHistory();
        history.recordShown(Arrays.asList(video("a"), video("b")));

        VideoItem shortItem = video("a");
        shortItem.isShort = true;
        VideoItem news = video("b");
        news.shelfId = "shelf-1";
        List<VideoItem> reloaded = Arrays.asList(video("a"), video("c"), shortItem, news, video("b"));

        List<VideoItem> fresh = RecommendationHistory.removeAlreadyShown(reloaded, history.snapshot());

        assertEquals(3, fresh.size());
        assertEquals("c", fresh.get(0).videoId);
        assertTrue(fresh.get(1).isShort);
        assertEquals("shelf-1", fresh.get(2).shelfId);
        assertEquals(1, RecommendationHistory.countRecommendations(fresh));
    }

    @Test
    public void forgetsTheOldestBeyondTheLimit() {
        RecommendationHistory history = new RecommendationHistory();
        List<VideoItem> many = new ArrayList<>();
        for (int index = 0; index < RecommendationHistory.MAX_REMEMBERED + 5; index++) many.add(video("v" + index));
        history.recordShown(many);

        Set<String> remembered = history.snapshot();
        assertEquals(RecommendationHistory.MAX_REMEMBERED, remembered.size());
        assertFalse(remembered.contains("v0"));
        assertTrue(remembered.contains("v" + (RecommendationHistory.MAX_REMEMBERED + 4)));
    }

    private static VideoItem video(String id) {
        VideoItem item = new VideoItem();
        item.videoId = id;
        return item;
    }
}
