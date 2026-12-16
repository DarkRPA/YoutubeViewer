package com.eryos.youtuberviewer.extractor;

/**
 * Subtítulo que el usuario puede elegir en el reproductor (siempre en formato WebVTT).
 */
public class SubtitleOption {

    public final String languageCode;
    public final String label;
    public final String vttUrl;
    /** true si los ha generado YouTube automáticamente (reconocimiento de voz o traducción). */
    public final boolean automatic;

    public SubtitleOption(String languageCode, String label, String vttUrl, boolean automatic) {
        this.languageCode = languageCode;
        this.label = label;
        this.vttUrl = vttUrl;
        this.automatic = automatic;
    }

    /** @return Idioma base sin región ("es-419" → "es") */
    public String getBaseLanguage() {
        int separator = languageCode.indexOf('-');
        return separator > 0 ? languageCode.substring(0, separator) : languageCode;
    }
}
