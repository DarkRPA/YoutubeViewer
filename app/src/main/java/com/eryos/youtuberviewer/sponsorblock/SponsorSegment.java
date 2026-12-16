package com.eryos.youtuberviewer.sponsorblock;

/**
 * Segmento de SponsorBlock: un intervalo del vídeo marcado por la comunidad (patrocinio, autopromoción...).
 */
public class SponsorSegment {

    public static final String ACTION_SKIP = "skip";

    /** [inicio, fin] en segundos. */
    public double[] segment;
    public String category;
    public String actionType;
    public String UUID;

    /**
     * @return Inicio del segmento en milisegundos
     */
    public long getStartMillis() {
        return Math.round(segment[0] * 1000);
    }

    /**
     * @return Fin del segmento en milisegundos
     */
    public long getEndMillis() {
        return Math.round(segment[1] * 1000);
    }

    /**
     * @return true si el segmento es válido y su acción es saltarlo
     */
    public boolean isSkippable() {
        return segment != null && segment.length == 2 && segment[1] > segment[0] && ACTION_SKIP.equals(actionType);
    }
}
