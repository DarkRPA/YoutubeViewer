package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * "Aleteo": un pájaro cae por la gravedad y cada toque le da un impulso hacia arriba. Hay que pasar por el hueco
 * de las columnas que llegan desde la derecha. Chocar con una columna o con el suelo termina la partida; el techo
 * solo frena. Cada columna superada suma un punto y la velocidad y el tamaño del hueco se ajustan con los puntos.
 */
public class FlapGame extends MiniGame {

    private static final float BIRD_X_FRACTION = 0.28f;
    private static final float BIRD_RADIUS_FRACTION = 0.05f;
    private static final float GRAVITY_FRACTION = 0.0000034f;
    private static final float FLAP_VELOCITY_FRACTION = 0.00108f;
    private static final float PIPE_WIDTH_FRACTION = 0.15f;
    private static final float INITIAL_GAP_FRACTION = 0.4f;
    private static final float MIN_GAP_FRACTION = 0.29f;
    private static final float PIPE_SPACING_FRACTION = 0.62f;
    private static final float BASE_SPEED_FRACTION = 0.00027f;
    private static final float MAX_SPEED_MULTIPLIER = 1.7f;

    /** Una pareja de columnas con un hueco entre ellas. */
    public static class Pipe {
        public float left;
        public float gapCenterY;
        public float gapHeight;
        public boolean passed;
    }

    private final List<Pipe> pipes = new ArrayList<>();
    private float birdY;
    private float birdVelocityY;
    private float unit;

    public FlapGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        unit = Math.min(width, height);
        pipes.clear();
        birdY = height * 0.45f;
        // Empieza con un aleteo para que no caiga nada más empezar
        birdVelocityY = -unit * FLAP_VELOCITY_FRACTION * 0.7f;
        float firstPipeLeft = width * 0.85f;
        while (firstPipeLeft < width * 2.5f) {
            pipes.add(createPipe(firstPipeLeft));
            firstPipeLeft += pipeSpacing();
        }
    }

    private float pipeSpacing() {
        return Math.max(unit * 0.55f, width * PIPE_SPACING_FRACTION);
    }

    private Pipe createPipe(float left) {
        Pipe pipe = new Pipe();
        pipe.left = left;
        pipe.gapHeight = height * Math.max(MIN_GAP_FRACTION, INITIAL_GAP_FRACTION - getScore() * 0.005f);
        float margin = height * 0.08f + pipe.gapHeight / 2;
        pipe.gapCenterY = randomBetween(margin, height - margin);
        return pipe;
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        birdVelocityY += unit * GRAVITY_FRACTION * deltaMillis;
        birdY += birdVelocityY * deltaMillis;
        float radius = getBirdRadius();
        if (birdY < radius) {
            birdY = radius;
            birdVelocityY = 0;
        }
        movePipes(deltaMillis);
        if (birdY + radius >= height || hitsPipe()) {
            registerHit();
            particles.burst(getBirdX(), birdY, GamePalette.GOLD, 18, unit * 0.0012f, unit * 0.012f);
            endGame();
        }
    }

    private void movePipes(long deltaMillis) {
        float speed = unit * BASE_SPEED_FRACTION * Math.min(MAX_SPEED_MULTIPLIER, 1f + getScore() * 0.025f);
        float pipeWidth = getPipeWidth();
        Iterator<Pipe> iterator = pipes.iterator();
        while (iterator.hasNext()) {
            Pipe pipe = iterator.next();
            pipe.left -= speed * deltaMillis;
            if (!pipe.passed && pipe.left + pipeWidth < getBirdX()) {
                pipe.passed = true;
                addScore(1);
                emit(GameEvent.POSITIVE);
            }
            if (pipe.left + pipeWidth < 0) iterator.remove();
        }
        Pipe last = pipes.get(pipes.size() - 1);
        if (last.left < width * 1.5f) pipes.add(createPipe(last.left + pipeSpacing()));
    }

    /** Choque del pájaro (círculo) con la columna de arriba o la de abajo de alguna pareja. */
    private boolean hitsPipe() {
        float radius = getBirdRadius() * 0.85f;
        float birdX = getBirdX();
        float pipeWidth = getPipeWidth();
        for (Pipe pipe : pipes) {
            float gapTop = pipe.gapCenterY - pipe.gapHeight / 2;
            float gapBottom = pipe.gapCenterY + pipe.gapHeight / 2;
            if (circleIntersectsRect(birdX, birdY, radius, pipe.left, 0, pipe.left + pipeWidth, gapTop)) return true;
            if (circleIntersectsRect(birdX, birdY, radius, pipe.left, gapBottom, pipe.left + pipeWidth, height)) return true;
        }
        return false;
    }

    /** @return true si el círculo toca el rectángulo (punto del rectángulo más cercano al centro). */
    static boolean circleIntersectsRect(float centerX, float centerY, float radius,
                                        float left, float top, float right, float bottom) {
        float closestX = Math.max(left, Math.min(centerX, right));
        float closestY = Math.max(top, Math.min(centerY, bottom));
        float dx = centerX - closestX;
        float dy = centerY - closestY;
        return dx * dx + dy * dy < radius * radius;
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        birdVelocityY = -unit * FLAP_VELOCITY_FRACTION;
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public List<Pipe> getPipes() {
        return pipes;
    }

    public float getBirdX() {
        return width * BIRD_X_FRACTION;
    }

    public float getBirdY() {
        return birdY;
    }

    public float getBirdVelocityY() {
        return birdVelocityY;
    }

    public float getBirdRadius() {
        return unit * BIRD_RADIUS_FRACTION;
    }

    public float getPipeWidth() {
        return unit * PIPE_WIDTH_FRACTION;
    }
}
