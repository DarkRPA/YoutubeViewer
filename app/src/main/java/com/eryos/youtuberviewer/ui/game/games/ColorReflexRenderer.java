package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Reflejo de color": la palabra en grande con su tinta engañosa sobre una tarjeta y los cuatro botones de
 * color (sin texto).
 */
public class ColorReflexRenderer implements MiniGameRenderer {

    private final ColorReflexGame game;
    private final RectF bounds = new RectF();

    public ColorReflexRenderer(ColorReflexGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        GameRect[] buttons = game.getButtons();
        float cardBottom = buttons[0].top - painter.dp(14);
        float cardHeight = Math.min(cardBottom - painter.dp(10), painter.dp(120));
        float cardTop = Math.max(painter.dp(6), (cardBottom - cardHeight) / 2);
        bounds.set(buttons[0].left, cardTop, buttons[1].right, cardTop + cardHeight);
        int cardColor = 0xFFF5F3FF;
        long sinceAnswer = game.getMillisSinceAnswer();
        if (sinceAnswer < 250) {
            int flash = game.wasLastAnswerRight() ? GamePalette.GREEN : GamePalette.RED;
            cardColor = GamePalette.blend(flash, cardColor, sinceAnswer / 250f);
        }
        painter.drawBlock(canvas, bounds, painter.dp(18), cardColor);
        String word = ColorReflexGame.COLOR_NAMES[game.getWordIndex()];
        float textSize = Math.min(40, cardHeight / painter.dp(1) * 0.42f);
        painter.drawCenteredText(canvas, word, bounds.centerX(), bounds.centerY(), textSize,
                ColorReflexGame.COLOR_VALUES[game.getInkIndex()]);
        if (game.getStreak() >= 3) {
            painter.drawCenteredText(canvas, "Racha ×" + game.getStreak(), bounds.centerX(), bounds.bottom - painter.dp(12), 11,
                    GamePalette.PURPLE_DARK);
        }

        for (int index = 0; index < buttons.length; index++) {
            GameRect button = buttons[index];
            bounds.set(button.left, button.top, button.right, button.bottom);
            painter.drawBlock(canvas, bounds, painter.dp(16), ColorReflexGame.COLOR_VALUES[game.getButtonColors()[index]]);
        }
    }
}
