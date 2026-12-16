package com.eryos.youtuberviewer.settings;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.eryos.youtuberviewer.extractor.VideoCodecFamily;

import java.util.HashSet;
import java.util.Set;

/**
 * Acceso tipado a los ajustes de la aplicación. Las claves coinciden con {@code res/xml/preferences.xml}.
 */
public class AppPreferences {

    public static final String KEY_NATIVE_PLAYER_ENABLED = "native_player_enabled";
    public static final String KEY_MAX_VIDEO_HEIGHT = "max_video_height";
    public static final String KEY_PREFERRED_CODEC = "preferred_codec";
    public static final String KEY_SHARE_SESSION_WITH_YTDLP = "share_session_with_ytdlp";
    public static final String KEY_SPONSORBLOCK_ENABLED = "sponsorblock_enabled";
    public static final String KEY_SPONSORBLOCK_CATEGORIES = "sponsorblock_categories";
    public static final String KEY_ADBLOCK_MANIFEST_URL = "adblock_manifest_url";
    public static final String KEY_YTDLP_UPDATE_CHANNEL = "ytdlp_update_channel";

    public static final String DEFAULT_ADBLOCK_MANIFEST_URL =
            "https://raw.githubusercontent.com/CAMBIAR_USUARIO/youtuberviewer-adblock-rules/main/manifest.json";
    public static final String CODEC_AUTOMATIC = "auto";
    public static final String UPDATE_CHANNEL_STABLE = "stable";
    public static final String UPDATE_CHANNEL_NIGHTLY = "nightly";

    private static final int DEFAULT_MAX_VIDEO_HEIGHT = 1080;

    private final SharedPreferences preferences;

    public AppPreferences(Context context) {
        this.preferences = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    }

    /**
     * @return true si los vídeos deben abrirse en el reproductor nativo en lugar del WebView
     */
    public boolean isNativePlayerEnabled() {
        return preferences.getBoolean(KEY_NATIVE_PLAYER_ENABLED, true);
    }

    /**
     * @return Altura máxima de vídeo (por defecto 1080)
     */
    public int getMaxVideoHeight() {
        String storedValue = preferences.getString(KEY_MAX_VIDEO_HEIGHT, String.valueOf(DEFAULT_MAX_VIDEO_HEIGHT));
        try {
            return Integer.parseInt(storedValue);
        } catch (NumberFormatException invalidValue) {
            return DEFAULT_MAX_VIDEO_HEIGHT;
        }
    }

    /**
     * @return Códec preferido o null si la elección es automática
     */
    public VideoCodecFamily getPreferredCodec() {
        String storedValue = preferences.getString(KEY_PREFERRED_CODEC, CODEC_AUTOMATIC);
        if (CODEC_AUTOMATIC.equals(storedValue)) return null;
        try {
            return VideoCodecFamily.valueOf(storedValue);
        } catch (IllegalArgumentException invalidValue) {
            return null;
        }
    }

    /**
     * @return true si se deben pasar las cookies de la sesión de YouTube a yt-dlp
     *         (necesario para vídeos con restricción de edad, de miembros o formatos Premium)
     */
    public boolean isSessionSharedWithYtDlp() {
        return preferences.getBoolean(KEY_SHARE_SESSION_WITH_YTDLP, true);
    }

    public boolean isSponsorBlockEnabled() {
        return preferences.getBoolean(KEY_SPONSORBLOCK_ENABLED, true);
    }

    /**
     * @return Categorías de SponsorBlock que se saltan automáticamente
     */
    public Set<String> getSponsorBlockCategories() {
        Set<String> defaults = new HashSet<>();
        defaults.add("sponsor");
        defaults.add("selfpromo");
        defaults.add("interaction");
        return preferences.getStringSet(KEY_SPONSORBLOCK_CATEGORIES, defaults);
    }

    public String getAdBlockManifestUrl() {
        String storedValue = preferences.getString(KEY_ADBLOCK_MANIFEST_URL, DEFAULT_ADBLOCK_MANIFEST_URL);
        return storedValue == null || storedValue.trim().isEmpty() ? DEFAULT_ADBLOCK_MANIFEST_URL : storedValue.trim();
    }

    /**
     * @return Canal de actualización de yt-dlp: stable o nightly
     */
    public String getYtDlpUpdateChannel() {
        return preferences.getString(KEY_YTDLP_UPDATE_CHANNEL, UPDATE_CHANNEL_STABLE);
    }
}
