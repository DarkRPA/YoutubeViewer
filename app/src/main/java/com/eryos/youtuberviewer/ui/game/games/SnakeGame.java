package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * "Serpiente": la serpiente avanza casilla a casilla y se gira deslizando el dedo (se pueden encadenar giros en
 * un mismo deslizamiento). Comer la fruta suma un punto y la alarga; de vez en cuando aparece una fruta dorada
 * que vale tres y desaparece a los pocos segundos. Chocar con los bordes o consigo misma termina la partida.
 * La velocidad aumenta con cada fruta.
 */
public class SnakeGame extends MiniGame {

    private static final float CELLS_ACROSS_SHORT_SIDE = 13f;
    private static final long INITIAL_STEP_MILLIS = 170;
    private static final long MIN_STEP_MILLIS = 85;
    private static final int INITIAL_LENGTH = 4;
    private static final int MAX_QUEUED_TURNS = 2;
    private static final long GOLDEN_FRUIT_MILLIS = 5000;
    private static final int FRUITS_PER_GOLDEN = 5;

    /** Casilla de la cuadrícula. */
    public static class Cell {
        public final int column;
        public final int row;

        public Cell(int column, int row) {
            this.column = column;
            this.row = row;
        }

        boolean sameAs(Cell other) {
            return other != null && column == other.column && row == other.row;
        }
    }

    private final List<Cell> body = new ArrayList<>();
    private final List<Cell> previousBody = new ArrayList<>();
    private final List<int[]> queuedTurns = new ArrayList<>();
    private float cellSize;
    private int columns;
    private int rows;
    private int directionX;
    private int directionY;
    private long sinceLastStepMillis;
    private Cell fruit;
    private Cell goldenFruit;
    private long goldenFruitUntilMillis;
    private int fruitsEaten;
    private float swipeStartX;
    private float swipeStartY;

    public SnakeGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        cellSize = Math.min(width, height) / CELLS_ACROSS_SHORT_SIDE;
        columns = Math.max(6, (int) (width / cellSize));
        rows = Math.max(6, (int) (height / cellSize));
        body.clear();
        queuedTurns.clear();
        int startRow = rows / 2;
        int startColumn = Math.max(INITIAL_LENGTH, columns / 3);
        for (int index = 0; index < INITIAL_LENGTH; index++) body.add(new Cell(startColumn - index, startRow));
        copyBodyToPrevious();
        directionX = 1;
        directionY = 0;
        sinceLastStepMillis = 0;
        fruitsEaten = 0;
        goldenFruit = null;
        fruit = randomFreeCell();
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        if (goldenFruit != null && elapsedMillis > goldenFruitUntilMillis) goldenFruit = null;
        sinceLastStepMillis += deltaMillis;
        long stepMillis = getStepMillis();
        while (sinceLastStepMillis >= stepMillis && !isOver()) {
            sinceLastStepMillis -= stepMillis;
            step();
        }
    }

    /** Avanza una casilla aplicando el siguiente giro pendiente. */
    private void step() {
        if (!queuedTurns.isEmpty()) {
            int[] turn = queuedTurns.remove(0);
            directionX = turn[0];
            directionY = turn[1];
        }
        copyBodyToPrevious();
        Cell head = body.get(0);
        Cell newHead = new Cell(head.column + directionX, head.row + directionY);
        boolean eatsFruit = newHead.sameAs(fruit);
        boolean eatsGolden = newHead.sameAs(goldenFruit);
        boolean grows = eatsFruit || eatsGolden;

        boolean outside = newHead.column < 0 || newHead.row < 0 || newHead.column >= columns || newHead.row >= rows;
        // La cola se mueve en este mismo paso, así que solo choca si la serpiente crece
        int bodyToCheck = grows ? body.size() : body.size() - 1;
        if (outside || occupies(newHead, bodyToCheck)) {
            registerHit();
            endGame();
            return;
        }
        body.add(0, newHead);
        if (!grows) body.remove(body.size() - 1);

        float centerX = getOffsetX() + (newHead.column + 0.5f) * cellSize;
        float centerY = getOffsetY() + (newHead.row + 0.5f) * cellSize;
        if (eatsFruit) {
            fruitsEaten++;
            addScore(1);
            emit(GameEvent.POSITIVE);
            particles.burst(centerX, centerY, GamePalette.RED, 10, cellSize * 0.012f, cellSize * 0.15f);
            fruit = randomFreeCell();
            if (fruitsEaten % FRUITS_PER_GOLDEN == 0) {
                goldenFruit = randomFreeCell();
                goldenFruitUntilMillis = elapsedMillis + GOLDEN_FRUIT_MILLIS;
            }
        }
        if (eatsGolden) {
            addScore(3);
            emit(GameEvent.BONUS);
            particles.burst(centerX, centerY, GamePalette.GOLD, 16, cellSize * 0.014f, cellSize * 0.15f);
            goldenFruit = null;
        }
    }

    private boolean occupies(Cell cell, int segmentsToCheck) {
        for (int index = 0; index < segmentsToCheck; index++) {
            if (body.get(index).sameAs(cell)) return true;
        }
        return false;
    }

    private Cell randomFreeCell() {
        for (int attempt = 0; attempt < 200; attempt++) {
            Cell candidate = new Cell(random.nextInt(columns), random.nextInt(rows));
            if (!occupies(candidate, body.size()) && !candidate.sameAs(fruit) && !candidate.sameAs(goldenFruit)) return candidate;
        }
        return new Cell(0, 0);
    }

    private void copyBodyToPrevious() {
        previousBody.clear();
        previousBody.addAll(body);
    }

    @Override
    public void onPointerDown(float x, float y) {
        swipeStartX = x;
        swipeStartY = y;
    }

    /**
     * Cuando el dedo se ha desplazado algo más de una casilla se decide el giro por el eje dominante y se toma el
     * punto actual como nuevo origen, para poder encadenar giros sin levantar el dedo.
     */
    @Override
    public void onPointerMove(float x, float y) {
        float dx = x - swipeStartX;
        float dy = y - swipeStartY;
        if (Math.max(Math.abs(dx), Math.abs(dy)) < cellSize * 0.8f) return;
        if (Math.abs(dx) > Math.abs(dy)) {
            queueTurn(dx > 0 ? 1 : -1, 0);
        } else {
            queueTurn(0, dy > 0 ? 1 : -1);
        }
        swipeStartX = x;
        swipeStartY = y;
    }

    /** Añade un giro si no es igual ni opuesto a la última dirección prevista. */
    void queueTurn(int newDirectionX, int newDirectionY) {
        int lastX = directionX;
        int lastY = directionY;
        if (!queuedTurns.isEmpty()) {
            int[] last = queuedTurns.get(queuedTurns.size() - 1);
            lastX = last[0];
            lastY = last[1];
        }
        boolean sameDirection = newDirectionX == lastX && newDirectionY == lastY;
        boolean opposite = newDirectionX == -lastX && newDirectionY == -lastY;
        if (sameDirection || opposite || queuedTurns.size() >= MAX_QUEUED_TURNS) return;
        queuedTurns.add(new int[]{newDirectionX, newDirectionY});
    }

    private long getStepMillis() {
        return Math.max(MIN_STEP_MILLIS, INITIAL_STEP_MILLIS - fruitsEaten * 4L);
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public List<Cell> getBody() {
        return body;
    }

    /** @return Posiciones del paso anterior, para interpolar el movimiento */
    public List<Cell> getPreviousBody() {
        return previousBody;
    }

    /** @return Fracción (0-1) del paso actual que ya ha transcurrido */
    public float getStepProgress() {
        return Math.min(1f, (float) sinceLastStepMillis / getStepMillis());
    }

    public Cell getFruit() {
        return fruit;
    }

    public Cell getGoldenFruit() {
        return goldenFruit;
    }

    /** @return Fracción (1-0) del tiempo que le queda a la fruta dorada */
    public float getGoldenFruitRemainingFraction() {
        return Math.max(0f, (goldenFruitUntilMillis - elapsedMillis) / (float) GOLDEN_FRUIT_MILLIS);
    }

    public float getCellSize() {
        return cellSize;
    }

    public int getColumns() {
        return columns;
    }

    public int getRows() {
        return rows;
    }

    /** @return Margen izquierdo para centrar la cuadrícula */
    public float getOffsetX() {
        return (width - columns * cellSize) / 2;
    }

    /** @return Margen superior para centrar la cuadrícula */
    public float getOffsetY() {
        return (height - rows * cellSize) / 2;
    }

    public int getDirectionX() {
        return directionX;
    }

    public int getDirectionY() {
        return directionY;
    }

    /** Coloca la fruta en una casilla concreta (para los tests). */
    void placeFruitForTest(Cell cell) {
        fruit = cell;
    }
}
