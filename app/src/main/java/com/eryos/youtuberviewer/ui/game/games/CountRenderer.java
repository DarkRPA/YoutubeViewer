package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Cuenta": los círculos durante la muestra (con una barra del tiempo que queda), la pregunta con las cuatro
 * opciones y, tras responder, la correcta en verde y la equivocada en rojo.
 */
public class CountRenderer implements MiniGameRenderer {

    private final CountGame game;
    private final RectF bounds = new RectF();

    public CountRenderer(CountGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        painter.drawText(canvas, "Ronda " + game.getRoundNumber() + "/" + CountGame.TOTAL_ROUNDS, game.getWidth() / 2,
                painter.dp(16), 12, GamePalette.TEXT_DIM, android.graphics.Paint.Align.CENTER);
        if (game.getPhase() == CountGame.Phase.SHOW) {
            drawDots(canvas, painter);
            return;
        }
        GameRect[] buttons = game.getOptionButtons();
        painter.drawCenteredText(canvas, "¿Cuántos morados había?", game.getWidth() / 2, buttons[0].top - painter.dp(28), 17,
                GamePalette.WHITE);
        boolean feedback = game.getPhase() == CountGame.Phase.FEEDBACK;
        if (!feedback) drawTimeBar(canvas, painter, game.getAnswerRemainingFraction(), GamePalette.GOLD);
        int correct = game.getCorrectOptionIndex();
        for (int index = 0; index < buttons.length; index++) {
            GameRect button = buttons[index];
            bounds.set(button.left, button.top, button.right, button.bottom);
            int color = GamePalette.SURFACE_LIGHT;
            if (feedback && index == correct) color = GamePalette.GREEN;
            else if (feedback && index == game.getChosenOption()) color = GamePalette.RED;
            painter.drawBlock(canvas, bounds, painter.dp(14), color);
            painter.drawCenteredText(canvas, String.valueOf(game.getOptions()[index]), bounds.centerX(), bounds.centerY(),
                    Math.min(30, bounds.height() / painter.dp(1) * 0.45f), GamePalette.WHITE);
        }
    }

    private void drawDots(Canvas canvas, GamePainter painter) {
        float radius = game.getDotRadius();
        for (CountGame.Dot dot : game.getDots()) {
            painter.drawBall(canvas, dot.x, dot.y, radius, dot.isTarget ? GamePalette.PURPLE : GamePalette.GOLD);
        }
        drawTimeBar(canvas, painter, game.getShowRemainingFraction(), GamePalette.PURPLE_LIGHT);
    }

    /** Barra fina en la parte inferior con la fracción de tiempo que queda. */
    private void drawTimeBar(Canvas canvas, GamePainter painter, float fraction, int color) {
        float barWidth = game.getWidth() * 0.5f;
        bounds.set((game.getWidth() - barWidth) / 2, game.getHeight() - painter.dp(8), (game.getWidth() + barWidth) / 2,
                game.getHeight() - painter.dp(4));
        painter.fillRoundRect(canvas, bounds, painter.dp(2), 0x33FFFFFF);
        bounds.right = bounds.left + barWidth * fraction;
        painter.fillRoundRect(canvas, bounds, painter.dp(2), color);
    }
}
