package com.eryos.youtuberviewer.ui.game.core;

import java.util.Random;

/**
 * Minijuego contra reloj: la partida termina cuando se acaba el tiempo. Los fallos pueden restar tiempo.
 */
public abstract class TimedMiniGame extends MiniGame {

    private final long totalMillis;
    private long remainingMillis;

    protected TimedMiniGame(Random random, long totalMillis) {
        super(random);
        this.totalMillis = totalMillis;
    }

    @Override
    protected final void onStart() {
        remainingMillis = totalMillis;
        onTimedStart();
    }

    @Override
    protected final void onUpdate(long deltaMillis) {
        remainingMillis -= deltaMillis;
        if (remainingMillis <= 0) {
            remainingMillis = 0;
            endGame();
            return;
        }
        onTimedUpdate(deltaMillis);
    }

    /** Prepara la partida (el reloj ya está a cero). */
    protected abstract void onTimedStart();

    /** Avanza la partida mientras queda tiempo. */
    protected void onTimedUpdate(long deltaMillis) {
    }

    /** Resta tiempo como penalización (termina la partida si se agota). */
    protected void penalize(long millis) {
        remainingMillis -= millis;
        if (remainingMillis <= 0) {
            remainingMillis = 0;
            endGame();
        }
    }

    @Override
    public long getRemainingMillis() {
        return remainingMillis;
    }

    @Override
    public long getTotalMillis() {
        return totalMillis;
    }
}
