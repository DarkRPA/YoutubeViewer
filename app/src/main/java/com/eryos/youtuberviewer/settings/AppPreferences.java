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

    public static final String KEY_HIDE_SHORTS = "hide_shorts";
    public static final String KEY_GAME_SOUNDS_ENABLED = "game_sounds_enabled";
    public static final String KEY_MINIGAME_CHOICE = "minigame_choice";
    public static final String KEY_OFFLINE_MODE_ENABLED = "offline_mode_enabled";
    public static final String KEY_OFFLINE_BACKGROUND_DOWNLOAD = "offline_background_download";
    public static final String KEY_CONNECTION_MODE = "connection_mode";
    public static final String KEY_PLAYBACK_METHOD = "playback_method";
    public static final String KEY_SHORTS_PRELOAD_COUNT = "shorts_preload_count";
    private static final int DEFAULT_SHORTS_PRELOAD_COUNT = 3;
    public static final String PLAYBACK_METHOD_YTDLP = "ytdlp";
    public static final String PLAYBACK_METHOD_FAST = "fast";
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
     * @return true si el usuario ha desactivado los Shorts por completo (ni pestaña ni recomendaciones)
     */
    public boolean areShortsHidden() {
        return preferences.getBoolean(KEY_HIDE_SHORTS, false);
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

    /**
     * @return true si los vídeos deben obtenerse por la vía rápida (Innertube directo, arranque casi inmediato)
     *         en lugar de con yt-dlp. yt-dlp sigue usándose como respaldo y para las descargas.
     */
    public boolean isFastPlaybackEnabled() {
        return PLAYBACK_METHOD_FAST.equals(preferences.getString(KEY_PLAYBACK_METHOD, PLAYBACK_METHOD_YTDLP));
    }

    /**
     * @return Cuántos Shorts siguientes se precargan para que el deslizamiento sea inmediato
     */
    public int getShortsPreloadCount() {
        String storedValue = preferences.getString(KEY_SHORTS_PRELOAD_COUNT, String.valueOf(DEFAULT_SHORTS_PRELOAD_COUNT));
        try {
            return Math.max(1, Integer.parseInt(storedValue));
        } catch (NumberFormatException invalidValue) {
            return DEFAULT_SHORTS_PRELOAD_COUNT;
        }
    }

    /**
     * @return Modo conexión lenta: "off", "auto" (según la velocidad de la red) o "always"
     */
    public String getConnectionMode() {
        return preferences.getString(KEY_CONNECTION_MODE, "auto");
    }

    /**
     * @return true si el minijuego debe reproducir efectos de sonido
     */
    /**
     * @return Minijuego elegido en Ajustes: "random" (al azar, por defecto) o el id de un juego del catálogo
     */
    public String getMinigameChoice() {
        return preferences.getString(KEY_MINIGAME_CHOICE, "random");
    }

    /**
     * @return true si el modo sin conexión está activado (desactivado por defecto)
     */
    public boolean isOfflineModeEnabled() {
        return preferences.getBoolean(KEY_OFFLINE_MODE_ENABLED, false);
    }

    /**
     * @return true si el modo sin conexión también descarga con la app cerrada (desactivado por defecto)
     */
    public boolean isOfflineBackgroundDownloadEnabled() {
        return preferences.getBoolean(KEY_OFFLINE_BACKGROUND_DOWNLOAD, false);
    }

    public boolean areGameSoundsEnabled() {
        return preferences.getBoolean(KEY_GAME_SOUNDS_ENABLED, true);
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
