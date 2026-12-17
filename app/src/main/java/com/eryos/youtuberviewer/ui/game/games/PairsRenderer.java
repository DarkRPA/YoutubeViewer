package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Parejas": cartas con reverso morado y un "?" que giran (se estrechan y se ensanchan) al darse la vuelta,
 * con su símbolo de color; las emparejadas quedan atenuadas con un borde.
 */
public class PairsRenderer implements MiniGameRenderer {

    private static final long FLIP_MILLIS = 180;

    private final PairsGame game;
    private final RectF bounds = new RectF();

    public PairsRenderer(PairsGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        for (PairsGame.Card card : game.getCards()) drawCard(canvas, painter, card);
    }

    private void drawCard(Canvas canvas, GamePainter painter, PairsGame.Card card) {
        // Giro: durante la primera mitad se ve la cara anterior estrechándose y después la nueva ensanchándose
        float progress = Math.min(1f, (game.getElapsedMillis() - card.flippedAtMillis) / (float) FLIP_MILLIS);
        boolean showingFace = progress < 0.5f ? !card.faceUp : card.faceUp;
        float scaleX = Math.abs(1f - progress * 2f);
        scaleX = Math.max(0.05f, progress >= 1f ? 1f : scaleX);

        canvas.save();
        canvas.scale(scaleX, 1f, card.bounds.centerX(), card.bounds.centerY());
        bounds.set(card.bounds.left, card.bounds.top, card.bounds.right, card.bounds.bottom);
        float corner = painter.dp(10);
        if (!showingFace) {
            painter.drawBlock(canvas, bounds, corner, GamePalette.PURPLE);
            painter.strokeRoundRect(canvas, bounds, corner, GamePalette.withAlpha(GamePalette.WHITE, 60), painter.dp(2));
            painter.drawCenteredText(canvas, "?", bounds.centerX(), bounds.centerY(), bounds.height() / painter.dp(1) * 0.35f,
                    GamePalette.withAlpha(GamePalette.WHITE, 170));
        } else {
            painter.drawBlock(canvas, bounds, corner, card.matched ? 0xFF2A2440 : 0xFFF5F3FF);
            int color = PairsSymbols.colorOf(card.symbol);
            if (card.matched) painter.strokeRoundRect(canvas, bounds, corner, GamePalette.withAlpha(color, 200), painter.dp(2));
            drawSymbol(canvas, painter, card.symbol, bounds.centerX(), bounds.centerY(), bounds.width() * 0.3f,
                    card.matched ? GamePalette.withAlpha(color, 170) : color);
        }
        canvas.restore();
    }

    private void drawSymbol(Canvas canvas, GamePainter painter, int symbol, float x, float y, float size, int color) {
        if (symbol == 0) {
            painter.fillCircle(canvas, x, y, size, color);
        } else if (symbol == 1) {
            bounds.set(x - size * 0.85f, y - size * 0.85f, x + size * 0.85f, y + size * 0.85f);
            painter.fillRoundRect(canvas, bounds, size * 0.2f, color);
        } else if (symbol == 2) {
            painter.fillPolygon(canvas, new float[]{x, y - size, x + size, y + size * 0.8f, x - size, y + size * 0.8f}, color);
        } else if (symbol == 3) {
            painter.fillPolygon(canvas, starPoints(x, y, size), color);
        } else if (symbol == 4) {
            painter.fillPolygon(canvas, new float[]{x, y - size * 1.1f, x + size * 0.8f, y, x, y + size * 1.1f, x - size * 0.8f, y}, color);
        } else {
            painter.drawCenteredText(canvas, "♥", x, y, size * 2.4f / painter.dp(1), color);
        }
    }

    private float[] starPoints(float x, float y, float size) {
        float[] points = new float[20];
        for (int index = 0; index < 10; index++) {
            double angle = Math.toRadians(-90 + index * 36);
            float radius = index % 2 == 0 ? size * 1.1f : size * 0.45f;
            points[index * 2] = x + (float) Math.cos(angle) * radius;
            points[index * 2 + 1] = y + (float) Math.sin(angle) * radius;
        }
        return points;
    }
}
