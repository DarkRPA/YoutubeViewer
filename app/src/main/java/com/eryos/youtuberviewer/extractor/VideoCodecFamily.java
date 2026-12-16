package com.eryos.youtuberviewer.extractor;

import java.util.Locale;

/**
 * Familias de códec de vídeo que ofrece YouTube, ordenadas por eficiencia de compresión
 * (a igual bitrate, mayor eficiencia = mejor calidad).
 */
public enum VideoCodecFamily {
    AV1("video/av01", 3),
    VP9("video/x-vnd.on2.vp9", 2),
    AVC("video/avc", 1),
    UNKNOWN(null, 0);

    private final String mimeType;
    private final int compressionEfficiencyRank;

    VideoCodecFamily(String mimeType, int compressionEfficiencyRank) {
        this.mimeType = mimeType;
        this.compressionEfficiencyRank = compressionEfficiencyRank;
    }

    /**
     * @return Tipo MIME usado por MediaCodec para este códec
     */
    public String getMimeType() {
        return mimeType;
    }

    /**
     * @return Rango de eficiencia: mayor es mejor
     */
    public int getCompressionEfficiencyRank() {
        return compressionEfficiencyRank;
    }

    /**
     * Traduce el identificador de códec de yt-dlp (por ejemplo {@code avc1.640028}, {@code vp09.00.40.08},
     * {@code av01.0.08M.08}) a su familia.
     * @param ytDlpCodec Valor del campo vcodec
     * @return Familia correspondiente o {@link #UNKNOWN}
     */
    public static VideoCodecFamily fromYtDlpCodec(String ytDlpCodec) {
        if (ytDlpCodec == null) return UNKNOWN;
        String codec = ytDlpCodec.toLowerCase(Locale.ROOT);
        if (codec.startsWith("av01")) return AV1;
        if (codec.startsWith("vp09") || codec.startsWith("vp9")) return VP9;
        if (codec.startsWith("avc1") || codec.startsWith("h264")) return AVC;
        return UNKNOWN;
    }
}
