package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * "Zigzag": la bola sube sola en diagonal por un camino en zigzag; cada toque cambia su dirección
 * (izquierda/derecha). Salirse del camino termina la partida. Cada esquina superada suma un punto y algunas
 * tramos tienen una gema que vale dos más. La velocidad aumenta con los puntos.
 *
 * Coordenadas "de mundo": {@code x} como en pantalla y {@code y} = distancia recorrida hacia arriba. La bola se
 * dibuja siempre a la misma altura de pantalla y el camino se desplaza.
 */
public class ZigzagGame extends MiniGame {

    private static final float PATH_HALF_WIDTH_FRACTION = 0.065f;
    private static final float MIN_SEGMENT_FRACTION = 0.1f;
    private static final float MAX_SEGMENT_FRACTION = 0.42f;
    private static final float BASE_SPEED_FRACTION = 0.0003f;
    private static final float MAX_SPEED_MULTIPLIER = 2.3f;
    private static final float GEM_PROBABILITY = 0.3f;
    private static final float BALL_SCREEN_Y_FRACTION = 0.72f;

    /** Esquina del camino; {@code hasGem} indica que el tramo que empieza aquí tiene una gema en su mitad. */
    public static class Vertex {
        public final float x;
        public final float y;
        public boolean hasGem;

        Vertex(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }

    private final List<Vertex> vertices = new ArrayList<>();
    private float unit;
    private float ballX;
    private float ballY;
    private int direction;
    private int passedVertexIndex;

    public ZigzagGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        unit = Math.min(width, height);
        vertices.clear();
        vertices.add(new Vertex(width / 2, 0));
        extendPath();
        ballX = width / 2;
        ballY = 0;
        direction = vertices.get(1).x > vertices.get(0).x ? 1 : -1;
        passedVertexIndex = 0;
    }

    /**
     * Genera tramos hasta cubrir más de una pantalla y media por encima de la bola. Los tramos alternan dirección,
     * así que cada uno se aleja de la pared a la que se acercaba el anterior y siempre hay sitio.
     */
    private void extendPath() {
        float margin = getPathHalfWidth() * 1.5f;
        while (vertices.get(vertices.size() - 1).y < ballY + height * 1.5f) {
            Vertex last = vertices.get(vertices.size() - 1);
            int segmentDirection = getNextSegmentDirection();
            float room = segmentDirection > 0 ? width - margin - last.x : last.x - margin;
            float length = Math.min(randomBetween(unit * MIN_SEGMENT_FRACTION, unit * MAX_SEGMENT_FRACTION), room);
            length = Math.max(length, unit * MIN_SEGMENT_FRACTION * 0.5f);
            last.hasGem = vertices.size() > 2 && random.nextFloat() < GEM_PROBABILITY;
            vertices.add(new Vertex(last.x + segmentDirection * length, last.y + length));
        }
    }

    /** @return +1 (derecha) o -1 (izquierda): al azar el primero y después, el contrario del anterior */
    private int getNextSegmentDirection() {
        int count = vertices.size();
        if (count == 1) return random.nextBoolean() ? 1 : -1;
        return vertices.get(count - 1).x > vertices.get(count - 2).x ? -1 : 1;
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        float speed = unit * BASE_SPEED_FRACTION * Math.min(MAX_SPEED_MULTIPLIER, 1f + getScore() * 0.02f);
        ballY += speed * deltaMillis;
        ballX += direction * speed * deltaMillis;
        countPassedVertices();
        collectGem();
        if (!isOnPath()) {
            registerHit();
            particles.burst(ballX, height * BALL_SCREEN_Y_FRACTION, GamePalette.CYAN, 16, unit * 0.001f, unit * 0.01f);
            endGame();
            return;
        }
        extendPath();
    }

    private void countPassedVertices() {
        while (passedVertexIndex + 1 < vertices.size() && vertices.get(passedVertexIndex + 1).y <= ballY) {
            passedVertexIndex++;
            addScore(1);
            emit(GameEvent.POSITIVE);
        }
    }

    private void collectGem() {
        Vertex start = vertices.get(passedVertexIndex);
        if (!start.hasGem || passedVertexIndex + 1 >= vertices.size()) return;
        Vertex end = vertices.get(passedVertexIndex + 1);
        float gemX = (start.x + end.x) / 2;
        float gemY = (start.y + end.y) / 2;
        float dx = gemX - ballX;
        float dy = gemY - ballY;
        if (dx * dx + dy * dy > getPathHalfWidth() * getPathHalfWidth()) return;
        start.hasGem = false;
        addScore(2);
        emit(GameEvent.BONUS);
        particles.burst(ballX, height * BALL_SCREEN_Y_FRACTION, GamePalette.GOLD, 12, unit * 0.001f, unit * 0.009f);
    }

    /** @return true si la bola está dentro del tramo del camino a su altura */
    private boolean isOnPath() {
        float pathX = getPathXAt(ballY);
        return Math.abs(ballX - pathX) <= getPathHalfWidth();
    }

    /** @return Coordenada x del eje del camino a esa altura de mundo */
    public float getPathXAt(float worldY) {
        for (int index = 0; index + 1 < vertices.size(); index++) {
            Vertex start = vertices.get(index);
            Vertex end = vertices.get(index + 1);
            if (worldY >= start.y && worldY <= end.y) {
                float sign = end.x > start.x ? 1 : -1;
                return start.x + sign * (worldY - start.y);
            }
        }
        return vertices.get(vertices.size() - 1).x;
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        direction = -direction;
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public List<Vertex> getVertices() {
        return vertices;
    }

    public float getBallX() {
        return ballX;
    }

    public float getBallY() {
        return ballY;
    }

    public int getDirection() {
        return direction;
    }

    public float getPathHalfWidth() {
        return unit * PATH_HALF_WIDTH_FRACTION;
    }

    public float getBallRadius() {
        return getPathHalfWidth() * 0.45f;
    }

    /** @return Coordenada de pantalla que corresponde a esa altura de mundo */
    public float toScreenY(float worldY) {
        return height * BALL_SCREEN_Y_FRACTION - (worldY - ballY);
    }
}
