package com.eryos.youtuberviewer.download;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.annotation.RequiresApi;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Mueve un fichero descargado a una ubicación visible para el usuario.
 * <ul>
 *     <li>Android 10+: carpeta pública {@code Download/YoutuberViewer} vía MediaStore (sin permisos).</li>
 *     <li>Android 8-9: carpeta de descargas propia de la app en el almacenamiento externo.</li>
 * </ul>
 */
public class DownloadPublisher {

    private static final String PUBLIC_SUBDIRECTORY = "YoutuberViewer";

    private final Context context;

    public DownloadPublisher(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * @param sourceFile Fichero descargado en la caché de la app
     * @return URI del fichero publicado (Android 10+) o null en versiones anteriores
     * @throws IOException Si la copia falla
     */
    public Uri publish(File sourceFile) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return publishToMediaStore(sourceFile);
        publishToAppExternalDirectory(sourceFile);
        return null;
    }

    /**
     * @param fileName Nombre del fichero
     * @return Tipo MIME según la extensión
     */
    public static String mimeTypeFor(String fileName) {
        String lowerCaseName = fileName.toLowerCase(Locale.ROOT);
        if (lowerCaseName.endsWith(".mkv")) return "video/x-matroska";
        if (lowerCaseName.endsWith(".webm")) return "video/webm";
        if (lowerCaseName.endsWith(".m4a")) return "audio/mp4";
        return "video/mp4";
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private Uri publishToMediaStore(File sourceFile) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.getName());
        values.put(MediaStore.Downloads.MIME_TYPE, mimeTypeFor(sourceFile.getName()));
        values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + PUBLIC_SUBDIRECTORY);
        values.put(MediaStore.Downloads.IS_PENDING, 1);

        Uri itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (itemUri == null) throw new IOException("MediaStore no ha creado la entrada de descarga");

        try (InputStream input = new FileInputStream(sourceFile);
             OutputStream output = resolver.openOutputStream(itemUri)) {
            if (output == null) throw new IOException("No se puede escribir en MediaStore");
            copyStream(input, output);
        } catch (IOException copyError) {
            resolver.delete(itemUri, null, null);
            throw copyError;
        }

        ContentValues completedValues = new ContentValues();
        completedValues.put(MediaStore.Downloads.IS_PENDING, 0);
        resolver.update(itemUri, completedValues, null, null);
        return itemUri;
    }

    private void publishToAppExternalDirectory(File sourceFile) throws IOException {
        File targetDirectory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (targetDirectory == null) throw new IOException("Almacenamiento externo no disponible");
        File targetFile = new File(targetDirectory, sourceFile.getName());
        try (InputStream input = new FileInputStream(sourceFile); OutputStream output = new FileOutputStream(targetFile)) {
            copyStream(input, output);
        }
    }

    private static void copyStream(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        int read;
        while ((read = input.read(buffer)) > 0) output.write(buffer, 0, read);
    }
}
