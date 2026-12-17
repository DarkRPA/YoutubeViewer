package com.eryos.youtuberviewer.ui.game;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.ui.game.core.GameEvent;

/**
 * Efectos de sonido del minijuego (generados con {@code tools/generate_game_sounds.py}).
 * Usa el volumen multimedia y se puede desactivar en Ajustes.
 */
public class GameSoundPlayer {

    private static final int MAX_SIMULTANEOUS_SOUNDS = 6;

    private final SoundPool soundPool;
    private final AppPreferences preferences;
    private final int popSound;
    private final int bonusSound;
    private final int badSound;
    private final int glitchSound;
    private final int lifeSound;
    private final int loseSound;
    private final int gameOverSound;

    public GameSoundPlayer(Context context) {
        preferences = new AppPreferences(context);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder().setMaxStreams(MAX_SIMULTANEOUS_SOUNDS).setAudioAttributes(attributes).build();
        popSound = soundPool.load(context, R.raw.game_pop, 1);
        bonusSound = soundPool.load(context, R.raw.game_bonus, 1);
        badSound = soundPool.load(context, R.raw.game_bad, 1);
        glitchSound = soundPool.load(context, R.raw.game_glitch, 1);
        lifeSound = soundPool.load(context, R.raw.game_life, 1);
        loseSound = soundPool.load(context, R.raw.game_lose, 1);
        gameOverSound = soundPool.load(context, R.raw.game_over, 1);
    }

    /**
     * Reproduce el sonido correspondiente a un suceso del juego.
     * @param event Suceso
     * @param comboMultiplier Combo actual: el "pop" suena más agudo cuanto mayor es
     */
    public void play(GameEvent event, int comboMultiplier) {
        if (!preferences.areGameSoundsEnabled()) return;
        if (event == GameEvent.POSITIVE || event == GameEvent.TONE) {
            float pitch = Math.min(2f, 1f + (comboMultiplier - 1) * 0.12f);
            soundPool.play(popSound, 0.8f, 0.8f, 1, 0, pitch);
        } else if (event == GameEvent.BONUS) {
            soundPool.play(bonusSound, 0.9f, 0.9f, 1, 0, 1f);
        } else if (event == GameEvent.NEGATIVE) {
            soundPool.play(badSound, 0.9f, 0.9f, 2, 0, 1f);
        } else if (event == GameEvent.SPECIAL) {
            soundPool.play(glitchSound, 0.9f, 0.9f, 2, 0, 1f);
        } else if (event == GameEvent.LIFE_GAINED) {
            soundPool.play(lifeSound, 0.9f, 0.9f, 1, 0, 1f);
        } else if (event == GameEvent.GAME_OVER) {
            soundPool.play(loseSound, 0.8f, 0.8f, 3, 0, 1f);
            soundPool.play(gameOverSound, 0.9f, 0.9f, 3, 0, 1f);
        }
    }

    /** Libera los recursos de audio. */
    public void release() {
        soundPool.release();
    }
}
