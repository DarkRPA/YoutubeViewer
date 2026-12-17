package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

import java.util.List;

/**
 * Dibuja "Zigzag": el camino como franjas diagonales con borde, gemas giratorias y la bola con su estela.
 */
public class ZigzagRenderer implements MiniGameRenderer {

    private static final int PATH_COLOR = 0xFF3B2D66;
    private static final int PATH_EDGE_COLOR = 0xFF8B5CF6;

    private final ZigzagGame game;

    public ZigzagRenderer(ZigzagGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        List<ZigzagGame.Vertex> vertices = game.getVertices();
        float halfWidth = game.getPathHalfWidth();
        // Borde (más ancho) y relleno del camino; las uniones redondeadas tapan las esquinas
        for (int index = 0; index + 1 < vertices.size(); index++) {
            drawSegment(canvas, painter, vertices.get(index), vertices.get(index + 1), halfWidth * 2 + painter.dp(4), PATH_EDGE_COLOR);
        }
        for (int index = 0; index + 1 < vertices.size(); index++) {
            drawSegment(canvas, painter, vertices.get(index), vertices.get(index + 1), halfWidth * 2, PATH_COLOR);
        }
        for (int index = 0; index + 1 < vertices.size(); index++) {
            ZigzagGame.Vertex start = vertices.get(index);
            if (!start.hasGem) continue;
            ZigzagGame.Vertex end = vertices.get(index + 1);
            drawGem(canvas, painter, (start.x + end.x) / 2, game.toScreenY((start.y + end.y) / 2), halfWidth * 0.45f);
        }
        drawBall(canvas, painter);
    }

    /**
     * El camino es diagonal: su anchura en horizontal es la que se comprueba en la lógica, así que se dibuja una
     * línea gruesa cuyo grosor perpendicular equivale a ese ancho horizontal.
     */
    private void drawSegment(Canvas canvas, GamePainter painter, ZigzagGame.Vertex start, ZigzagGame.Vertex end,
                             float horizontalWidth, int color) {
        float perpendicularWidth = horizontalWidth * 0.7071f;
        painter.drawLine(canvas, start.x, game.toScreenY(start.y), end.x, game.toScreenY(end.y), color, perpendicularWidth);
    }

    private void drawGem(Canvas canvas, GamePainter painter, float x, float y, float size) {
        canvas.save();
        canvas.rotate((game.getElapsedMillis() / 6f) % 360, x, y);
        painter.fillPolygon(canvas, new float[]{x, y - size, x + size * 0.75f, y, x, y + size, x - size * 0.75f, y}, GamePalette.GOLD);
        painter.fillPolygon(canvas, new float[]{x, y - size, x + size * 0.75f, y, x, y}, GamePalette.lighten(GamePalette.GOLD, 0.4f));
        canvas.restore();
    }

    private void drawBall(Canvas canvas, GamePainter painter) {
        float x = game.getBallX();
        float y = game.toScreenY(game.getBallY());
        float radius = game.getBallRadius();
        // Estela detrás de la bola, en la dirección contraria a su movimiento
        for (int index = 1; index <= 4; index++) {
            float offset = radius * 0.9f * index;
            painter.fillCircle(canvas, x - game.getDirection() * offset, y + offset, radius * (1f - index * 0.18f),
                    GamePalette.withAlpha(GamePalette.CYAN, 90 - index * 18));
        }
        painter.drawBall(canvas, x, y, radius, GamePalette.CYAN);
    }
}
