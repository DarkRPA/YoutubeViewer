package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Aleteo": columnas verdes con remate, un pájaro redondo que se inclina según su velocidad y un suelo.
 */
public class FlapRenderer implements MiniGameRenderer {

    private static final int PIPE_COLOR = 0xFF22C55E;

    private final FlapGame game;
    private final RectF bounds = new RectF();

    public FlapRenderer(FlapGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        float pipeWidth = game.getPipeWidth();
        float capHeight = painter.dp(14);
        float capOverhang = painter.dp(4);
        for (FlapGame.Pipe pipe : game.getPipes()) {
            float gapTop = pipe.gapCenterY - pipe.gapHeight / 2;
            float gapBottom = pipe.gapCenterY + pipe.gapHeight / 2;
            bounds.set(pipe.left, -painter.dp(20), pipe.left + pipeWidth, gapTop);
            painter.drawBlock(canvas, bounds, painter.dp(4), PIPE_COLOR);
            bounds.set(pipe.left - capOverhang, gapTop - capHeight, pipe.left + pipeWidth + capOverhang, gapTop);
            painter.drawBlock(canvas, bounds, painter.dp(4), GamePalette.lighten(PIPE_COLOR, 0.1f));
            bounds.set(pipe.left, gapBottom, pipe.left + pipeWidth, game.getHeight() + painter.dp(20));
            painter.drawBlock(canvas, bounds, painter.dp(4), PIPE_COLOR);
            bounds.set(pipe.left - capOverhang, gapBottom, pipe.left + pipeWidth + capOverhang, gapBottom + capHeight);
            painter.drawBlock(canvas, bounds, painter.dp(4), GamePalette.lighten(PIPE_COLOR, 0.1f));
        }
        // Franja de suelo: deja claro dónde acaba el área (tocarla termina la partida)
        bounds.set(0, game.getHeight() - painter.dp(5), game.getWidth(), game.getHeight());
        painter.fillRoundRect(canvas, bounds, 0, GamePalette.withAlpha(GamePalette.GREEN, 150));
        drawBird(canvas, painter);
    }

    /** Cuerpo, ala, ojo y pico; gira hacia arriba al subir y hacia abajo al caer. */
    private void drawBird(Canvas canvas, GamePainter painter) {
        float x = game.getBirdX();
        float y = game.getBirdY();
        float radius = game.getBirdRadius();
        float tilt = Math.max(-30f, Math.min(70f, game.getBirdVelocityY() * 60f));
        canvas.save();
        canvas.rotate(tilt, x, y);
        painter.drawBall(canvas, x, y, radius, GamePalette.GOLD);
        float wingLift = (game.getElapsedMillis() / 90) % 2 == 0 ? -radius * 0.25f : radius * 0.1f;
        bounds.set(x - radius * 0.85f, y + wingLift - radius * 0.2f, x - radius * 0.05f, y + wingLift + radius * 0.35f);
        painter.fillRoundRect(canvas, bounds, radius * 0.3f, GamePalette.ORANGE);
        painter.fillCircle(canvas, x + radius * 0.4f, y - radius * 0.3f, radius * 0.28f, GamePalette.WHITE);
        painter.fillCircle(canvas, x + radius * 0.48f, y - radius * 0.3f, radius * 0.13f, 0xFF1F1235);
        painter.fillPolygon(canvas, new float[]{
                x + radius * 0.75f, y - radius * 0.05f,
                x + radius * 1.35f, y + radius * 0.12f,
                x + radius * 0.75f, y + radius * 0.35f}, GamePalette.ORANGE);
        canvas.restore();
    }
}
