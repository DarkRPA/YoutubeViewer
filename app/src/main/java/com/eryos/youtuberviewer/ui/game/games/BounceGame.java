package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.Random;

/**
 * "Rebote": la pelota bota sola sobre el suelo y el jugador la mueve en horizontal arrastrando el dedo.
 * Botar dentro de la línea roja encadena puntos (1, 2, 3…) y hace que la siguiente vez bote más alto; botar
 * fuera rompe la cadena. Tres botes seguidos fuera de la línea terminan la partida. La pelota pesa más (cae más
 * rápido) y la línea se estrecha conforme se suman puntos.
 */
public class BounceGame extends MiniGame {

    public static final int MAX_MISSES = 3;
    private static final float BALL_RADIUS_FRACTION = 0.045f;
    private static final float FLOOR_MARGIN_FRACTION = 0.1f;
    private static final float GRAVITY_FRACTION = 0.0000030f;
    private static final float MAX_GRAVITY_MULTIPLIER = 2.2f;
    private static final float FOLLOW_RATE_PER_MILLIS = 0.014f;
    private static final float MIN_TARGET_WIDTH_FRACTION = 0.12f;
    private static final float INITIAL_TARGET_WIDTH_FRACTION = 0.26f;

    private float unit;
    private float ballX;
    private float ballY;
    private float ballVelocityY;
    private float targetX;
    private float lineCenterX;
    private int chain;
    private int consecutiveMisses;
    private long lastLandingAtMillis = -10_000;
    private boolean lastLandingWasHit;

    public BounceGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        unit = Math.min(width, height);
        ballX = width / 2;
        targetX = ballX;
        ballY = height * 0.25f;
        ballVelocityY = 0;
        chain = 0;
        consecutiveMisses = 0;
        lastLandingAtMillis = -10_000;
        lineCenterX = chooseLineCenter();
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        float radius = getBallRadius();
        ballX += (targetX - ballX) * Math.min(1f, deltaMillis * FOLLOW_RATE_PER_MILLIS);
        ballX = Math.max(radius, Math.min(width - radius, ballX));
        ballVelocityY += getGravity() * deltaMillis;
        ballY += ballVelocityY * deltaMillis;
        if (ballVelocityY > 0 && ballY + radius >= getFloorY()) land();
    }

    /**
     * La pelota toca el suelo: dentro de la línea suma la cadena y la mueve de sitio; fuera la rompe.
     */
    private void land() {
        float radius = getBallRadius();
        ballY = getFloorY() - radius;
        lastLandingAtMillis = elapsedMillis;
        boolean insideLine = Math.abs(ballX - lineCenterX) <= getLineWidth() / 2 + radius * 0.4f;
        lastLandingWasHit = insideLine;
        float apexHeight;
        if (insideLine) {
            chain++;
            consecutiveMisses = 0;
            addScore(chain);
            emit(chain >= 5 ? GameEvent.BONUS : GameEvent.POSITIVE);
            particles.burst(ballX, getFloorY(), GamePalette.RED, 12, unit * 0.001f, unit * 0.01f);
            apexHeight = height * Math.min(0.8f, 0.5f + chain * 0.04f);
            lineCenterX = chooseLineCenter();
        } else {
            chain = 0;
            consecutiveMisses++;
            registerHit();
            apexHeight = height * 0.45f;
            if (consecutiveMisses >= MAX_MISSES) {
                endGame();
                return;
            }
        }
        ballVelocityY = -(float) Math.sqrt(2 * getGravity() * apexHeight);
    }

    /** Nuevo sitio para la línea, separado de la pelota para que haya que moverla. */
    private float chooseLineCenter() {
        float halfWidth = getLineWidth() / 2;
        float candidate = randomBetween(halfWidth, width - halfWidth);
        for (int attempt = 0; attempt < 6 && Math.abs(candidate - ballX) < unit * 0.25f; attempt++) {
            candidate = randomBetween(halfWidth, width - halfWidth);
        }
        return candidate;
    }

    @Override
    public void onPointerDown(float x, float y) {
        targetX = x;
    }

    @Override
    public void onPointerMove(float x, float y) {
        targetX = x;
    }

    private float getGravity() {
        return unit * GRAVITY_FRACTION * Math.min(MAX_GRAVITY_MULTIPLIER, 1f + getScore() * 0.012f);
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public float getBallX() {
        return ballX;
    }

    public float getBallY() {
        return ballY;
    }

    public float getBallRadius() {
        return unit * BALL_RADIUS_FRACTION;
    }

    public float getFloorY() {
        return height - Math.max(unit * FLOOR_MARGIN_FRACTION, height * 0.06f);
    }

    public float getLineCenterX() {
        return lineCenterX;
    }

    public float getLineWidth() {
        return unit * Math.max(MIN_TARGET_WIDTH_FRACTION, INITIAL_TARGET_WIDTH_FRACTION - getScore() * 0.004f);
    }

    public int getChain() {
        return chain;
    }

    /** @return Milisegundos desde el último bote (para el destello de la línea) */
    public long getMillisSinceLanding() {
        return elapsedMillis - lastLandingAtMillis;
    }

    public boolean wasLastLandingHit() {
        return lastLandingWasHit;
    }

    @Override
    public int getLives() {
        return MAX_MISSES - consecutiveMisses;
    }

    @Override
    public int getMaxLives() {
        return MAX_MISSES;
    }

    @Override
    public int getComboLevel() {
        return Math.max(1, chain);
    }

    /** Coloca la pelota y la línea en posiciones concretas (para los tests). */
    void placeForTest(float newBallX, float newLineCenterX) {
        ballX = newBallX;
        targetX = newBallX;
        lineCenterX = newLineCenterX;
    }
}
