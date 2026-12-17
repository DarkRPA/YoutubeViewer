package com.eryos.youtuberviewer.extractor;

import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;

import java.util.EnumSet;
import java.util.Set;
import java.util.Locale;

/**
 * Detecta qué códecs de vídeo puede decodificar el dispositivo por hardware.
 * Decodificar AV1/VP9 por software a 1080p agota la batería y provoca saltos, así que solo
 * se consideran reproducibles los códecs con decodificador acelerado. AVC siempre se admite
 * porque todos los dispositivos Android lo decodifican por hardware.
 */
public final class HardwareCodecSupport {

    private static Set<VideoCodecFamily> cachedPlayableCodecs;

    private HardwareCodecSupport() {
    }

    /**
     * @return Conjunto de familias de códec reproducibles con aceleración por hardware
     */
    public static synchronized Set<VideoCodecFamily> getPlayableCodecs() {
        if (cachedPlayableCodecs != null) return cachedPlayableCodecs;

        Set<VideoCodecFamily> playableCodecs = EnumSet.of(VideoCodecFamily.AVC);
        MediaCodecInfo[] codecInfos = new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos();
        for (VideoCodecFamily family : new VideoCodecFamily[]{VideoCodecFamily.VP9, VideoCodecFamily.AV1}) {
            if (hasHardwareDecoder(codecInfos, family.getMimeType())) playableCodecs.add(family);
        }
        cachedPlayableCodecs = playableCodecs;
        return playableCodecs;
    }

    private static boolean hasHardwareDecoder(MediaCodecInfo[] codecInfos, String mimeType) {
        for (MediaCodecInfo codecInfo : codecInfos) {
            if (codecInfo.isEncoder()) continue;
            if (!supportsMimeType(codecInfo, mimeType)) continue;
            if (isHardwareAccelerated(codecInfo)) return true;
        }
        return false;
    }

    private static boolean supportsMimeType(MediaCodecInfo codecInfo, String mimeType) {
        for (String supportedType : codecInfo.getSupportedTypes()) {
            if (supportedType.equalsIgnoreCase(mimeType)) return true;
        }
        return false;
    }

    private static boolean isHardwareAccelerated(MediaCodecInfo codecInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return codecInfo.isHardwareAccelerated();
        String codecName = codecInfo.getName().toLowerCase(Locale.ROOT);
        return !codecName.startsWith("omx.google.") && !codecName.startsWith("c2.android.");
    }

    /**
     * Valor del criterio {@code vcodec} de {@code -S} de yt-dlp: prefiere ese códec o cualquiera "peor", así que se
     * indica el más eficiente que el dispositivo reproduce con fluidez (AV1 y VP9 ocupan menos que H.264).
     */
    public static String getYtDlpCodecSortValue() {
        Set<VideoCodecFamily> playableCodecs = getPlayableCodecs();
        if (playableCodecs.contains(VideoCodecFamily.AV1)) return "av01";
        if (playableCodecs.contains(VideoCodecFamily.VP9)) return "vp9";
        return "h264";
    }
}
