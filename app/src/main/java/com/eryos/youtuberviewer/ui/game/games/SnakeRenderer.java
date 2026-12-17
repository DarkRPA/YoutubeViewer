package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

import java.util.List;

/**
 * Dibuja "Serpiente": tablero ajedrezado tenue, frutas con brillo y la serpiente con movimiento suave (interpola
 * entre el paso anterior y el actual), degradado de la cabeza a la cola y ojos que miran hacia donde va.
 */
public class SnakeRenderer implements MiniGameRenderer {

    private static final int HEAD_COLOR = 0xFF4ADE80;
    private static final int TAIL_COLOR = 0xFF15803D;

    private final SnakeGame game;
    private final RectF bounds = new RectF();

    public SnakeRenderer(SnakeGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        float cell = game.getCellSize();
        float offsetX = game.getOffsetX();
        float offsetY = game.getOffsetY();
        drawBoard(canvas, painter, cell, offsetX, offsetY);
        drawFruit(canvas, painter, game.getFruit(), GamePalette.RED, 1f);
        if (game.getGoldenFruit() != null) {
            float pulse = 0.85f + 0.15f * (float) Math.sin(game.getElapsedMillis() / 120.0);
            drawFruit(canvas, painter, game.getGoldenFruit(), GamePalette.GOLD, pulse);
        }
        drawSnake(canvas, painter, cell, offsetX, offsetY);
    }

    private void drawBoard(Canvas canvas, GamePainter painter, float cell, float offsetX, float offsetY) {
        bounds.set(offsetX, offsetY, offsetX + game.getColumns() * cell, offsetY + game.getRows() * cell);
        painter.fillRoundRect(canvas, bounds, painter.dp(6), 0x22FFFFFF);
        for (int row = 0; row < game.getRows(); row++) {
            for (int column = (row % 2); column < game.getColumns(); column += 2) {
                bounds.set(offsetX + column * cell, offsetY + row * cell, offsetX + (column + 1) * cell, offsetY + (row + 1) * cell);
                painter.fillRoundRect(canvas, bounds, 0, 0x0DFFFFFF);
            }
        }
        bounds.set(offsetX, offsetY, offsetX + game.getColumns() * cell, offsetY + game.getRows() * cell);
        painter.strokeRoundRect(canvas, bounds, painter.dp(6), GamePalette.withAlpha(GamePalette.PURPLE, 160), painter.dp(2));
    }

    private void drawFruit(Canvas canvas, GamePainter painter, SnakeGame.Cell fruit, int color, float scale) {
        if (fruit == null) return;
        float cell = game.getCellSize();
        float centerX = game.getOffsetX() + (fruit.column + 0.5f) * cell;
        float centerY = game.getOffsetY() + (fruit.row + 0.5f) * cell;
        painter.drawBall(canvas, centerX, centerY, cell * 0.38f * scale, color);
        bounds.set(centerX - cell * 0.04f, centerY - cell * 0.5f, centerX + cell * 0.04f, centerY - cell * 0.28f);
        painter.fillRoundRect(canvas, bounds, cell * 0.04f, 0xFF65A30D);
    }

    private void drawSnake(Canvas canvas, GamePainter painter, float cell, float offsetX, float offsetY) {
        List<SnakeGame.Cell> body = game.getBody();
        List<SnakeGame.Cell> previous = game.getPreviousBody();
        float progress = game.isOver() ? 0f : game.getStepProgress();
        float headX = 0;
        float headY = 0;
        // De la cola a la cabeza para que la cabeza quede encima
        for (int index = body.size() - 1; index >= 0; index--) {
            SnakeGame.Cell current = body.get(index);
            SnakeGame.Cell before = index < previous.size() ? previous.get(index) : current;
            float column = before.column + (current.column - before.column) * progress;
            float row = before.row + (current.row - before.row) * progress;
            float centerX = offsetX + (column + 0.5f) * cell;
            float centerY = offsetY + (row + 0.5f) * cell;
            float fraction = body.size() == 1 ? 0 : (float) index / (body.size() - 1);
            float size = cell * (0.92f - 0.22f * fraction);
            bounds.set(centerX - size / 2, centerY - size / 2, centerX + size / 2, centerY + size / 2);
            painter.drawBlock(canvas, bounds, size * 0.35f, GamePalette.blend(HEAD_COLOR, TAIL_COLOR, fraction));
            if (index == 0) {
                headX = centerX;
                headY = centerY;
            }
        }
        drawEyes(canvas, painter, headX, headY, cell);
    }

    private void drawEyes(Canvas canvas, GamePainter painter, float headX, float headY, float cell) {
        int dirX = game.getDirectionX();
        int dirY = game.getDirectionY();
        float forward = cell * 0.18f;
        float side = cell * 0.2f;
        for (int eye = -1; eye <= 1; eye += 2) {
            float eyeX = headX + dirX * forward + (dirY != 0 ? eye * side : 0);
            float eyeY = headY + dirY * forward + (dirX != 0 ? eye * side : 0);
            painter.fillCircle(canvas, eyeX, eyeY, cell * 0.13f, GamePalette.WHITE);
            painter.fillCircle(canvas, eyeX + dirX * cell * 0.04f, eyeY + dirY * cell * 0.04f, cell * 0.065f, 0xFF111827);
        }
    }
}
