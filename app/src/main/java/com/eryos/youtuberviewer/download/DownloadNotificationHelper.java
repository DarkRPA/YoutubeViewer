package com.eryos.youtuberviewer.download;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.eryos.youtuberviewer.R;

/**
 * Crea y actualiza las notificaciones de las descargas.
 */
public class DownloadNotificationHelper {

    private static final String CHANNEL_ID = "downloads";

    private final Context context;

    public DownloadNotificationHelper(Context context) {
        this.context = context.getApplicationContext();
        createChannelIfNeeded();
    }

    /**
     * @param videoId Vídeo descargado
     * @return Identificador estable de la notificación de progreso de esta descarga
     */
    public static int notificationIdFor(String videoId) {
        return videoId.hashCode();
    }

    /**
     * @param title Título del vídeo
     * @param progressPercent Progreso 0-100, o negativo si es indeterminado
     * @param cancelIntent Acción para cancelar la descarga
     * @return Notificación de progreso (persistente)
     */
    public Notification buildProgressNotification(String title, int progressPercent, PendingIntent cancelIntent) {
        boolean indeterminate = progressPercent < 0;
        return new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(indeterminate
                        ? context.getString(R.string.download_preparing)
                        : context.getString(R.string.download_progress, progressPercent))
                .setProgress(100, Math.max(progressPercent, 0), indeterminate)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, context.getString(R.string.download_cancel), cancelIntent)
                .build();
    }

    /**
     * Muestra la notificación final de una descarga completada.
     * @param videoId Vídeo descargado
     * @param title Título del vídeo
     * @param savedFileUri URI del fichero guardado (para abrirlo) o null si no se puede abrir directamente
     * @param mimeType Tipo MIME del fichero
     */
    public void showCompleted(String videoId, String title, Uri savedFileUri, String mimeType) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
                .setContentText(context.getString(R.string.download_completed))
                .setAutoCancel(true);
        if (savedFileUri != null) {
            Intent openIntent = new Intent(Intent.ACTION_VIEW);
            openIntent.setDataAndType(savedFileUri, mimeType);
            openIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            builder.setContentIntent(PendingIntent.getActivity(context, notificationIdFor(videoId), openIntent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
        notify(notificationIdFor(videoId) + 1, builder.build());
    }

    /**
     * Muestra la notificación de una descarga fallida.
     * @param videoId Vídeo
     * @param title Título del vídeo
     * @param reason Motivo legible
     */
    public void showFailed(String videoId, String title, String reason) {
        Notification notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle(title)
                .setContentText(context.getString(R.string.download_failed, reason))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(context.getString(R.string.download_failed, reason)))
                .setAutoCancel(true)
                .build();
        notify(notificationIdFor(videoId) + 1, notification);
    }

    private void notify(int notificationId, Notification notification) {
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification);
        } catch (SecurityException notificationPermissionDenied) {
            // Sin permiso de notificaciones: la descarga se completa igualmente
        }
    }

    private void createChannelIfNeeded() {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.download_channel_name), NotificationManager.IMPORTANCE_LOW);
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
}
