package com.eryos.youtuberviewer.ui.feed;

import static org.junit.Assert.assertEquals;

import com.eryos.youtuberviewer.innertube.model.VideoItem;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Pruebas de la agrupación de una página del feed en filas.
 */
public class FeedRowTest {

    @Test
    public void groupsAllShortsOfAPageIntoOneShelfAtTheFirstShortPosition() {
        List<VideoItem> items = new ArrayList<>();
        items.add(video("v1", false));
        items.add(video("s1", true));
        items.add(video("v2", false));
        items.add(video("s2", true));
        items.add(video("v3", false));

        List<FeedRow> rows = FeedRow.groupIntoRows(items);

        assertEquals(4, rows.size());
        assertEquals("v1", rows.get(0).video.videoId);
        assertEquals(FeedRow.TYPE_SHORTS_SHELF, rows.get(1).type);
        assertEquals(2, rows.get(1).shelfItems.size());
        assertEquals("v2", rows.get(2).video.videoId);
        assertEquals("v3", rows.get(3).video.videoId);
    }

    @Test
    public void pageWithoutShortsHasNoShelf() {
        List<VideoItem> items = new ArrayList<>();
        items.add(video("v1", false));
        items.add(video("v2", false));
        List<FeedRow> rows = FeedRow.groupIntoRows(items);
        assertEquals(2, rows.size());
        assertEquals(FeedRow.TYPE_VIDEO, rows.get(1).type);
    }

    @Test
    public void groupsTitledShelfVideosIntoACarouselInsteadOfFloodingTheFeed() {
        List<VideoItem> items = new ArrayList<>();
        items.add(video("v1", false));
        items.add(shelfVideo("n1", "shelf-1", "Últimas noticias"));
        items.add(shelfVideo("n2", "shelf-1", "Últimas noticias"));
        items.add(shelfVideo("n3", "shelf-1", "Últimas noticias"));
        items.add(video("v2", false));

        List<FeedRow> rows = FeedRow.groupIntoRows(items);

        assertEquals(3, rows.size());
        assertEquals(FeedRow.TYPE_VIDEO_SHELF, rows.get(1).type);
        assertEquals("Últimas noticias", rows.get(1).shelfTitle);
        assertEquals(3, rows.get(1).shelfItems.size());
        assertEquals("v2", rows.get(2).video.videoId);
    }

    private static VideoItem shelfVideo(String id, String shelfId, String shelfTitle) {
        VideoItem item = video(id, false);
        item.shelfId = shelfId;
        item.shelfTitle = shelfTitle;
        return item;
    }

    private static VideoItem video(String id, boolean isShort) {
        VideoItem item = new VideoItem();
        item.videoId = id;
        item.isShort = isShort;
        return item;
    }
}
