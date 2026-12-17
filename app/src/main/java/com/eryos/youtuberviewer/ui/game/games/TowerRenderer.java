package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Torre": pisos con un degradado de colores que va cambiando con la altura, el bloque móvil, los trozos
 * que caen y el aviso de "¡Perfecto!".
 */
public class TowerRenderer implements MiniGameRenderer {

    private static final int[] FLOOR_COLORS = {
            GamePalette.PURPLE, GamePalette.PINK, GamePalette.ORANGE, GamePalette.GOLD,
            GamePalette.GREEN, GamePalette.CYAN, GamePalette.BLUE
    };

    private final TowerGame game;
    private final RectF bounds = new RectF();

    public TowerRenderer(TowerGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        float corner = painter.dp(6);
        for (TowerGame.Block floor : game.getFloors()) drawBlock(canvas, painter, floor.left, floor.width, floor.floor, corner);
        for (TowerGame.FallingPiece piece : game.getFallingPieces()) {
            float top = toScreenY(piece.bottomY + game.getBlockHeight());
            canvas.save();
            canvas.rotate(piece.rotationDegrees, piece.left + piece.width / 2, top + game.getBlockHeight() / 2);
            bounds.set(piece.left, top, piece.left + piece.width, top + game.getBlockHeight());
            painter.drawBlock(canvas, bounds, corner, GamePalette.withAlpha(colorForFloor(piece.floor), 200));
            canvas.restore();
        }
        if (!game.isOver()) {
            TowerGame.Block moving = game.getMovingBlock();
            drawBlock(canvas, painter, moving.left, moving.width, moving.floor, corner);
        }
        if (game.isShowingPerfect()) {
            float y = toScreenY((game.getFloors().size() + 1.6f) * game.getBlockHeight());
            painter.drawCenteredText(canvas, "¡PERFECTO!", game.getWidth() / 2, y, 22, GamePalette.GOLD);
        }
    }

    private void drawBlock(Canvas canvas, GamePainter painter, float left, float width, int floor, float corner) {
        float top = toScreenY((floor + 1) * game.getBlockHeight());
        bounds.set(left, top, left + width, top + game.getBlockHeight() - painter.dp(1));
        painter.drawBlock(canvas, bounds, corner, colorForFloor(floor));
    }

    /** Convierte una altura de mundo (desde el suelo) en coordenada de pantalla. */
    private float toScreenY(float worldY) {
        return game.getHeight() - (worldY - game.getCameraY());
    }

    /** Colores que se mezclan suavemente piso a piso. */
    private int colorForFloor(int floor) {
        float position = floor / 4f;
        int index = (int) position % FLOOR_COLORS.length;
        int next = (index + 1) % FLOOR_COLORS.length;
        return GamePalette.blend(FLOOR_COLORS[index], FLOOR_COLORS[next], position - (int) position);
    }
}
