package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Al centro" como un medidor semicircular: pista gris, zona verde con su centro dorado, aguja con
 * contrapeso y el resultado del último toque.
 */
public class OnTimeRenderer implements MiniGameRenderer {

    private final OnTimeGame game;

    public OnTimeRenderer(OnTimeGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        float radius = Math.min(game.getWidth() * 0.42f, game.getHeight() * 0.62f);
        float centerX = game.getWidth() / 2;
        float centerY = game.getHeight() * 0.5f + radius * 0.45f;
        float track = Math.max(painter.dp(14), radius * 0.14f);

        painter.drawArc(canvas, centerX, centerY, radius, 180f, 180f, GamePalette.SURFACE_LIGHT, track);
        float zoneStart = 180f + (game.getZoneCenter() - game.getZoneWidth() / 2) * 180f;
        painter.drawArc(canvas, centerX, centerY, radius, zoneStart, game.getZoneWidth() * 180f, GamePalette.GREEN, track);
        float perfectWidth = game.getZoneWidth() * 0.2f;
        painter.drawArc(canvas, centerX, centerY, radius, 180f + (game.getZoneCenter() - perfectWidth / 2) * 180f,
                Math.max(1.5f, perfectWidth * 180f), GamePalette.GOLD, track);

        double needleAngle = Math.toRadians(180 + game.getNeedlePosition() * 180);
        float tipX = centerX + (float) Math.cos(needleAngle) * (radius + track * 0.3f);
        float tipY = centerY + (float) Math.sin(needleAngle) * (radius + track * 0.3f);
        painter.drawLine(canvas, centerX, centerY, tipX, tipY, GamePalette.WHITE, painter.dp(5));
        painter.drawBall(canvas, centerX, centerY, painter.dp(14), GamePalette.PURPLE);

        drawFeedback(canvas, painter, centerX, centerY - radius * 0.4f);
    }

    private void drawFeedback(Canvas canvas, GamePainter painter, float x, float y) {
        long sinceTap = game.getMillisSinceTap();
        if (sinceTap > 700) return;
        int alpha = (int) (255 * (1f - sinceTap / 700f));
        String text;
        int color;
        if (!game.wasLastTapHit()) {
            text = "¡Fallo!";
            color = GamePalette.RED;
        } else if (game.wasLastTapPerfect()) {
            text = "¡PERFECTO!";
            color = GamePalette.GOLD;
        } else {
            text = "¡Bien!";
            color = GamePalette.GREEN;
        }
        painter.drawCenteredText(canvas, text, x, y - sinceTap * 0.03f, 22, GamePalette.withAlpha(color, alpha));
    }
}
