package com.eryos.youtuberviewer.innertube.model;

/**
 * Un vídeo o Short tal y como se muestra en una lista (tarjeta del feed, relacionado, resultado de búsqueda).
 */
public class VideoItem {

    public String videoId;
    public String title;
    public String channelName;
    public String channelId;
    public String channelAvatarUrl;
    public String thumbnailUrl;
    /** Duración ya formateada por YouTube ("12:34") o null en directos y Shorts. */
    public String durationText;
    /** Número de visualizaciones ya formateado ("1,2 M de visualizaciones"). */
    public String viewCountText;
    /** Antigüedad ya formateada ("hace 3 días"). */
    public String publishedText;
    public boolean isShort;
    public boolean isLive;
    /** Solo Shorts: parámetros para pedir la secuencia de Shorts que empieza en este. */
    public String shortsSequenceParams;
    /** Identificador de la estantería (carrusel) a la que pertenece el vídeo, o null si va suelto en el feed. */
    public String shelfId;
    /** Título de la estantería ("Últimas noticias"...), o null. */
    public String shelfTitle;
    /** Ruta del fichero guardado en la caché del modo sin conexión; null en los vídeos de YouTube. */
    public String localVideoPath;

    /**
     * @return Texto secundario de la tarjeta: "Canal · vistas · fecha", omitiendo las partes desconocidas
     */
    public String buildMetadataLine() {
        StringBuilder line = new StringBuilder();
        appendPart(line, channelName);
        appendPart(line, viewCountText);
        appendPart(line, publishedText);
        return line.toString();
    }

    private static void appendPart(StringBuilder line, String part) {
        if (part == null || part.trim().isEmpty()) return;
        if (line.length() > 0) line.append(" · ");
        line.append(part.trim());
    }
}
