package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Cálculo rápido": la operación en una tarjeta que destella en verde o rojo tras responder, la racha y los
 * botones "Sí" y "No".
 */
public class MathsRenderer implements MiniGameRenderer {

    private final MathsGame game;
    private final RectF bounds = new RectF();

    public MathsRenderer(MathsGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        GameRect yes = game.getYesButton();
        float cardBottom = yes.top - painter.dp(16);
        float cardHeight = Math.min(cardBottom - painter.dp(12), painter.dp(130));
        float cardTop = (cardBottom - cardHeight) / 2 + painter.dp(6);
        bounds.set(painter.dp(16), cardTop, game.getWidth() - painter.dp(16), cardTop + cardHeight);

        int cardColor = GamePalette.SURFACE;
        long sinceAnswer = game.getMillisSinceAnswer();
        if (sinceAnswer < 250) {
            int flash = game.wasLastAnswerRight() ? GamePalette.GREEN : GamePalette.RED;
            cardColor = GamePalette.blend(flash, GamePalette.SURFACE, sinceAnswer / 250f);
        }
        painter.drawBlock(canvas, bounds, painter.dp(18), cardColor);
        float textSize = Math.min(38, bounds.width() / painter.dp(1) / Math.max(6, game.getQuestionText().length()) * 1.7f);
        painter.drawCenteredText(canvas, game.getQuestionText(), bounds.centerX(), bounds.centerY(), textSize, GamePalette.WHITE);
        if (game.getStreak() >= 2) {
            painter.drawCenteredText(canvas, "Racha ×" + game.getStreak(), bounds.centerX(), bounds.bottom - painter.dp(14), 12, GamePalette.GOLD);
        }

        drawAnswerButton(canvas, painter, yes, "Sí ✓", GamePalette.GREEN);
        drawAnswerButton(canvas, painter, game.getNoButton(), "No ✗", GamePalette.RED);
    }

    private void drawAnswerButton(Canvas canvas, GamePainter painter, GameRect button, String label, int color) {
        bounds.set(button.left, button.top, button.right, button.bottom);
        painter.drawBlock(canvas, bounds, painter.dp(18), color);
        painter.drawCenteredText(canvas, label, bounds.centerX(), bounds.centerY(), 24, GamePalette.WHITE);
    }
}
