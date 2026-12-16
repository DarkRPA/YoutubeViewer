package com.eryos.youtuberviewer.extractor;

import com.google.gson.annotations.SerializedName;

import java.util.HashMap;
import java.util.Map;

/**
 * Un formato (stream) de un vídeo tal y como lo describe {@code yt-dlp --dump-json}.
 */
public class StreamFormat {

    public static final String NO_CODEC = "none";

    @SerializedName("format_id")
    public String formatId;
    public String url;
    public String ext;
    public String protocol;
    public String vcodec;
    public String acodec;
    public Integer width;
    public Integer height;
    public Double fps;
    /** Bitrate total en kbit/s. */
    public Double tbr;
    /** Bitrate de audio en kbit/s. */
    public Double abr;
    @SerializedName("dynamic_range")
    public String dynamicRange;
    @SerializedName("language_preference")
    public Integer languagePreference;
    @SerializedName("format_note")
    public String formatNote;
    @SerializedName("http_headers")
    public Map<String, String> httpHeaders = new HashMap<>();

    /**
     * @return true si el formato solo contiene vídeo (stream DASH separado)
     */
    public boolean isVideoOnly() {
        return hasCodec(vcodec) && !hasCodec(acodec);
    }

    /**
     * @return true si el formato solo contiene audio
     */
    public boolean isAudioOnly() {
        return hasCodec(acodec) && !hasCodec(vcodec);
    }

    /**
     * @return true si el stream se sirve por HTTPS directo (reproducible y descargable sin manifiestos)
     */
    public boolean isDirectHttps() {
        return "https".equals(protocol) && url != null;
    }

    /**
     * @return true si el formato es una lista HLS (directos y formatos Premium)
     */
    public boolean isHls() {
        return protocol != null && protocol.startsWith("m3u8") && url != null;
    }

    /**
     * Para diagnóstico: indica a qué familia de IP está ligada la URL (parámetro {@code ip=} de googlevideo).
     * @return "IPv6", "IPv4" o "desconocida"
     */
    public String describeBoundIpFamily() {
        if (url == null) return "desconocida";
        int start = url.indexOf("ip=");
        if (start < 0) return "desconocida";
        int end = url.indexOf('&', start);
        String ip = url.substring(start + 3, end < 0 ? url.length() : end);
        return ip.contains(":") || ip.contains("%3A") ? "IPv6" : "IPv4";
    }

    /**
     * @return Familia del códec de vídeo
     */
    public VideoCodecFamily getVideoCodecFamily() {
        return VideoCodecFamily.fromYtDlpCodec(vcodec);
    }

    /**
     * @return Bitrate total o 0 si yt-dlp no lo informa
     */
    public double getTotalBitrateOrZero() {
        return tbr == null ? 0 : tbr;
    }

    /**
     * @return Altura en píxeles o 0 si se desconoce
     */
    public int getHeightOrZero() {
        return height == null ? 0 : height;
    }

    /**
     * Resolución nominal del formato: el lado más corto (un vídeo vertical 1080x1920 es "1080p"),
     * igual que el criterio {@code res} de yt-dlp.
     * @return Lado corto en píxeles o 0 si se desconoce
     */
    public int getResolution() {
        if (width == null || width <= 0) return getHeightOrZero();
        return Math.min(width, getHeightOrZero());
    }

    private static boolean hasCodec(String codec) {
        return codec != null && !codec.isEmpty() && !NO_CODEC.equals(codec);
    }

    @Override
    public String toString() {
        return formatId + " " + getHeightOrZero() + "p " + vcodec + "/" + acodec + " " + Math.round(getTotalBitrateOrZero()) + "kbps";
    }
}
