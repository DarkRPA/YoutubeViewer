package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Rebote": suelo, línea roja que destella al acertar, sombra de la pelota que crece al acercarse al suelo
 * y la cadena actual encima de la pelota.
 */
public class BounceRenderer implements MiniGameRenderer {

    private final BounceGame game;
    private final RectF bounds = new RectF();
    private final RectF glow = new RectF();

    public BounceRenderer(BounceGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        float floorY = game.getFloorY();
        float lineThickness = painter.dp(10);
        bounds.set(painter.dp(8), floorY, game.getWidth() - painter.dp(8), floorY + lineThickness);
        painter.drawBlock(canvas, bounds, lineThickness / 2, GamePalette.SURFACE_LIGHT);

        float halfLine = game.getLineWidth() / 2;
        long sinceLanding = game.getMillisSinceLanding();
        boolean flashing = game.wasLastLandingHit() && sinceLanding < 250;
        bounds.set(game.getLineCenterX() - halfLine, floorY - painter.dp(2), game.getLineCenterX() + halfLine,
                floorY + lineThickness + painter.dp(2));
        if (flashing) {
            glow.set(bounds);
            glow.inset(-painter.dp(8), -painter.dp(8));
            painter.fillRoundRect(canvas, glow, glow.height() / 2, GamePalette.withAlpha(GamePalette.RED, 90));
        }
        painter.drawBlock(canvas, bounds, bounds.height() / 2, flashing ? GamePalette.lighten(GamePalette.RED, 0.3f) : GamePalette.RED);

        float radius = game.getBallRadius();
        float distanceToFloor = Math.max(0, floorY - (game.getBallY() + radius));
        float shadowScale = Math.max(0.3f, 1f - distanceToFloor / game.getHeight());
        bounds.set(game.getBallX() - radius * shadowScale, floorY - painter.dp(3),
                game.getBallX() + radius * shadowScale, floorY + painter.dp(3));
        painter.fillRoundRect(canvas, bounds, painter.dp(3), GamePalette.withAlpha(0xFF000000, (int) (120 * shadowScale)));

        // La pelota se aplasta un instante al botar
        float squash = sinceLanding < 120 ? 1f - 0.25f * (1f - sinceLanding / 120f) : 1f;
        canvas.save();
        canvas.scale(1f / squash, squash, game.getBallX(), game.getBallY() + radius);
        painter.drawBall(canvas, game.getBallX(), game.getBallY(), radius, GamePalette.PURPLE_LIGHT);
        canvas.restore();

        if (game.getChain() > 0) {
            painter.drawCenteredText(canvas, "×" + game.getChain(), game.getBallX(), game.getBallY() - radius - painter.dp(14),
                    16, GamePalette.GOLD);
        }
    }
}
