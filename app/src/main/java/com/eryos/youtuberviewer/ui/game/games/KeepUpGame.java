package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.Random;

/**
 * "Toques": hay que tocar la pelota para mantenerla en el aire. Cada toque la lanza hacia arriba y, según el
 * punto del toque, hacia un lado (tocar a la izquierda la manda a la derecha). Las paredes la hacen rebotar.
 * Si cae por debajo del área, se acaba. Cada toque suma un punto; la pelota encoge y pesa más con los puntos.
 */
public class KeepUpGame extends MiniGame {

    private static final float INITIAL_RADIUS_FRACTION = 0.085f;
    private static final float MIN_RADIUS_FRACTION = 0.055f;
    private static final float GRAVITY_FRACTION = 0.0000026f;
    private static final float MAX_GRAVITY_MULTIPLIER = 2f;
    private static final float TOUCH_TOLERANCE = 1.7f;
    private static final float KICK_HEIGHT_FRACTION = 0.5f;
    private static final float SIDE_KICK_FRACTION = 0.00042f;

    private float unit;
    private float ballX;
    private float ballY;
    private float velocityX;
    private float velocityY;
    private float rotationDegrees;

    public KeepUpGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        unit = Math.min(width, height);
        ballX = width / 2;
        ballY = height * 0.3f;
        velocityX = 0;
        velocityY = 0;
        rotationDegrees = 0;
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        float radius = getBallRadius();
        velocityY += getGravity() * deltaMillis;
        ballX += velocityX * deltaMillis;
        ballY += velocityY * deltaMillis;
        rotationDegrees += velocityX * deltaMillis * 2f;
        if (ballX < radius) {
            ballX = radius;
            velocityX = Math.abs(velocityX);
        } else if (ballX > width - radius) {
            ballX = width - radius;
            velocityX = -Math.abs(velocityX);
        }
        if (ballY < radius) {
            ballY = radius;
            velocityY = Math.abs(velocityY) * 0.5f;
        }
        if (ballY - radius > height) {
            registerHit();
            endGame();
        }
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        float radius = getBallRadius();
        float dx = ballX - x;
        float dy = ballY - y;
        if (dx * dx + dy * dy > radius * radius * TOUCH_TOLERANCE * TOUCH_TOLERANCE) return;
        velocityY = -(float) Math.sqrt(2 * getGravity() * height * KICK_HEIGHT_FRACTION);
        velocityX = (dx / radius) * unit * SIDE_KICK_FRACTION;
        addScore(1);
        emit(getScore() % 10 == 0 ? GameEvent.BONUS : GameEvent.POSITIVE);
        particles.burst(x, y, GamePalette.WHITE, 8, unit * 0.0008f, unit * 0.008f);
    }

    private float getGravity() {
        return unit * GRAVITY_FRACTION * Math.min(MAX_GRAVITY_MULTIPLIER, 1f + getScore() * 0.02f);
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public float getBallX() {
        return ballX;
    }

    public float getBallY() {
        return ballY;
    }

    public float getBallRadius() {
        return unit * Math.max(MIN_RADIUS_FRACTION, INITIAL_RADIUS_FRACTION - getScore() * 0.001f);
    }

    public float getRotationDegrees() {
        return rotationDegrees;
    }
}
