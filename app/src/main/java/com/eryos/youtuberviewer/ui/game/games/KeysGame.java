package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * "Teclas": filas de cuatro casillas bajan sin parar y cada fila tiene una tecla oscura. Hay que tocar todas las
 * teclas oscuras antes de que salgan por abajo. Tocar una casilla vacía o dejar escapar una tecla termina la
 * partida. Cada tecla suma un punto y acelera un poco la bajada.
 */
public class KeysGame extends MiniGame {

    public static final int COLUMNS = 4;
    private static final float VISIBLE_ROWS = 4.2f;
    private static final float BASE_ROWS_PER_SECOND = 1.5f;
    private static final float MAX_SPEED_MULTIPLIER = 2.7f;

    /** Una fila con su tecla oscura. */
    public static class Row {
        /** Borde superior en pantalla. */
        public float top;
        public final int keyColumn;
        public boolean pressed;
        public long pressedAtMillis;

        Row(float top, int keyColumn) {
            this.top = top;
            this.keyColumn = keyColumn;
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private float rowHeight;
    private Row failedRow;
    private int failedColumn = -1;

    public KeysGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        rows.clear();
        failedRow = null;
        failedColumn = -1;
        rowHeight = height / VISIBLE_ROWS;
        // La primera fila empieza a media pantalla para dar tiempo a reaccionar
        float top = height * 0.4f;
        int previousColumn = -1;
        while (top > -rowHeight * 2) {
            int column = chooseColumn(previousColumn);
            rows.add(0, new Row(top, column));
            previousColumn = column;
            top -= rowHeight;
        }
    }

    /** Columna al azar, distinta de la anterior para que no salgan dos teclas seguidas en el mismo sitio. */
    private int chooseColumn(int previousColumn) {
        int column = random.nextInt(COLUMNS);
        if (column == previousColumn) column = (column + 1 + random.nextInt(COLUMNS - 1)) % COLUMNS;
        return column;
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        float speed = rowHeight * BASE_ROWS_PER_SECOND * Math.min(MAX_SPEED_MULTIPLIER, 1f + getScore() * 0.025f) / 1000f;
        for (Row row : rows) row.top += speed * deltaMillis;

        Iterator<Row> iterator = rows.iterator();
        while (iterator.hasNext()) {
            Row row = iterator.next();
            if (row.top < height) continue;
            if (!row.pressed) {
                failedRow = row;
                failedColumn = row.keyColumn;
                row.top = height - rowHeight;
                registerHit();
                endGame();
                return;
            }
            iterator.remove();
        }
        Row topRow = rows.get(0);
        while (topRow.top > -rowHeight * 2) {
            topRow = new Row(topRow.top - rowHeight, chooseColumn(topRow.keyColumn));
            rows.add(0, topRow);
        }
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        Row row = findRowAt(y);
        if (row == null) return;
        int column = Math.max(0, Math.min(COLUMNS - 1, (int) (x / getColumnWidth())));
        if (column == row.keyColumn) {
            if (row.pressed) return;
            row.pressed = true;
            row.pressedAtMillis = elapsedMillis;
            addScore(1);
            emit(getScore() % 25 == 0 ? GameEvent.BONUS : GameEvent.POSITIVE);
            particles.burst((column + 0.5f) * getColumnWidth(), row.top + rowHeight / 2, GamePalette.PURPLE_LIGHT, 8,
                    rowHeight * 0.004f, rowHeight * 0.05f);
            return;
        }
        failedRow = row;
        failedColumn = column;
        registerHit();
        endGame();
    }

    private Row findRowAt(float y) {
        for (Row row : rows) {
            if (y >= row.top && y < row.top + rowHeight) return row;
        }
        return null;
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public List<Row> getRows() {
        return rows;
    }

    public float getRowHeight() {
        return rowHeight;
    }

    public float getColumnWidth() {
        return width / COLUMNS;
    }

    /** @return Fila del fallo (tecla escapada o casilla vacía tocada) o null */
    public Row getFailedRow() {
        return failedRow;
    }

    public int getFailedColumn() {
        return failedColumn;
    }

    /** @return La fila sin pulsar más baja (la siguiente que hay que tocar) o null */
    public Row getLowestPendingRow() {
        Row lowest = null;
        for (Row row : rows) {
            if (!row.pressed && row.top + rowHeight > 0 && (lowest == null || row.top > lowest.top)) lowest = row;
        }
        return lowest;
    }
}
