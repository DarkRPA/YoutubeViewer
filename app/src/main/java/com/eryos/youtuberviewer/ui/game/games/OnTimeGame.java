package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.Random;

/**
 * "Al centro": una aguja recorre un medidor de lado a lado y hay que tocar cuando esté dentro de la zona marcada.
 * Acertar suma un punto (dos si es en el centro de la zona: "¡Perfecto!"), mueve la zona, la estrecha y acelera la
 * aguja. Fallar quita una de las tres vidas.
 *
 * La posición de la aguja y de la zona va de 0 (izquierda) a 1 (derecha).
 */
public class OnTimeGame extends MiniGame {

    public static final int MAX_LIVES = 3;
    private static final float BASE_SPEED_PER_MILLIS = 0.00065f;
    private static final float MAX_SPEED_MULTIPLIER = 3f;
    private static final float INITIAL_ZONE_WIDTH = 0.24f;
    private static final float MIN_ZONE_WIDTH = 0.06f;
    private static final float PERFECT_FRACTION_OF_ZONE = 0.2f;
    /** Veces que la aguja puede cruzar la zona sin que se toque antes de perder una vida. */
    public static final int MAX_IGNORED_PASSES = 3;

    private float needlePosition;
    private int needleDirection;
    private float zoneCenter;
    private int lives;
    private int hits;
    private long lastTapAtMillis = -10_000;
    private boolean lastTapHit;
    private boolean lastTapPerfect;
    private boolean needleInsideZone;
    private int ignoredPasses;

    public OnTimeGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        needlePosition = 0;
        needleDirection = 1;
        lives = MAX_LIVES;
        hits = 0;
        lastTapAtMillis = -10_000;
        zoneCenter = chooseZoneCenter();
        needleInsideZone = false;
        ignoredPasses = 0;
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        float speed = BASE_SPEED_PER_MILLIS * Math.min(MAX_SPEED_MULTIPLIER, 1f + hits * 0.06f);
        needlePosition += needleDirection * speed * deltaMillis;
        if (needlePosition >= 1f) {
            needlePosition = 1f;
            needleDirection = -1;
        } else if (needlePosition <= 0f) {
            needlePosition = 0f;
            needleDirection = 1;
        }
        countIgnoredPass();
    }

    /** Cuenta las veces que la aguja sale de la zona sin que se haya tocado; demasiadas cuestan una vida. */
    private void countIgnoredPass() {
        boolean inside = Math.abs(needlePosition - zoneCenter) <= getZoneWidth() / 2;
        if (needleInsideZone && !inside) {
            ignoredPasses++;
            if (ignoredPasses >= MAX_IGNORED_PASSES) {
                ignoredPasses = 0;
                lastTapAtMillis = elapsedMillis;
                lastTapHit = false;
                loseLife();
                if (!isOver()) zoneCenter = chooseZoneCenter();
                inside = false;
            }
        }
        needleInsideZone = inside;
    }

    private void loseLife() {
        lives--;
        registerHit();
        if (lives <= 0) endGame();
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        lastTapAtMillis = elapsedMillis;
        float distance = Math.abs(needlePosition - zoneCenter);
        float halfZone = getZoneWidth() / 2;
        lastTapHit = distance <= halfZone;
        lastTapPerfect = distance <= halfZone * PERFECT_FRACTION_OF_ZONE;
        if (lastTapHit) {
            hits++;
            addScore(lastTapPerfect ? 2 : 1);
            emit(lastTapPerfect ? GameEvent.BONUS : GameEvent.POSITIVE);
            particles.burst(width / 2, height * 0.6f, lastTapPerfect ? GamePalette.GOLD : GamePalette.GREEN, 12,
                    Math.min(width, height) * 0.001f, Math.min(width, height) * 0.01f);
            zoneCenter = chooseZoneCenter();
            ignoredPasses = 0;
            needleInsideZone = false;
        } else {
            loseLife();
        }
    }

    /** Nueva zona lejos de la aguja para que haya que esperar a que llegue. */
    private float chooseZoneCenter() {
        float halfZone = getZoneWidth() / 2;
        float candidate = randomBetween(halfZone, 1f - halfZone);
        for (int attempt = 0; attempt < 8 && Math.abs(candidate - needlePosition) < 0.3f; attempt++) {
            candidate = randomBetween(halfZone, 1f - halfZone);
        }
        return candidate;
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public float getNeedlePosition() {
        return needlePosition;
    }

    public float getZoneCenter() {
        return zoneCenter;
    }

    public float getZoneWidth() {
        return Math.max(MIN_ZONE_WIDTH, INITIAL_ZONE_WIDTH - hits * 0.012f);
    }

    public long getMillisSinceTap() {
        return elapsedMillis - lastTapAtMillis;
    }

    public boolean wasLastTapHit() {
        return lastTapHit;
    }

    public boolean wasLastTapPerfect() {
        return lastTapPerfect;
    }

    @Override
    public int getLives() {
        return lives;
    }

    @Override
    public int getMaxLives() {
        return MAX_LIVES;
    }

    /** Coloca la aguja (para los tests). */
    void setNeedleForTest(float position) {
        needlePosition = position;
    }
}
