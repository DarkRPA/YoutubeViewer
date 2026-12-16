package com.eryos.youtuberviewer.player;

import com.eryos.youtuberviewer.extractor.BestBitrateFormatSelector;
import com.eryos.youtuberviewer.extractor.SelectedStreams;
import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.extractor.VideoCodecFamily;

import java.util.List;
import java.util.Set;

/**
 * Decide qué calidad se reproduce de un vídeo:
 * <ul>
 *     <li><b>Automática</b>: la mejor hasta el máximo permitido (el de Ajustes, o 480p en modo conexión lenta).
 *     Si hay cortes repetidos, {@link #downgradeAfterRebuffering()} baja un escalón.</li>
 *     <li><b>Manual</b>: la resolución elegida por el usuario en el reproductor.</li>
 * </ul>
 * No depende de Android para poder probarla.
 */
public class StreamQualityController {

    /** Valor de {@link #getManualResolution()} cuando la calidad es automática. */
    public static final int AUTOMATIC = 0;

    private final Set<VideoCodecFamily> playableCodecs;
    private final VideoCodecFamily preferredCodec;
    private int automaticMaxResolution;
    private int manualResolution = AUTOMATIC;
    private StreamInfo streamInfo;
    private SelectedStreams currentStreams;

    /**
     * @param playableCodecs Códecs con decodificación por hardware
     * @param preferredCodec Códec preferido o null
     * @param automaticMaxResolution Resolución máxima en modo automático
     */
    public StreamQualityController(Set<VideoCodecFamily> playableCodecs, VideoCodecFamily preferredCodec,
                                   int automaticMaxResolution) {
        this.playableCodecs = playableCodecs;
        this.preferredCodec = preferredCodec;
        this.automaticMaxResolution = automaticMaxResolution;
    }

    /**
     * Empieza con un vídeo nuevo en calidad automática.
     * @return Streams a reproducir o null si no hay ninguno reproducible
     */
    public SelectedStreams startWith(StreamInfo newStreamInfo, int newAutomaticMaxResolution) {
        streamInfo = newStreamInfo;
        automaticMaxResolution = newAutomaticMaxResolution;
        manualResolution = AUTOMATIC;
        currentStreams = selectFor(automaticMaxResolution);
        return currentStreams;
    }

    /**
     * Cambia la calidad (desde el menú del reproductor).
     * @param resolution Resolución elegida o {@link #AUTOMATIC}
     * @return Nuevos streams o null si no hay vídeo
     */
    public SelectedStreams chooseResolution(int resolution) {
        if (streamInfo == null) return null;
        manualResolution = resolution;
        currentStreams = selectFor(resolution == AUTOMATIC ? automaticMaxResolution : resolution);
        return currentStreams;
    }

    /**
     * Con calidad automática, baja al siguiente escalón disponible por debajo de la resolución actual.
     * @return Nuevos streams, o null si la calidad es manual o ya está en la más baja
     */
    public SelectedStreams downgradeAfterRebuffering() {
        if (streamInfo == null || currentStreams == null || manualResolution != AUTOMATIC) return null;
        int current = currentStreams.getVideoFormat().getResolution();
        for (int resolution : getSelectableResolutions()) {
            if (resolution < current) {
                automaticMaxResolution = resolution;
                currentStreams = selectFor(resolution);
                return currentStreams;
            }
        }
        return null;
    }

    /** @return Resoluciones elegibles, de mayor a menor */
    public List<Integer> getSelectableResolutions() {
        return new BestBitrateFormatSelector(Integer.MAX_VALUE, playableCodecs, preferredCodec)
                .listSelectableResolutions(streamInfo);
    }

    public int getManualResolution() {
        return manualResolution;
    }

    public SelectedStreams getCurrentStreams() {
        return currentStreams;
    }

    public StreamInfo getStreamInfo() {
        return streamInfo;
    }

    /** @return Resolución que se está reproduciendo o 0 si no hay vídeo */
    public int getCurrentResolution() {
        return currentStreams == null ? 0 : currentStreams.getVideoFormat().getResolution();
    }

    private SelectedStreams selectFor(int maxResolution) {
        return new BestBitrateFormatSelector(maxResolution, playableCodecs, preferredCodec).select(streamInfo);
    }
}
