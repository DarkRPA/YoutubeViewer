package com.eryos.youtuberviewer.offline;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class OfflineCachePolicyTest {

    private static final long NOW = 100L * 24 * 60 * 60 * 1000;
    private static final long DAY = 24L * 60 * 60 * 1000;

    @Test
    public void videosOlderThanThirtyDaysAreRemoved() {
        List<OfflineVideo> videos = new ArrayList<>();
        videos.add(video("viejo", NOW - 31 * DAY));
        videos.add(video("justo", NOW - 30 * DAY));
        videos.add(video("nuevo", NOW - 29 * DAY));

        List<OfflineVideo> removed = OfflineCachePolicy.findVideosToRemove(videos, NOW, 0);

        assertEquals(2, removed.size());
        assertEquals("viejo", removed.get(0).videoId);
        assertEquals("justo", removed.get(1).videoId);
    }

    @Test
    public void fullCacheMakesRoomByRemovingTheOldest() {
        List<OfflineVideo> videos = new ArrayList<>();
        for (int index = 0; index < OfflineCachePolicy.MAX_VIDEOS; index++) {
            videos.add(video("v" + index, NOW - DAY + index * 1000L));
        }

        List<OfflineVideo> removed = OfflineCachePolicy.findVideosToRemove(videos, NOW, 1);

        assertEquals(1, removed.size());
        assertEquals("v0", removed.get(0).videoId);
    }

    @Test
    public void nothingIsRemovedWhileThereIsRoom() {
        List<OfflineVideo> videos = new ArrayList<>();
        for (int index = 0; index < OfflineCachePolicy.MAX_VIDEOS - 1; index++) videos.add(video("v" + index, NOW - DAY));
        assertTrue(OfflineCachePolicy.findVideosToRemove(videos, NOW, 1).isEmpty());
    }

    @Test
    public void expiredVideosCountTowardsTheFreedRoom() {
        List<OfflineVideo> videos = new ArrayList<>();
        videos.add(video("caducado", NOW - 40 * DAY));
        for (int index = 1; index < OfflineCachePolicy.MAX_VIDEOS; index++) videos.add(video("v" + index, NOW - DAY));

        List<OfflineVideo> removed = OfflineCachePolicy.findVideosToRemove(videos, NOW, 1);

        assertEquals(1, removed.size());
        assertEquals("caducado", removed.get(0).videoId);
    }

    @Test
    public void downloadDelayIsBetweenFiveAndTenMinutes() {
        Random random = new Random(1);
        for (int attempt = 0; attempt < 1000; attempt++) {
            long delay = OfflineCachePolicy.randomDownloadDelayMillis(random);
            assertTrue(delay >= 5 * 60 * 1000 && delay <= 10 * 60 * 1000);
        }
    }

    static OfflineVideo video(String videoId, long downloadedAtMillis) {
        OfflineVideo video = new OfflineVideo();
        video.videoId = videoId;
        video.title = "Vídeo " + videoId;
        video.videoFileName = videoId + ".mp4";
        video.downloadedAtMillis = downloadedAtMillis;
        video.sizeBytes = 1000;
        return video;
    }
}
