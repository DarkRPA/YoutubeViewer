package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Toques": una pelota blanca con parches que gira y una franja roja de peligro abajo.
 */
public class KeepUpRenderer implements MiniGameRenderer {

    private final KeepUpGame game;
    private final RectF bounds = new RectF();

    public KeepUpRenderer(KeepUpGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        bounds.set(0, game.getHeight() - painter.dp(6), game.getWidth(), game.getHeight());
        painter.fillRoundRect(canvas, bounds, 0, GamePalette.withAlpha(GamePalette.RED, 110));

        float x = game.getBallX();
        float y = game.getBallY();
        float radius = game.getBallRadius();
        painter.drawBall(canvas, x, y, radius, 0xFFF3F0FF);
        canvas.save();
        canvas.rotate(game.getRotationDegrees(), x, y);
        int patchColor = 0xFF2E1065;
        painter.fillCircle(canvas, x, y, radius * 0.3f, patchColor);
        for (int index = 0; index < 5; index++) {
            double angle = Math.toRadians(index * 72 - 90);
            float patchX = x + (float) Math.cos(angle) * radius * 0.72f;
            float patchY = y + (float) Math.sin(angle) * radius * 0.72f;
            painter.fillCircle(canvas, patchX, patchY, radius * 0.2f, patchColor);
        }
        canvas.restore();
        // Contorno para que se distinga sobre el fondo
        painter.strokeCircle(canvas, x, y, radius, GamePalette.withAlpha(GamePalette.PURPLE_LIGHT, 160), painter.dp(2));

        // Indicador de altura cuando la pelota sube por encima del área
        if (y + radius < 0) {
            painter.fillPolygon(canvas, new float[]{x, painter.dp(4), x - painter.dp(8), painter.dp(16), x + painter.dp(8), painter.dp(16)},
                    GamePalette.WHITE);
        }
    }
}
