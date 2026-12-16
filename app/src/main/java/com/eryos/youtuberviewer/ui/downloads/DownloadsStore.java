package com.eryos.youtuberviewer.ui.downloads;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.annotation.RequiresApi;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Lista y borra los vídeos descargados por la app (los mismos sitios donde los guarda
 * {@code DownloadPublisher}).
 */
public class DownloadsStore {

    private static final String PUBLIC_SUBDIRECTORY = Environment.DIRECTORY_DOWNLOADS + "/YoutuberViewer";

    private final Context context;

    public DownloadsStore(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * @return Vídeos descargados, del más reciente al más antiguo. Bloquea el hilo: llamar en segundo plano.
     */
    public List<DownloadedVideo> listDownloads() {
        List<DownloadedVideo> videos = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? queryMediaStore()
                : listAppExternalDirectory();
        Collections.sort(videos, new NewestFirst());
        return videos;
    }

    /**
     * @param video Vídeo a borrar
     * @return true si se ha borrado
     */
    public boolean delete(DownloadedVideo video) {
        if ("file".equals(video.uri.getScheme())) {
            String path = video.uri.getPath();
            return path != null && new File(path).delete();
        }
        try {
            return context.getContentResolver().delete(video.uri, null, null) > 0;
        } catch (SecurityException notOwnedAnymore) {
            // Tras reinstalar la app, Android ya no la considera propietaria del fichero
            return false;
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private List<DownloadedVideo> queryMediaStore() {
        List<DownloadedVideo> videos = new ArrayList<>();
        ContentResolver resolver = context.getContentResolver();
        String[] projection = {
                MediaStore.Downloads._ID,
                MediaStore.Downloads.DISPLAY_NAME,
                MediaStore.Downloads.SIZE,
                MediaStore.Downloads.DATE_ADDED,
                MediaStore.Downloads.DURATION
        };
        String selection = MediaStore.Downloads.RELATIVE_PATH + " LIKE ? AND " + MediaStore.Downloads.IS_PENDING + " = 0";
        String[] selectionArguments = {PUBLIC_SUBDIRECTORY + "%"};

        try (Cursor cursor = resolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection,
                selectionArguments, null)) {
            if (cursor == null) return videos;
            while (cursor.moveToNext()) {
                DownloadedVideo video = new DownloadedVideo();
                long id = cursor.getLong(0);
                video.uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id);
                video.title = buildTitleFromFileName(cursor.getString(1));
                video.sizeBytes = cursor.getLong(2);
                video.addedAtMillis = cursor.getLong(3) * 1000;
                video.durationMillis = cursor.isNull(4) ? 0 : cursor.getLong(4);
                videos.add(video);
            }
        }
        return videos;
    }

    private List<DownloadedVideo> listAppExternalDirectory() {
        List<DownloadedVideo> videos = new ArrayList<>();
        File directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        File[] files = directory == null ? null : directory.listFiles();
        if (files == null) return videos;
        for (File file : files) {
            if (!file.isFile()) continue;
            DownloadedVideo video = new DownloadedVideo();
            video.uri = Uri.fromFile(file);
            video.title = buildTitleFromFileName(file.getName());
            video.sizeBytes = file.length();
            video.addedAtMillis = file.lastModified();
            videos.add(video);
        }
        return videos;
    }

    /**
     * Los ficheros se guardan como {@code "Título [idDelVídeo].mp4"}: se quitan el id y la extensión.
     * @param fileName Nombre del fichero
     * @return Título legible
     */
    static String buildTitleFromFileName(String fileName) {
        if (fileName == null) return "";
        String title = fileName;
        int extensionStart = title.lastIndexOf('.');
        if (extensionStart > 0) title = title.substring(0, extensionStart);
        int idStart = title.lastIndexOf(" [");
        if (idStart > 0 && title.endsWith("]")) title = title.substring(0, idStart);
        return title;
    }

    private static class NewestFirst implements Comparator<DownloadedVideo> {
        @Override
        public int compare(DownloadedVideo first, DownloadedVideo second) {
            return Long.compare(second.addedAtMillis, first.addedAtMillis);
        }
    }
}
