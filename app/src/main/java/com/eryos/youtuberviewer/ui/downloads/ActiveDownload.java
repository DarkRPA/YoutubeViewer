package com.eryos.youtuberviewer.ui.downloads;

import java.util.UUID;

/**
 * Una descarga en cola o en progreso (procedente de WorkManager).
 */
public class ActiveDownload {

    public UUID workId;
    public String title;
    /** Porcentaje 0-100 o negativo si aún no ha empezado. */
    public int progressPercent = -1;
}
