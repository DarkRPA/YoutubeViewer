package com.eryos.youtuberviewer.updates;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Guarda el resultado y la fecha de la última comprobación de actualizaciones para mostrarlo en Ajustes.
 */
public class UpdateStatusStore {

    private static final String PREFERENCES_NAME = "update_status";
    private static final String KEY_YTDLP_RESULT = "ytdlp_result";
    private static final String KEY_YTDLP_VERSION = "ytdlp_version";
    private static final String KEY_YTDLP_CHECKED_AT = "ytdlp_checked_at";
    private static final String KEY_ADBLOCK_RESULT = "adblock_result";
    private static final String KEY_ADBLOCK_CHECKED_AT = "adblock_checked_at";

    private final SharedPreferences preferences;

    public UpdateStatusStore(Context context) {
        this.preferences = context.getApplicationContext().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    public void recordYtDlpCheck(String result, String version) {
        preferences.edit()
                .putString(KEY_YTDLP_RESULT, result)
                .putString(KEY_YTDLP_VERSION, version)
                .putLong(KEY_YTDLP_CHECKED_AT, System.currentTimeMillis())
                .apply();
    }

    public void recordAdBlockCheck(String result) {
        preferences.edit()
                .putString(KEY_ADBLOCK_RESULT, result)
                .putLong(KEY_ADBLOCK_CHECKED_AT, System.currentTimeMillis())
                .apply();
    }

    public String getYtDlpResult() {
        return preferences.getString(KEY_YTDLP_RESULT, null);
    }

    public String getYtDlpVersion() {
        return preferences.getString(KEY_YTDLP_VERSION, null);
    }

    /**
     * @return Momento de la última comprobación en milisegundos, 0 si nunca
     */
    public long getYtDlpCheckedAt() {
        return preferences.getLong(KEY_YTDLP_CHECKED_AT, 0);
    }

    public String getAdBlockResult() {
        return preferences.getString(KEY_ADBLOCK_RESULT, null);
    }

    /**
     * @return Momento de la última comprobación en milisegundos, 0 si nunca
     */
    public long getAdBlockCheckedAt() {
        return preferences.getLong(KEY_ADBLOCK_CHECKED_AT, 0);
    }
}
