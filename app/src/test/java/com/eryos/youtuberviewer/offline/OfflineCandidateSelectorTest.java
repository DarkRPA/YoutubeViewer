package com.eryos.youtuberviewer.offline;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.eryos.youtuberviewer.innertube.model.VideoItem;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class OfflineCandidateSelectorTest {

    @Test
    public void shortsLivesUndatedAndCachedVideosAreSkipped() {
        List<VideoItem> items = new ArrayList<>();
        items.add(item("normal", "10:00"));
        VideoItem shortItem = item("short", "0:30");
        shortItem.isShort = true;
        items.add(shortItem);
        VideoItem live = item("directo", "1:00:00");
        live.isLive = true;
        items.add(live);
        items.add(item("estreno", null));
        items.add(item("guardado", "5:00"));
        items.add(item("normal", "10:00"));

        Set<String> cached = new HashSet<>();
        cached.add("guardado");
        List<VideoItem> candidates = OfflineCandidateSelector.filterCandidates(items, cached);

        assertEquals(1, candidates.size());
        assertEquals("normal", candidates.get(0).videoId);
    }

    @Test
    public void pickRandomReturnsNullWhenNothingIsNew() {
        List<VideoItem> items = new ArrayList<>();
        items.add(item("guardado", "5:00"));
        assertNull(OfflineCandidateSelector.pickRandom(items, Collections.singleton("guardado"), new Random(1)));
    }

    @Test
    public void pickRandomCoversAllCandidates() {
        List<VideoItem> items = new ArrayList<>();
        for (int index = 0; index < 4; index++) items.add(item("v" + index, "3:00"));
        Set<String> picked = new HashSet<>();
        Random random = new Random(2);
        for (int attempt = 0; attempt < 100; attempt++) {
            picked.add(OfflineCandidateSelector.pickRandom(items, Collections.<String>emptySet(), random).videoId);
        }
        assertEquals(4, picked.size());
    }

    private static VideoItem item(String videoId, String durationText) {
        VideoItem item = new VideoItem();
        item.videoId = videoId;
        item.title = videoId;
        item.durationText = durationText;
        return item;
    }
}
