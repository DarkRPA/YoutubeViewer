package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Memoria de colores": cuatro botones apagados que se encienden con un halo, el estado ("Mira…" /
 * "¡Tu turno!") en el centro y el progreso de la secuencia.
 */
public class ColorMemoryRenderer implements MiniGameRenderer {

    private final ColorMemoryGame game;
    private final RectF bounds = new RectF();
    private final RectF glow = new RectF();

    public ColorMemoryRenderer(ColorMemoryGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        GameRect[] pads = game.getPads();
        for (int index = 0; index < pads.length; index++) {
            GameRect pad = pads[index];
            bounds.set(pad.left, pad.top, pad.right, pad.bottom);
            int color = ColorMemoryGame.PAD_COLORS[index];
            boolean lit = index == game.getLitPad();
            if (lit) {
                glow.set(bounds);
                glow.inset(-painter.dp(6), -painter.dp(6));
                painter.fillRoundRect(canvas, glow, painter.dp(28), GamePalette.withAlpha(color, 110));
                painter.drawBlock(canvas, bounds, painter.dp(24), GamePalette.lighten(color, 0.25f));
            } else {
                painter.drawBlock(canvas, bounds, painter.dp(24), GamePalette.darken(color, 0.55f));
            }
            if (game.isOver() && index == game.getExpectedPad()) {
                painter.strokeRoundRect(canvas, bounds, painter.dp(24), GamePalette.WHITE, painter.dp(4));
            }
            if (game.isOver() && index == game.getWrongPad()) {
                painter.drawCenteredText(canvas, "✗", bounds.centerX(), bounds.centerY(), 40, GamePalette.WHITE);
            }
        }
        drawCenterBadge(canvas, painter, pads);
    }

    /** Círculo central con el estado y "aciertos / longitud". */
    private void drawCenterBadge(Canvas canvas, GamePainter painter, GameRect[] pads) {
        float centerX = (pads[0].left + pads[3].right) / 2;
        float centerY = (pads[0].top + pads[3].bottom) / 2;
        float radius = pads[0].width() * 0.32f;
        painter.drawBall(canvas, centerX, centerY, radius, GamePalette.SURFACE);
        if (game.getPhase() == ColorMemoryGame.Phase.INPUT && !game.isOver()) {
            painter.drawArc(canvas, centerX, centerY, radius * 0.88f, -90f, 360f * game.getInputTimeRemainingFraction(),
                    GamePalette.PURPLE_LIGHT, painter.dp(3));
        }
        boolean showing = game.getPhase() == ColorMemoryGame.Phase.SHOWING;
        painter.drawCenteredText(canvas, showing ? "Mira…" : "¡Tú!", centerX, centerY - radius * 0.2f, 15, GamePalette.WHITE);
        String progress = (showing ? 0 : game.getInputIndex()) + "/" + game.getSequence().size();
        painter.drawCenteredText(canvas, progress, centerX, centerY + radius * 0.35f, 12, GamePalette.TEXT_DIM);
    }
}
