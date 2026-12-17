package com.eryos.youtuberviewer.offline;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

import androidx.core.app.NotificationCompat;

import com.eryos.youtuberviewer.R;

/**
 * Notificación discreta (importancia mínima) que Android exige mientras se guarda un vídeo del modo sin conexión.
 */
public class OfflineNotificationHelper {

    public static final int NOTIFICATION_ID = 0x0FF1;
    private static final String CHANNEL_ID = "offline_cache";

    private final Context context;

    public OfflineNotificationHelper(Context context) {
        this.context = context.getApplicationContext();
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                this.context.getString(R.string.offline_channel_name), NotificationManager.IMPORTANCE_MIN);
        this.context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    /**
     * @param videoTitle Vídeo que se está guardando, o null mientras se elige
     */
    public Notification buildProgressNotification(String videoTitle) {
        return new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(context.getString(R.string.offline_notification_title))
                .setContentText(videoTitle)
                .setProgress(0, 0, true)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build();
    }
}
