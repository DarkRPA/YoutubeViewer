package com.eryos.youtuberviewer.extractor;

/**
 * Un fichero de subtítulos de un idioma, en el formato de {@code yt-dlp --dump-json}
 * ({@code subtitles} y {@code automatic_captions}).
 */
public class SubtitleTrack {

    /** Formato del fichero: vtt, srv3, json3... */
    public String ext;
    public String url;
    /** Nombre legible del idioma. */
    public String name;
}
