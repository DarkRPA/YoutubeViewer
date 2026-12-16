package com.eryos.youtuberviewer.ui.downloads;

import android.net.Uri;

/**
 * Un vídeo ya descargado y guardado en el dispositivo.
 */
public class DownloadedVideo {

    public Uri uri;
    public String title;
    public long sizeBytes;
    public long durationMillis;
    public long addedAtMillis;
}
