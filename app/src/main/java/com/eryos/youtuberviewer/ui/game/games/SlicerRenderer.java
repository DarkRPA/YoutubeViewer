package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

import java.util.List;

/**
 * Dibuja "Cortes": cubos girando (los negros con una calavera), mitades cortadas y la estela del dedo.
 */
public class SlicerRenderer implements MiniGameRenderer {

    private static final int BLACK_CUBE_COLOR = 0xFF1F1F2E;

    private final SlicerGame game;
    private final RectF bounds = new RectF();

    public SlicerRenderer(SlicerGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        for (SlicerGame.CubeHalf half : game.getHalves()) drawHalf(canvas, painter, half);
        for (SlicerGame.Cube cube : game.getCubes()) drawCube(canvas, painter, cube);
        drawTrail(canvas, painter);
    }

    private void drawCube(Canvas canvas, GamePainter painter, SlicerGame.Cube cube) {
        canvas.save();
        canvas.rotate(cube.rotationDegrees, cube.x, cube.y);
        float half = cube.size / 2;
        bounds.set(cube.x - half, cube.y - half, cube.x + half, cube.y + half);
        painter.drawBlock(canvas, bounds, cube.size * 0.18f, cube.isBlack ? BLACK_CUBE_COLOR : cube.color);
        if (cube.isBlack) {
            painter.strokeRoundRect(canvas, bounds, cube.size * 0.18f, GamePalette.RED, painter.dp(2));
            painter.drawCenteredText(canvas, "☠", cube.x, cube.y, cube.size * 0.55f / painter.dp(1), GamePalette.RED);
        }
        canvas.restore();
    }

    private void drawHalf(Canvas canvas, GamePainter painter, SlicerGame.CubeHalf half) {
        canvas.save();
        canvas.rotate(half.rotationDegrees, half.x, half.y);
        float halfSize = half.size / 2;
        if (half.isLeftHalf) {
            bounds.set(half.x - halfSize, half.y - halfSize, half.x, half.y + halfSize);
        } else {
            bounds.set(half.x, half.y - halfSize, half.x + halfSize, half.y + halfSize);
        }
        painter.drawBlock(canvas, bounds, half.size * 0.12f, half.color);
        canvas.restore();
    }

    /** Estela del dedo: segmentos que adelgazan y se desvanecen con la edad. */
    private void drawTrail(Canvas canvas, GamePainter painter) {
        List<SlicerGame.TrailPoint> trail = game.getTrail();
        for (int index = 1; index < trail.size(); index++) {
            SlicerGame.TrailPoint previous = trail.get(index - 1);
            SlicerGame.TrailPoint current = trail.get(index);
            float freshness = (float) index / trail.size();
            painter.drawLine(canvas, previous.x, previous.y, current.x, current.y,
                    GamePalette.withAlpha(GamePalette.WHITE, (int) (220 * freshness)), painter.dp(2 + 6 * freshness));
        }
    }
}
