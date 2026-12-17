package com.eryos.youtuberviewer.offline;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public class OfflineCacheStoreTest {

    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final long NOW = 100 * DAY;

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void indexSurvivesReopeningAndListsNewestFirst() throws IOException {
        File root = temporaryFolder.newFolder("cache");
        OfflineCacheStore store = new OfflineCacheStore(root);
        addWithFile(store, OfflineCachePolicyTest.video("antiguo", NOW - 2 * DAY));
        addWithFile(store, OfflineCachePolicyTest.video("reciente", NOW - DAY));

        OfflineCacheStore reopened = new OfflineCacheStore(root);

        assertEquals(2, reopened.getVideoCount());
        assertEquals("reciente", reopened.getVideos().get(0).videoId);
        assertTrue(reopened.getVideoIds().contains("antiguo"));
    }

    @Test
    public void videosWhoseFileIsMissingAreNotListed() throws IOException {
        OfflineCacheStore store = new OfflineCacheStore(temporaryFolder.newFolder("cache"));
        store.add(OfflineCachePolicyTest.video("sin_fichero", NOW));
        assertEquals(0, store.getVideoCount());
    }

    @Test
    public void applyPolicyDeletesExpiredFiles() throws IOException {
        OfflineCacheStore store = new OfflineCacheStore(temporaryFolder.newFolder("cache"));
        OfflineVideo expired = OfflineCachePolicyTest.video("caducado", NOW - 31 * DAY);
        addWithFile(store, expired);
        addWithFile(store, OfflineCachePolicyTest.video("vigente", NOW - DAY));

        assertEquals(1, store.applyPolicy(NOW, 0));

        assertFalse(store.getVideoFile(expired).exists());
        assertEquals(1, store.getVideoCount());
        assertFalse(store.getVideoIds().contains("caducado"));
    }

    @Test
    public void clearRemovesEverything() throws IOException {
        OfflineCacheStore store = new OfflineCacheStore(temporaryFolder.newFolder("cache"));
        addWithFile(store, OfflineCachePolicyTest.video("uno", NOW));
        addWithFile(store, OfflineCachePolicyTest.video("dos", NOW));

        store.clear();

        assertEquals(0, store.getVideoCount());
        String[] remainingFiles = store.getVideosDirectory().list();
        assertEquals(0, remainingFiles == null ? 0 : remainingFiles.length);
    }

    @Test
    public void corruptIndexStartsEmpty() throws IOException {
        File root = temporaryFolder.newFolder("cache");
        try (FileOutputStream output = new FileOutputStream(new File(root, "index.json"))) {
            output.write("{no es json".getBytes());
        }
        assertEquals(0, new OfflineCacheStore(root).getVideoCount());
    }

    private static void addWithFile(OfflineCacheStore store, OfflineVideo video) throws IOException {
        try (FileOutputStream output = new FileOutputStream(new File(store.getVideosDirectory(), video.videoFileName))) {
            output.write(new byte[16]);
        }
        store.add(video);
    }
}
