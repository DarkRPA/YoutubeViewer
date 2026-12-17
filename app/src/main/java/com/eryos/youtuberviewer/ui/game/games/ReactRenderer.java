package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Reflejos": un gran círculo rojo ("Espera…") que se vuelve verde ("¡YA!"), el resultado de cada ronda
 * y los puntos de progreso de las cinco rondas.
 */
public class ReactRenderer implements MiniGameRenderer {

    private final ReactGame game;

    public ReactRenderer(ReactGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        float centerX = game.getWidth() / 2;
        float centerY = game.getHeight() * 0.47f;
        float radius = Math.min(game.getWidth(), game.getHeight()) * 0.3f;
        ReactGame.Phase phase = game.getPhase();

        if (phase == ReactGame.Phase.WAITING) {
            float breathe = 1f + 0.03f * (float) Math.sin(game.getMillisInPhase() / 250.0);
            painter.drawBall(canvas, centerX, centerY, radius * breathe, GamePalette.RED);
            painter.drawCenteredText(canvas, "Espera…", centerX, centerY, 22, GamePalette.WHITE);
        } else if (phase == ReactGame.Phase.GO) {
            float pop = Math.min(1f, game.getMillisInPhase() / 80f);
            painter.fillCircle(canvas, centerX, centerY, radius * (1.05f + 0.15f * pop), GamePalette.withAlpha(GamePalette.GREEN, 60));
            painter.drawBall(canvas, centerX, centerY, radius, GamePalette.GREEN);
            painter.drawCenteredText(canvas, "¡YA!", centerX, centerY, 34, GamePalette.WHITE);
        } else {
            drawResult(canvas, painter, centerX, centerY, radius);
        }
        drawRoundDots(canvas, painter, centerX, centerY + radius + painter.dp(24));
    }

    private void drawResult(Canvas canvas, GamePainter painter, float centerX, float centerY, float radius) {
        ReactGame.Outcome outcome = game.getLastOutcome();
        int color = outcome == ReactGame.Outcome.ON_TIME ? GamePalette.PURPLE : GamePalette.SURFACE_LIGHT;
        painter.drawBall(canvas, centerX, centerY, radius, color);
        if (outcome == ReactGame.Outcome.ON_TIME) {
            painter.drawCenteredText(canvas, game.getLastReactionMillis() + " ms", centerX, centerY - painter.dp(8), 30, GamePalette.WHITE);
            painter.drawCenteredText(canvas, "+" + Math.max(0, 700 - game.getLastReactionMillis()), centerX, centerY + painter.dp(22), 15, GamePalette.GOLD);
        } else if (outcome == ReactGame.Outcome.TOO_EARLY) {
            painter.drawCenteredText(canvas, "¡Demasiado pronto!", centerX, centerY, 17, GamePalette.WHITE);
        } else {
            painter.drawCenteredText(canvas, "¡Muy lento!", centerX, centerY, 19, GamePalette.WHITE);
        }
    }

    /** Un punto por ronda: relleno las ya jugadas y resaltado el de la ronda actual. */
    private void drawRoundDots(Canvas canvas, GamePainter painter, float centerX, float y) {
        float spacing = painter.dp(18);
        float startX = centerX - spacing * (ReactGame.TOTAL_ROUNDS - 1) / 2;
        int current = game.getRoundNumber();
        for (int index = 1; index <= ReactGame.TOTAL_ROUNDS; index++) {
            float x = startX + (index - 1) * spacing;
            if (index < current || (index == current && game.getPhase() == ReactGame.Phase.RESULT)) {
                painter.fillCircle(canvas, x, y, painter.dp(5), GamePalette.PURPLE_LIGHT);
            } else {
                painter.strokeCircle(canvas, x, y, painter.dp(5), index == current ? GamePalette.WHITE : GamePalette.TEXT_FAINT, painter.dp(2));
            }
        }
        long average = game.getAverageReactionMillis();
        if (average > 0) {
            painter.drawCenteredText(canvas, "Media: " + average + " ms", centerX, y + painter.dp(22), 12, GamePalette.TEXT_DIM);
        }
    }
}
