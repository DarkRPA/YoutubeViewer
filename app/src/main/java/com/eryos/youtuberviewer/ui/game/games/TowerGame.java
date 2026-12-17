package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * "Torre": un bloque va y viene en horizontal sobre la torre; al tocar se suelta y se recorta lo que sobresale.
 * Si no queda nada apoyado, la partida termina. Encajarlo casi exacto es un "¡Perfecto!" (punto extra) y tres
 * perfectos seguidos ensanchan un poco el bloque. Cada piso hace que el bloque se mueva más rápido.
 *
 * Coordenadas "de mundo" en vertical: el piso {@code i} ocupa desde {@code i * blockHeight} hacia arriba,
 * empezando en el suelo. La cámara sube para que el último piso quede hacia la mitad de la pantalla.
 */
public class TowerGame extends MiniGame {

    private static final float BASE_WIDTH_FRACTION = 0.5f;
    private static final float BLOCK_HEIGHT_FRACTION = 0.085f;
    private static final float BASE_SPEED_FRACTION_PER_MILLIS = 0.00055f;
    private static final float SPEED_INCREASE_PER_FLOOR = 0.045f;
    private static final float MAX_SPEED_MULTIPLIER = 2.8f;
    private static final float PERFECT_TOLERANCE_FRACTION = 0.012f;
    private static final int PERFECTS_TO_GROW = 3;
    private static final float GROW_FRACTION = 0.08f;
    private static final float FALL_GRAVITY_FRACTION = 0.000004f;

    /** Un piso de la torre o el bloque que se mueve. */
    public static class Block {
        public float left;
        public float width;
        /** Número de piso (0 = base); también decide el color. */
        public int floor;

        Block(float left, float width, int floor) {
            this.left = left;
            this.width = width;
            this.floor = floor;
        }

        public float right() {
            return left + width;
        }
    }

    /** Trozo recortado que cae girando. */
    public static class FallingPiece {
        public float left;
        public float width;
        public int floor;
        /** Altura sobre el suelo (baja con el tiempo). */
        public float bottomY;
        public float velocityY;
        public float rotationDegrees;
        public float spinPerMillis;
    }

    private final List<Block> floors = new ArrayList<>();
    private final List<FallingPiece> fallingPieces = new ArrayList<>();
    private Block movingBlock;
    private int movingDirection = 1;
    private float blockHeight;
    private float baseWidth;
    private float cameraY;
    private int perfectStreak;
    private long lastPerfectAtMillis = -10_000;

    public TowerGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        floors.clear();
        fallingPieces.clear();
        perfectStreak = 0;
        lastPerfectAtMillis = -10_000;
        blockHeight = Math.min(width, height) * BLOCK_HEIGHT_FRACTION;
        baseWidth = Math.min(width * BASE_WIDTH_FRACTION, Math.min(width, height) * 0.75f);
        floors.add(new Block((width - baseWidth) / 2, baseWidth, 0));
        cameraY = 0;
        spawnMovingBlock();
    }

    /** El nuevo bloque aparece por un lateral, alternando, con el ancho del último piso. */
    private void spawnMovingBlock() {
        Block top = getTopFloor();
        int floor = top.floor + 1;
        boolean fromLeft = floor % 2 == 1;
        movingBlock = new Block(fromLeft ? 0 : width - top.width, top.width, floor);
        movingDirection = fromLeft ? 1 : -1;
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        moveBlock(deltaMillis);
        updateFallingPieces(deltaMillis);
        float targetCamera = Math.max(0, (floors.size() + 1) * blockHeight - height * 0.55f);
        cameraY += (targetCamera - cameraY) * Math.min(1f, deltaMillis * 0.008f);
    }

    private void moveBlock(long deltaMillis) {
        float speed = width * BASE_SPEED_FRACTION_PER_MILLIS * getSpeedMultiplier();
        movingBlock.left += movingDirection * speed * deltaMillis;
        if (movingBlock.left <= 0) {
            movingBlock.left = 0;
            movingDirection = 1;
        } else if (movingBlock.right() >= width) {
            movingBlock.left = width - movingBlock.width;
            movingDirection = -1;
        }
    }

    private void updateFallingPieces(long deltaMillis) {
        float gravity = Math.min(width, height) * FALL_GRAVITY_FRACTION;
        Iterator<FallingPiece> iterator = fallingPieces.iterator();
        while (iterator.hasNext()) {
            FallingPiece piece = iterator.next();
            piece.velocityY += gravity * deltaMillis;
            piece.bottomY -= piece.velocityY * deltaMillis;
            piece.rotationDegrees += piece.spinPerMillis * deltaMillis;
            if (piece.bottomY < cameraY - height) iterator.remove();
        }
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        placeBlock();
    }

    /**
     * Suelta el bloque: se queda la parte que se apoya en el piso de abajo y el resto cae.
     */
    private void placeBlock() {
        Block top = getTopFloor();
        float overlapLeft = Math.max(top.left, movingBlock.left);
        float overlapRight = Math.min(top.right(), movingBlock.right());
        float overlap = overlapRight - overlapLeft;
        if (overlap <= 0) {
            dropPiece(movingBlock.left, movingBlock.width, movingBlock.floor);
            registerHit();
            endGame();
            return;
        }

        float offset = Math.abs(movingBlock.left - top.left);
        Block placed;
        if (offset <= Math.min(width, height) * PERFECT_TOLERANCE_FRACTION) {
            placed = new Block(top.left, top.width, movingBlock.floor);
            perfectStreak++;
            lastPerfectAtMillis = elapsedMillis;
            if (perfectStreak % PERFECTS_TO_GROW == 0) growBlock(placed);
            addScore(2);
            emit(GameEvent.BONUS);
            float screenY = height - ((placed.floor + 0.5f) * blockHeight - cameraY);
            particles.burst(placed.left + placed.width / 2, screenY, 0xFFFFFFFF, 14, Math.min(width, height) * 0.0012f,
                    Math.min(width, height) * 0.012f);
        } else {
            placed = new Block(overlapLeft, overlap, movingBlock.floor);
            if (movingBlock.left < overlapLeft) dropPiece(movingBlock.left, overlapLeft - movingBlock.left, movingBlock.floor);
            if (movingBlock.right() > overlapRight) dropPiece(overlapRight, movingBlock.right() - overlapRight, movingBlock.floor);
            perfectStreak = 0;
            addScore(1);
            emit(GameEvent.POSITIVE);
        }
        floors.add(placed);
        spawnMovingBlock();
    }

    /** Tras varios perfectos seguidos el piso crece un poco (sin pasar del ancho inicial). */
    private void growBlock(Block block) {
        float grownWidth = Math.min(baseWidth, block.width + baseWidth * GROW_FRACTION);
        float center = block.left + block.width / 2;
        block.width = grownWidth;
        block.left = Math.max(0, Math.min(width - grownWidth, center - grownWidth / 2));
    }

    private void dropPiece(float left, float pieceWidth, int floor) {
        FallingPiece piece = new FallingPiece();
        piece.left = left;
        piece.width = pieceWidth;
        piece.floor = floor;
        piece.bottomY = floor * blockHeight;
        piece.spinPerMillis = (left < width / 2 ? -1 : 1) * 0.12f;
        fallingPieces.add(piece);
    }

    private float getSpeedMultiplier() {
        return Math.min(MAX_SPEED_MULTIPLIER, 1f + (floors.size() - 1) * SPEED_INCREASE_PER_FLOOR);
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public Block getTopFloor() {
        return floors.get(floors.size() - 1);
    }

    public List<Block> getFloors() {
        return floors;
    }

    public Block getMovingBlock() {
        return movingBlock;
    }

    public List<FallingPiece> getFallingPieces() {
        return fallingPieces;
    }

    public float getBlockHeight() {
        return blockHeight;
    }

    /** @return Altura de mundo que corresponde al borde inferior de la pantalla */
    public float getCameraY() {
        return cameraY;
    }

    /** @return true durante el medio segundo siguiente a un "¡Perfecto!" */
    public boolean isShowingPerfect() {
        return elapsedMillis - lastPerfectAtMillis < 600;
    }

    /** Coloca el bloque móvil en una posición concreta (para los tests). */
    void moveBlockTo(float left) {
        movingBlock.left = left;
    }
}
