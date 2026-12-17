package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.TimedMiniGame;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * "Cortes": desde abajo se lanzan cubos de colores y cubos negros. Deslizando el dedo se cortan todos los que toca
 * el trazo. Cada cubo de color suma un punto (cortar varios en el mismo trazo suma puntos extra); cortar uno negro
 * quita una vida. La partida dura un minuto o hasta perder las tres vidas. Los cubos que caen sin cortar no
 * penalizan. Con el tiempo salen más cubos y más negros.
 */
public class SlicerGame extends TimedMiniGame {

    public static final int MAX_LIVES = 3;
    private static final long DURATION_MILLIS = 60_000;
    private static final float CUBE_SIZE_FRACTION = 0.12f;
    private static final float GRAVITY_FRACTION = 0.0000021f;
    private static final long TRAIL_MILLIS = 160;
    private static final int[] CUBE_COLORS = {
            GamePalette.PURPLE, GamePalette.PINK, GamePalette.CYAN, GamePalette.GOLD, GamePalette.GREEN, GamePalette.ORANGE
    };

    /** Un cubo en vuelo. */
    public static class Cube {
        public float x;
        public float y;
        public float velocityX;
        public float velocityY;
        public float size;
        public float rotationDegrees;
        public float spinPerMillis;
        public boolean isBlack;
        public int color;
    }

    /** Una mitad de un cubo cortado, que sale despedida. */
    public static class CubeHalf {
        public float x;
        public float y;
        public float velocityX;
        public float velocityY;
        public float size;
        public float rotationDegrees;
        public float spinPerMillis;
        public int color;
        public boolean isLeftHalf;
    }

    /** Punto del rastro del dedo. */
    public static class TrailPoint {
        public final float x;
        public final float y;
        public final long createdAtMillis;

        TrailPoint(float x, float y, long createdAtMillis) {
            this.x = x;
            this.y = y;
            this.createdAtMillis = createdAtMillis;
        }
    }

    private final List<Cube> cubes = new ArrayList<>();
    private final List<CubeHalf> halves = new ArrayList<>();
    private final List<TrailPoint> trail = new ArrayList<>();
    private float unit;
    private int lives;
    private long nextSpawnAtMillis;
    private boolean fingerDown;
    private float lastFingerX;
    private float lastFingerY;
    private int cutsInCurrentSwipe;

    public SlicerGame(Random random) {
        super(random, DURATION_MILLIS);
    }

    @Override
    protected void onTimedStart() {
        unit = Math.min(width, height);
        cubes.clear();
        halves.clear();
        trail.clear();
        lives = MAX_LIVES;
        nextSpawnAtMillis = 400;
        fingerDown = false;
    }

    @Override
    protected void onTimedUpdate(long deltaMillis) {
        if (elapsedMillis >= nextSpawnAtMillis) spawnWave();
        float gravity = unit * GRAVITY_FRACTION;
        Iterator<Cube> cubeIterator = cubes.iterator();
        while (cubeIterator.hasNext()) {
            Cube cube = cubeIterator.next();
            cube.velocityY += gravity * deltaMillis;
            cube.x += cube.velocityX * deltaMillis;
            cube.y += cube.velocityY * deltaMillis;
            cube.rotationDegrees += cube.spinPerMillis * deltaMillis;
            if (cube.velocityY > 0 && cube.y - cube.size > height) cubeIterator.remove();
        }
        Iterator<CubeHalf> halfIterator = halves.iterator();
        while (halfIterator.hasNext()) {
            CubeHalf half = halfIterator.next();
            half.velocityY += gravity * deltaMillis;
            half.x += half.velocityX * deltaMillis;
            half.y += half.velocityY * deltaMillis;
            half.rotationDegrees += half.spinPerMillis * deltaMillis;
            if (half.y - half.size > height) halfIterator.remove();
        }
        Iterator<TrailPoint> trailIterator = trail.iterator();
        while (trailIterator.hasNext()) {
            if (elapsedMillis - trailIterator.next().createdAtMillis > TRAIL_MILLIS) trailIterator.remove();
        }
    }

    /** Lanza de 1 a 3 cubos; la frecuencia y la proporción de negros suben con el tiempo. */
    private void spawnWave() {
        float progress = Math.min(1f, elapsedMillis / (float) DURATION_MILLIS);
        int count = 1 + random.nextInt(progress < 0.3f ? 2 : 3);
        float blackProbability = 0.12f + 0.18f * progress;
        for (int index = 0; index < count; index++) launchCube(random.nextFloat() < blackProbability);
        nextSpawnAtMillis = elapsedMillis + (long) (1100 - 500 * progress) + random.nextInt(300);
    }

    private void launchCube(boolean isBlack) {
        Cube cube = new Cube();
        cube.size = unit * CUBE_SIZE_FRACTION;
        cube.isBlack = isBlack;
        cube.color = CUBE_COLORS[random.nextInt(CUBE_COLORS.length)];
        cube.x = randomBetween(width * 0.15f, width * 0.85f);
        cube.y = height + cube.size;
        float gravity = unit * GRAVITY_FRACTION;
        float apexY = randomBetween(height * 0.08f, height * 0.4f);
        cube.velocityY = -(float) Math.sqrt(2 * gravity * (cube.y - apexY));
        float timeToApex = -cube.velocityY / gravity;
        cube.velocityX = (width / 2 - cube.x) / (timeToApex * 2) * randomBetween(0.3f, 1.2f);
        cube.spinPerMillis = randomBetween(-0.25f, 0.25f);
        cubes.add(cube);
    }

    @Override
    public void onPointerDown(float x, float y) {
        fingerDown = true;
        lastFingerX = x;
        lastFingerY = y;
        cutsInCurrentSwipe = 0;
        trail.add(new TrailPoint(x, y, elapsedMillis));
    }

    @Override
    public void onPointerMove(float x, float y) {
        if (!fingerDown || isOver()) return;
        sliceAlong(lastFingerX, lastFingerY, x, y);
        lastFingerX = x;
        lastFingerY = y;
        trail.add(new TrailPoint(x, y, elapsedMillis));
    }

    @Override
    public void onPointerUp(float x, float y) {
        fingerDown = false;
    }

    /** Corta todos los cubos que toca el segmento del trazo. */
    private void sliceAlong(float startX, float startY, float endX, float endY) {
        Iterator<Cube> iterator = cubes.iterator();
        while (iterator.hasNext()) {
            Cube cube = iterator.next();
            if (distanceToSegment(cube.x, cube.y, startX, startY, endX, endY) > cube.size * 0.6f) continue;
            iterator.remove();
            splitCube(cube, endX - startX);
            if (cube.isBlack) {
                lives--;
                registerHit();
                particles.burst(cube.x, cube.y, GamePalette.RED, 16, unit * 0.0012f, unit * 0.012f);
                if (lives <= 0) endGame();
                if (isOver()) return;
            } else {
                cutsInCurrentSwipe++;
                // Cada cubo extra del mismo trazo vale un punto más
                addScore(cutsInCurrentSwipe);
                emit(cutsInCurrentSwipe > 1 ? GameEvent.BONUS : GameEvent.POSITIVE);
                particles.burst(cube.x, cube.y, cube.color, 10, unit * 0.001f, unit * 0.01f);
            }
        }
    }

    private void splitCube(Cube cube, float swipeDirectionX) {
        for (int side = 0; side < 2; side++) {
            CubeHalf half = new CubeHalf();
            half.isLeftHalf = side == 0;
            float push = (half.isLeftHalf ? -1 : 1) * unit * 0.00025f;
            half.x = cube.x;
            half.y = cube.y;
            half.velocityX = cube.velocityX * 0.5f + push + Math.signum(swipeDirectionX) * unit * 0.00008f;
            half.velocityY = Math.min(cube.velocityY, 0) * 0.3f;
            half.size = cube.size;
            half.rotationDegrees = cube.rotationDegrees;
            half.spinPerMillis = (half.isLeftHalf ? -1 : 1) * 0.3f;
            half.color = cube.isBlack ? 0xFF1F1F2E : cube.color;
            halves.add(half);
        }
    }

    /** Distancia de un punto a un segmento. */
    static float distanceToSegment(float pointX, float pointY, float startX, float startY, float endX, float endY) {
        float segmentX = endX - startX;
        float segmentY = endY - startY;
        float lengthSquared = segmentX * segmentX + segmentY * segmentY;
        float t = lengthSquared == 0 ? 0 : ((pointX - startX) * segmentX + (pointY - startY) * segmentY) / lengthSquared;
        t = Math.max(0, Math.min(1, t));
        float closestX = startX + t * segmentX;
        float closestY = startY + t * segmentY;
        float dx = pointX - closestX;
        float dy = pointY - closestY;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public List<Cube> getCubes() {
        return cubes;
    }

    public List<CubeHalf> getHalves() {
        return halves;
    }

    public List<TrailPoint> getTrail() {
        return trail;
    }

    @Override
    public int getLives() {
        return lives;
    }

    @Override
    public int getMaxLives() {
        return MAX_LIVES;
    }

    @Override
    public int getComboLevel() {
        return Math.max(1, cutsInCurrentSwipe);
    }

    /** Añade un cubo parado en esa posición (para los tests). */
    Cube addCubeForTest(float x, float y, boolean isBlack) {
        Cube cube = new Cube();
        cube.x = x;
        cube.y = y;
        cube.size = unit * CUBE_SIZE_FRACTION;
        cube.isBlack = isBlack;
        cubes.add(cube);
        return cube;
    }
}
