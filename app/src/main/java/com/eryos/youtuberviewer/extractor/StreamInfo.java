package com.eryos.youtuberviewer.extractor;

import java.util.ArrayList;
import java.util.List;

/**
 * Información de un vídeo devuelta por {@code yt-dlp --dump-json}.
 */
public class StreamInfo {

    public String id;
    public String title;
    public String uploader;
    public String thumbnail;
    /** Duración en segundos. */
    public Double duration;
    public List<StreamFormat> formats = new ArrayList<>();

    /**
     * @return Lista de formatos, nunca null
     */
    public List<StreamFormat> getFormatsOrEmpty() {
        return formats == null ? new ArrayList<StreamFormat>() : formats;
    }
}
