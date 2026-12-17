package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Teclas": casillas claras separadas por líneas, teclas oscuras con brillo morado, las pulsadas
 * desvaneciéndose y el fallo en rojo parpadeante.
 */
public class KeysRenderer implements MiniGameRenderer {

    private static final int EMPTY_COLOR = 0x14FFFFFF;
    private static final int KEY_COLOR = 0xFF1E1338;

    private final KeysGame game;
    private final RectF bounds = new RectF();

    public KeysRenderer(KeysGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        float columnWidth = game.getColumnWidth();
        float rowHeight = game.getRowHeight();
        float gap = painter.dp(2);
        for (int column = 0; column < KeysGame.COLUMNS; column++) {
            bounds.set(column * columnWidth + gap, 0, (column + 1) * columnWidth - gap, game.getHeight());
            painter.fillRoundRect(canvas, bounds, 0, EMPTY_COLOR);
        }
        KeysGame.Row nextRow = game.getLowestPendingRow();
        for (KeysGame.Row row : game.getRows()) {
            bounds.set(row.keyColumn * columnWidth + gap, row.top + gap, (row.keyColumn + 1) * columnWidth - gap, row.top + rowHeight - gap);
            if (row.pressed) {
                float fade = Math.max(0f, 1f - (game.getElapsedMillis() - row.pressedAtMillis) / 400f);
                painter.fillRoundRect(canvas, bounds, painter.dp(8), GamePalette.withAlpha(GamePalette.PURPLE_LIGHT, (int) (40 + 120 * fade)));
                continue;
            }
            painter.drawBlock(canvas, bounds, painter.dp(8), KEY_COLOR);
            painter.strokeRoundRect(canvas, bounds, painter.dp(8), GamePalette.withAlpha(GamePalette.PURPLE, 200), painter.dp(2));
            if (row == nextRow && game.getScore() == 0) {
                painter.drawCenteredText(canvas, "¡Toca!", bounds.centerX(), bounds.centerY(), 14, GamePalette.WHITE);
            }
        }
        drawFailure(canvas, painter, columnWidth, rowHeight, gap);
    }

    private void drawFailure(Canvas canvas, GamePainter painter, float columnWidth, float rowHeight, float gap) {
        KeysGame.Row failedRow = game.getFailedRow();
        if (failedRow == null) return;
        boolean visible = (game.getMillisSinceHit() / 150) % 2 == 0 || game.isOver();
        if (!visible) return;
        int column = game.getFailedColumn();
        bounds.set(column * columnWidth + gap, failedRow.top + gap, (column + 1) * columnWidth - gap, failedRow.top + rowHeight - gap);
        painter.drawBlock(canvas, bounds, painter.dp(8), GamePalette.RED);
    }
}
