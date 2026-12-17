package com.eryos.youtuberviewer.offline;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Caché de vídeos del modo sin conexión en {@code files/offline_cache}: carpeta {@code videos}, carpeta
 * {@code thumbnails} e índice {@code index.json}. Todos los métodos están sincronizados porque la usan a la vez el
 * worker de descarga y la interfaz.
 */
public class OfflineCacheStore {

    private static final String ROOT_DIRECTORY = "offline_cache";
    private static final String VIDEOS_DIRECTORY = "videos";
    private static final String THUMBNAILS_DIRECTORY = "thumbnails";
    private static final String INDEX_FILE = "index.json";

    private static OfflineCacheStore instance;

    private final File rootDirectory;
    private final Gson gson = new Gson();
    private List<OfflineVideo> videos;

    /** Formato del índice en disco. */
    static class CacheIndex {
        List<OfflineVideo> videos = new ArrayList<>();
    }

    /**
     * @param rootDirectory Carpeta de la caché (se crea si no existe)
     */
    OfflineCacheStore(File rootDirectory) {
        this.rootDirectory = rootDirectory;
    }

    public static synchronized OfflineCacheStore getInstance(Context context) {
        if (instance == null) {
            instance = new OfflineCacheStore(new File(context.getApplicationContext().getFilesDir(), ROOT_DIRECTORY));
        }
        return instance;
    }

    /**
     * @return Los vídeos guardados cuyo fichero sigue existiendo, del más reciente al más antiguo
     */
    public synchronized List<OfflineVideo> getVideos() {
        List<OfflineVideo> available = new ArrayList<>();
        for (OfflineVideo video : loadIndex()) {
            if (getVideoFile(video).isFile()) available.add(video);
        }
        Collections.sort(available, Collections.reverseOrder(new OfflineCachePolicy.OldestFirstComparator()));
        return available;
    }

    public synchronized Set<String> getVideoIds() {
        Set<String> ids = new HashSet<>();
        for (OfflineVideo video : loadIndex()) ids.add(video.videoId);
        return ids;
    }

    public synchronized int getVideoCount() {
        return getVideos().size();
    }

    public synchronized long getTotalBytes() {
        long total = 0;
        for (OfflineVideo video : getVideos()) total += video.sizeBytes;
        return total;
    }

    /**
     * Borra los vídeos caducados y, si hace falta, los más antiguos para que quepan {@code slotsNeeded} nuevos.
     * @return Cuántos vídeos se han borrado
     */
    public synchronized int applyPolicy(long nowMillis, int slotsNeeded) {
        List<OfflineVideo> toRemove = OfflineCachePolicy.findVideosToRemove(loadIndex(), nowMillis, slotsNeeded);
        for (OfflineVideo video : toRemove) deleteFiles(video);
        if (!toRemove.isEmpty()) {
            videos.removeAll(toRemove);
            saveIndex();
        }
        return toRemove.size();
    }

    /**
     * Registra un vídeo cuyos ficheros ya están en las carpetas de la caché.
     */
    public synchronized void add(OfflineVideo video) {
        List<OfflineVideo> current = loadIndex();
        for (int index = current.size() - 1; index >= 0; index--) {
            if (current.get(index).videoId.equals(video.videoId)) current.remove(index);
        }
        current.add(video);
        saveIndex();
    }

    /** Borra todos los vídeos guardados. */
    public synchronized void clear() {
        for (OfflineVideo video : loadIndex()) deleteFiles(video);
        videos.clear();
        saveIndex();
        deleteChildren(getVideosDirectory());
        deleteChildren(getThumbnailsDirectory());
    }

    public synchronized File getVideosDirectory() {
        return ensureDirectory(new File(rootDirectory, VIDEOS_DIRECTORY));
    }

    public synchronized File getThumbnailsDirectory() {
        return ensureDirectory(new File(rootDirectory, THUMBNAILS_DIRECTORY));
    }

    public File getVideoFile(OfflineVideo video) {
        return new File(new File(rootDirectory, VIDEOS_DIRECTORY), video.videoFileName);
    }

    /** @return La miniatura guardada o null si no hay */
    public File getThumbnailFile(OfflineVideo video) {
        if (video.thumbnailFileName == null) return null;
        File thumbnail = new File(new File(rootDirectory, THUMBNAILS_DIRECTORY), video.thumbnailFileName);
        return thumbnail.isFile() ? thumbnail : null;
    }

    // ---------------------------------------------------------------- Índice en disco

    private List<OfflineVideo> loadIndex() {
        if (videos != null) return videos;
        videos = new ArrayList<>();
        File indexFile = new File(rootDirectory, INDEX_FILE);
        if (!indexFile.isFile()) return videos;
        try (Reader reader = new InputStreamReader(new FileInputStream(indexFile), StandardCharsets.UTF_8)) {
            CacheIndex index = gson.fromJson(reader, CacheIndex.class);
            if (index != null && index.videos != null) videos.addAll(index.videos);
        } catch (IOException | JsonParseException unreadableIndex) {
            // Índice dañado: se empieza de cero (los ficheros huérfanos se borran al vaciar la caché)
            videos.clear();
        }
        return videos;
    }

    /** Escribe el índice en un fichero temporal y lo renombra, para no dejarlo a medias. */
    private void saveIndex() {
        ensureDirectory(rootDirectory);
        CacheIndex index = new CacheIndex();
        index.videos = videos;
        File temporary = new File(rootDirectory, INDEX_FILE + ".tmp");
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(temporary), StandardCharsets.UTF_8)) {
            gson.toJson(index, writer);
        } catch (IOException writeError) {
            return;
        }
        File indexFile = new File(rootDirectory, INDEX_FILE);
        if (!temporary.renameTo(indexFile)) {
            indexFile.delete();
            temporary.renameTo(indexFile);
        }
    }

    // ---------------------------------------------------------------- Ficheros

    private void deleteFiles(OfflineVideo video) {
        getVideoFile(video).delete();
        File thumbnail = getThumbnailFile(video);
        if (thumbnail != null) thumbnail.delete();
    }

    private static File ensureDirectory(File directory) {
        if (!directory.isDirectory()) directory.mkdirs();
        return directory;
    }

    private static void deleteChildren(File directory) {
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) child.delete();
    }
}
