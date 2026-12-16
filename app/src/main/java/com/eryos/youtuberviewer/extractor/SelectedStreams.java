package com.eryos.youtuberviewer.extractor;

/**
 * Pareja de streams elegida para reproducir: vídeo (puede incluir audio si es un formato combinado)
 * y, opcionalmente, un stream de audio separado.
 */
public class SelectedStreams {

    private final StreamFormat videoFormat;
    private final StreamFormat audioFormat;
    private boolean fromFastPath;

    /**
     * @param videoFormat Formato de vídeo
     * @param audioFormat Formato de audio separado o null si el vídeo ya incluye audio
     */
    public SelectedStreams(StreamFormat videoFormat, StreamFormat audioFormat) {
        this.videoFormat = videoFormat;
        this.audioFormat = audioFormat;
    }

    public StreamFormat getVideoFormat() {
        return videoFormat;
    }

    public StreamFormat getAudioFormat() {
        return audioFormat;
    }

    /**
     * @return true si el audio viene en un stream independiente que hay que mezclar
     */
    public boolean hasSeparateAudio() {
        return audioFormat != null;
    }

    /**
     * @return true si el vídeo es una lista HLS (directos): se reproduce con HlsMediaSource
     */
    public boolean isHls() {
        return videoFormat.isHls();
    }

    /**
     * @return true si los streams vienen de la vía rápida: deben descargarse con el mismo cliente (IPv4)
     *         con el que se pidieron
     */
    public boolean isFromFastPath() {
        return fromFastPath;
    }

    void setFromFastPath(boolean fromFastPath) {
        this.fromFastPath = fromFastPath;
    }

    /**
     * @return Descripción legible para la superposición de depuración del reproductor
     */
    public String describe() {
        String description = "Vídeo: " + videoFormat;
        if (audioFormat != null) {
            description += "\nAudio: " + audioFormat.formatId + " " + audioFormat.acodec + " "
                    + Math.round(audioFormat.abr == null ? 0 : audioFormat.abr) + "kbps";
        }
        return description;
    }
}
