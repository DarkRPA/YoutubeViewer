package com.eryos.youtuberviewer.player;

import android.content.Context;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;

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
        ExoPlayer.Builder builder = new ExoPlayer.Builder(context);
        if (slowConnection) {
            builder.setLoadControl(new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(SLOW_MIN_BUFFER_MILLIS, SLOW_MAX_BUFFER_MILLIS,
                            SLOW_BUFFER_FOR_PLAYBACK_MILLIS, SLOW_BUFFER_AFTER_REBUFFER_MILLIS)
                    .build());
        }
        return builder.build();
    }
}
