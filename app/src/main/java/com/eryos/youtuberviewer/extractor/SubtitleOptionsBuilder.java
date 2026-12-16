package com.eryos.youtuberviewer.extractor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Construye la lista de subtítulos que se ofrece al usuario a partir de la información del vídeo:
 * <ol>
 *     <li>Subtítulos manuales (los del idioma del dispositivo primero).</li>
 *     <li>Automáticos solo en el idioma original del vídeo y en el del dispositivo: YouTube ofrece traducciones
 *     automáticas a más de cien idiomas y listarlas todas haría el menú inutilizable.</li>
 * </ol>
 * Solo se usan ficheros WebVTT, el formato que entiende el reproductor.
 */
public final class SubtitleOptionsBuilder {

    private static final String VTT_EXTENSION = "vtt";
    private static final String ORIGINAL_SUFFIX = "-orig";
    private static final int SMALL_AUTOMATIC_LIST = 3;

    private SubtitleOptionsBuilder() {
    }

    /**
     * @param streamInfo Información del vídeo (de yt-dlp o de la vía rápida)
     * @param deviceLanguage Idioma del dispositivo ("es")
     * @return Opciones ordenadas
     */
    public static List<SubtitleOption> build(StreamInfo streamInfo, String deviceLanguage) {
        List<SubtitleOption> manual = new ArrayList<>();
        List<SubtitleOption> automatic = new ArrayList<>();
        String language = deviceLanguage.toLowerCase(Locale.ROOT);

        if (streamInfo.subtitles != null) {
            for (Map.Entry<String, List<SubtitleTrack>> entry : streamInfo.subtitles.entrySet()) {
                SubtitleOption option = toOption(entry.getKey(), entry.getValue(), false);
                if (option == null) continue;
                if (option.getBaseLanguage().equalsIgnoreCase(language)) manual.add(0, option); else manual.add(option);
            }
        }
        if (streamInfo.automaticCaptions != null) {
            boolean smallList = streamInfo.automaticCaptions.size() <= SMALL_AUTOMATIC_LIST;
            for (Map.Entry<String, List<SubtitleTrack>> entry : streamInfo.automaticCaptions.entrySet()) {
                String key = entry.getKey();
                boolean original = key.endsWith(ORIGINAL_SUFFIX);
                boolean deviceLanguageTrack = baseLanguage(key).equalsIgnoreCase(language);
                if (!smallList && !original && !deviceLanguageTrack) continue;
                SubtitleOption option = toOption(original ? key.substring(0, key.length() - ORIGINAL_SUFFIX.length()) : key,
                        entry.getValue(), true);
                if (option != null) automatic.add(option);
            }
        }
        List<SubtitleOption> options = new ArrayList<>(manual);
        options.addAll(automatic);
        return options;
    }

    private static SubtitleOption toOption(String languageCode, List<SubtitleTrack> tracks, boolean automatic) {
        if (tracks == null) return null;
        for (SubtitleTrack track : tracks) {
            if (!VTT_EXTENSION.equals(track.ext) || track.url == null) continue;
            String label = track.name == null ? languageCode : track.name;
            return new SubtitleOption(languageCode, label, track.url, automatic);
        }
        return null;
    }

    private static String baseLanguage(String languageCode) {
        int separator = languageCode.indexOf('-');
        return separator > 0 ? languageCode.substring(0, separator) : languageCode;
    }
}
