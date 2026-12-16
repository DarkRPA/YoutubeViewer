package com.eryos.youtuberviewer.player;

import android.content.Context;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.LoadControl;

/**
 * Crea los reproductores de la app con el búfer adecuado a la conexión.
 * En conexión lenta se acumula mucho más antes de reanudar tras un corte, para cortar menos veces.
 */
@OptIn(markerClass = UnstableApi.class)
public final class PlayerFactory {

    private static final int SLOW_MIN_BUFFER_MILLIS = 30_000;
    private static final int SLOW_MAX_BUFFER_MILLIS = 120_000;
    private static final int SLOW_BUFFER_FOR_PLAYBACK_MILLIS = 2_500;
    private static final int SLOW_BUFFER_AFTER_REBUFFER_MILLIS = 10_000;

    private PlayerFactory() {
    }

    /**
     * @param context Contexto
     * @param slowConnection true para usar el búfer de conexión lenta
     * @return Reproductor nuevo
     */
    public static ExoPlayer create(Context context, boolean slowConnection) {
        return new ExoPlayer.Builder(context).setLoadControl(createLoadControl(slowConnection)).build();
    }

    /**
     * @param slowConnection true para el búfer de conexión lenta
     * @return Control de carga (cuánto se acumula antes de reproducir y tras un corte)
     */
    public static LoadControl createLoadControl(boolean slowConnection) {
        if (!slowConnection) return new DefaultLoadControl();
        return new DefaultLoadControl.Builder()
                .setBufferDurationsMs(SLOW_MIN_BUFFER_MILLIS, SLOW_MAX_BUFFER_MILLIS,
                        SLOW_BUFFER_FOR_PLAYBACK_MILLIS, SLOW_BUFFER_AFTER_REBUFFER_MILLIS)
                .build();
    }
}
