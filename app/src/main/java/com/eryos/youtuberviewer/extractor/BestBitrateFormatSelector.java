package com.eryos.youtuberviewer.extractor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Elige los streams de mayor calidad que el dispositivo puede reproducir.
 *
 * Criterios para el vídeo, en orden:
 * <ol>
 *     <li>Mayor resolución sin superar el máximo configurado (por defecto 1080p)</li>
 *     <li>Mayor tasa de fotogramas</li>
 *     <li>Códec preferido por el usuario, si lo hay</li>
 *     <li>Códec más eficiente (AV1 &gt; VP9 &gt; AVC) entre los que el dispositivo decodifica por hardware</li>
 *     <li>Mayor bitrate</li>
 * </ol>
 * Para el audio: pista original del vídeo (no doblada) y después mayor bitrate.
 */
public class BestBitrateFormatSelector {

    private static final String DYNAMIC_RANGE_SDR = "SDR";

    private final int maxHeight;
    private final Set<VideoCodecFamily> playableCodecs;
    private final VideoCodecFamily preferredCodec;

    /**
     * @param maxHeight Altura máxima permitida (por ejemplo 1080)
     * @param playableCodecs Códecs que el dispositivo puede decodificar con fluidez
     * @param preferredCodec Códec preferido por el usuario o null para elección automática
     */
    public BestBitrateFormatSelector(int maxHeight, Set<VideoCodecFamily> playableCodecs, VideoCodecFamily preferredCodec) {
        this.maxHeight = maxHeight;
        this.playableCodecs = playableCodecs;
        this.preferredCodec = preferredCodec;
    }

    /**
     * @param streamInfo Información del vídeo obtenida con yt-dlp
     * @return Streams elegidos o null si no hay ningún formato reproducible
     */
    public SelectedStreams select(StreamInfo streamInfo) {
        SelectedStreams selected = selectIgnoringOrigin(streamInfo);
        if (selected != null) selected.setFromFastPath(streamInfo.resolvedByFastPath);
        return selected;
    }

    private SelectedStreams selectIgnoringOrigin(StreamInfo streamInfo) {
        List<StreamFormat> formats = streamInfo.getFormatsOrEmpty();
        StreamFormat bestVideo = selectBestVideoOnly(formats);
        StreamFormat bestAudio = selectBestAudio(formats);
        if (bestVideo != null && bestAudio != null) return new SelectedStreams(bestVideo, bestAudio);

        StreamFormat bestCombined = selectBestCombined(formats);
        if (bestCombined != null) return new SelectedStreams(bestCombined, null);

        StreamFormat bestHls = selectBestHls(formats);
        if (bestHls != null) return new SelectedStreams(bestHls, null);
        return null;
    }

    /**
     * Respaldo para directos: yt-dlp solo ofrece variantes HLS con vídeo y audio juntos.
     * Se elige la de mayor resolución permitida y, a igualdad, la de mayor bitrate.
     */
    StreamFormat selectBestHls(List<StreamFormat> formats) {
        StreamFormat best = null;
        for (StreamFormat format : formats) {
            if (!format.isHls() || StreamFormat.NO_CODEC.equals(format.vcodec)) continue;
            if (format.getResolution() > maxHeight) continue;
            boolean higherResolution = best == null || format.getResolution() > best.getResolution();
            boolean sameResolutionHigherBitrate = best != null && format.getResolution() == best.getResolution()
                    && format.getTotalBitrateOrZero() > best.getTotalBitrateOrZero();
            if (higherResolution || sameResolutionHigherBitrate) {
                best = format;
            }
        }
        return best;
    }

    /**
     * Resoluciones que el usuario puede elegir manualmente para este vídeo (sin aplicar el máximo
     * configurado), de mayor a menor. Solo se incluyen las que este dispositivo puede reproducir.
     * @param streamInfo Información del vídeo
     * @return Resoluciones distintas (lado corto en píxeles)
     */
    public List<Integer> listSelectableResolutions(StreamInfo streamInfo) {
        TreeSet<Integer> resolutions = new TreeSet<>(Collections.<Integer>reverseOrder());
        for (StreamFormat format : streamInfo.getFormatsOrEmpty()) {
            boolean playableVideoOnly = format.isVideoOnly() && format.isDirectHttps()
                    && playableCodecs.contains(format.getVideoCodecFamily())
                    && (format.dynamicRange == null || DYNAMIC_RANGE_SDR.equals(format.dynamicRange));
            boolean playableHls = format.isHls() && !StreamFormat.NO_CODEC.equals(format.vcodec);
            if ((playableVideoOnly || playableHls) && format.getResolution() > 0) resolutions.add(format.getResolution());
        }
        return new ArrayList<>(resolutions);
    }

    /**
     * @param formats Todos los formatos del vídeo
     * @return El mejor formato solo-vídeo que cumple las restricciones o null
     */
    StreamFormat selectBestVideoOnly(List<StreamFormat> formats) {
        List<StreamFormat> candidates = new ArrayList<>();
        for (StreamFormat format : formats) {
            if (!format.isVideoOnly() || !format.isDirectHttps()) continue;
            if (format.getResolution() > maxHeight) continue;
            if (!playableCodecs.contains(format.getVideoCodecFamily())) continue;
            if (format.dynamicRange != null && !DYNAMIC_RANGE_SDR.equals(format.dynamicRange)) continue;
            candidates.add(format);
        }
        if (candidates.isEmpty()) return null;
        return Collections.max(candidates, new VideoQualityComparator());
    }

    /**
     * @param formats Todos los formatos del vídeo
     * @return El mejor formato solo-audio o null
     */
    StreamFormat selectBestAudio(List<StreamFormat> formats) {
        List<StreamFormat> candidates = new ArrayList<>();
        for (StreamFormat format : formats) {
            if (!format.isAudioOnly() || !format.isDirectHttps()) continue;
            // Las variantes con compresión de rango dinámico (DRC) reducen la calidad
            if (format.formatId != null && format.formatId.contains("drc")) continue;
            candidates.add(format);
        }
        if (candidates.isEmpty()) return null;
        return Collections.max(candidates, new AudioQualityComparator());
    }

    /**
     * Respaldo para vídeos sin streams DASH: formato con vídeo y audio en el mismo fichero.
     */
    private StreamFormat selectBestCombined(List<StreamFormat> formats) {
        StreamFormat best = null;
        for (StreamFormat format : formats) {
            boolean combined = !format.isVideoOnly() && !format.isAudioOnly()
                    && !StreamFormat.NO_CODEC.equals(format.vcodec) && format.vcodec != null;
            if (!combined || !format.isDirectHttps() || format.getResolution() > maxHeight) continue;
            if (best == null || format.getResolution() > best.getResolution()) best = format;
        }
        return best;
    }

    /**
     * Ordena formatos de vídeo de peor a mejor según los criterios de la clase.
     */
    private class VideoQualityComparator implements Comparator<StreamFormat> {
        @Override
        public int compare(StreamFormat first, StreamFormat second) {
            int byHeight = Integer.compare(first.getResolution(), second.getResolution());
            if (byHeight != 0) return byHeight;

            int byFps = Double.compare(fpsOrZero(first), fpsOrZero(second));
            if (byFps != 0) return byFps;

            int byPreference = Boolean.compare(isPreferredCodec(first), isPreferredCodec(second));
            if (byPreference != 0) return byPreference;

            int byEfficiency = Integer.compare(first.getVideoCodecFamily().getCompressionEfficiencyRank(),
                    second.getVideoCodecFamily().getCompressionEfficiencyRank());
            if (byEfficiency != 0) return byEfficiency;

            return Double.compare(first.getTotalBitrateOrZero(), second.getTotalBitrateOrZero());
        }

        private boolean isPreferredCodec(StreamFormat format) {
            return preferredCodec != null && format.getVideoCodecFamily() == preferredCodec;
        }

        private double fpsOrZero(StreamFormat format) {
            return format.fps == null ? 0 : format.fps;
        }
    }

    /**
     * Ordena formatos de audio de peor a mejor: primero la pista original, después el bitrate.
     */
    private static class AudioQualityComparator implements Comparator<StreamFormat> {
        @Override
        public int compare(StreamFormat first, StreamFormat second) {
            int byLanguage = Integer.compare(languagePreferenceOf(first), languagePreferenceOf(second));
            if (byLanguage != 0) return byLanguage;
            return Double.compare(audioBitrateOf(first), audioBitrateOf(second));
        }

        private int languagePreferenceOf(StreamFormat format) {
            return format.languagePreference == null ? -1 : format.languagePreference;
        }

        private double audioBitrateOf(StreamFormat format) {
            if (format.abr != null) return format.abr;
            return format.getTotalBitrateOrZero();
        }
    }
}
