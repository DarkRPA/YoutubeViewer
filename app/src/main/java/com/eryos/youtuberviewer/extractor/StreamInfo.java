package com.eryos.youtuberviewer.extractor;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    /** Subtítulos subidos por el autor, por idioma. */
    public Map<String, List<SubtitleTrack>> subtitles = new LinkedHashMap<>();
    /** Subtítulos generados por YouTube (reconocimiento de voz y traducciones), por idioma. */
    @SerializedName("automatic_captions")
    public Map<String, List<SubtitleTrack>> automaticCaptions = new LinkedHashMap<>();
    /**
     * true si los streams vienen de la vía rápida (Innertube directo) y no de yt-dlp. Si su descarga falla,
     * se recurre a yt-dlp.
     */
    public boolean resolvedByFastPath;

    /**
     * @return true si incluye la lista HLS maestra de la vía rápida (respaldo si sus formatos directos dan 403)
     */
    public boolean hasHlsFallback() {
        if (!resolvedByFastPath) return false;
        for (StreamFormat format : getFormatsOrEmpty()) {
            if (format.isHls()) return true;
        }
        return false;
    }

    /**
     * @return true si los únicos formatos son HLS (ya se está usando el respaldo HLS)
     */
    public boolean isHlsOnly() {
        for (StreamFormat format : getFormatsOrEmpty()) {
            if (!format.isHls()) return false;
        }
        return !getFormatsOrEmpty().isEmpty();
    }

    /**
     * Copia con solo los formatos HLS (mismos datos y subtítulos), para reintentar por HLS.
     */
    public StreamInfo copyWithOnlyHls() {
        StreamInfo copy = new StreamInfo();
        copy.id = id;
        copy.title = title;
        copy.uploader = uploader;
        copy.thumbnail = thumbnail;
        copy.duration = duration;
        copy.subtitles = subtitles;
        copy.automaticCaptions = automaticCaptions;
        copy.resolvedByFastPath = resolvedByFastPath;
        for (StreamFormat format : getFormatsOrEmpty()) {
            if (format.isHls()) copy.formats.add(format);
        }
        return copy;
    }

    /**
     * @return Lista de formatos, nunca null
     */
    public List<StreamFormat> getFormatsOrEmpty() {
        return formats == null ? new ArrayList<StreamFormat>() : formats;
    }
}
