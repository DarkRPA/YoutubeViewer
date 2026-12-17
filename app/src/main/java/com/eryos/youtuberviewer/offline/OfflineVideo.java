package com.eryos.youtuberviewer.offline;

/**
 * Un vídeo guardado en la caché del modo sin conexión. Se serializa con Gson en el índice de la caché.
 */
public class OfflineVideo {

    public String videoId;
    public String title;
    public String channelName;
    /** Duración tal como la muestra YouTube ("12:34"); puede ser null. */
    public String durationText;
    /** Nombre del fichero de vídeo dentro de la carpeta de vídeos de la caché. */
    public String videoFileName;
    /** Nombre de la miniatura dentro de la carpeta de miniaturas, o null si no se pudo descargar. */
    public String thumbnailFileName;
    public long downloadedAtMillis;
    public long sizeBytes;
}
