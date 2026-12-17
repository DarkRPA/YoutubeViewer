package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

/**
 * Dibuja "Cuchillos": tronco con anillos que gira, cuchillos clavados, el que vuela, el preparado abajo y una
 * fila de iconos con los que quedan.
 */
public class KnivesRenderer implements MiniGameRenderer {

    private static final int WOOD_LIGHT = 0xFFD97706;
    private static final int WOOD_DARK = 0xFF92400E;
    private static final int BLADE_COLOR = 0xFFE5E7EB;
    private static final int HANDLE_COLOR = 0xFF7C3AED;

    private final KnivesGame game;
    private final RectF bounds = new RectF();

    public KnivesRenderer(KnivesGame game) {
        this.game = game;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        float centerX = game.getWidth() / 2;
        float centerY = game.getLogCenterY();
        float radius = game.getLogRadius();
        float knifeLength = game.getKnifeLength();

        if (!game.isBreakingLevel()) {
            canvas.save();
            canvas.rotate(game.getLogRotationDegrees(), centerX, centerY);
            for (Float angle : game.getStuckKnives()) {
                canvas.save();
                // Cuchillo clavado: la punta entra un poco en el tronco y el mango queda hacia fuera
                canvas.rotate(angle - 90f, centerX, centerY);
                drawKnife(canvas, painter, centerX, centerY + radius - knifeLength * 0.18f, knifeLength);
                canvas.restore();
            }
            drawLog(canvas, painter, centerX, centerY, radius);
            canvas.restore();
        } else {
            drawBrokenLog(canvas, painter, centerX, centerY, radius);
        }

        if (game.isKnifeFlying()) drawKnife(canvas, painter, centerX, game.getFlyingKnifeTipY(), knifeLength);
        if (game.isBouncing()) {
            canvas.save();
            float fall = Math.min(1f, game.getMillisSinceHit() / 600f);
            canvas.rotate(200f * fall, game.getBounceX(), game.getBounceY() + knifeLength / 2);
            drawKnife(canvas, painter, game.getBounceX() + fall * knifeLength, game.getBounceY() + fall * knifeLength * 2, knifeLength);
            canvas.restore();
        }
        if (!game.isKnifeFlying() && !game.isOver() && !game.isBreakingLevel()) {
            drawKnife(canvas, painter, centerX, game.getKnifeRestTipY(), knifeLength);
        }
        drawRemainingKnives(canvas, painter);
        painter.drawText(canvas, "Nivel " + game.getLevel(), painter.dp(14), painter.dp(18), 13, GamePalette.TEXT_DIM,
                android.graphics.Paint.Align.LEFT);
    }

    /**
     * Pausa entre niveles: cuatro trozos del tronco se separan girando y se desvanecen, con el aviso de nivel superado.
     */
    private void drawBrokenLog(Canvas canvas, GamePainter painter, float centerX, float centerY, float radius) {
        float progress = game.getLevelBreakProgress();
        int alpha = (int) (255 * (1f - progress));
        float spread = radius * 0.9f * progress;
        for (int piece = 0; piece < 4; piece++) {
            double direction = Math.toRadians(45 + piece * 90);
            float pieceX = centerX + (float) Math.cos(direction) * spread;
            float pieceY = centerY + (float) Math.sin(direction) * spread + radius * progress * progress;
            canvas.save();
            canvas.rotate(piece * 90f + progress * (piece % 2 == 0 ? 50f : -50f), pieceX, pieceY);
            painter.fillPolygon(canvas, new float[]{pieceX, pieceY, pieceX + radius * 0.75f, pieceY,
                    pieceX + radius * 0.53f, pieceY + radius * 0.53f, pieceX, pieceY + radius * 0.75f},
                    GamePalette.withAlpha(WOOD_LIGHT, alpha));
            canvas.restore();
        }
        painter.drawCenteredText(canvas, "¡Nivel " + game.getLevel() + " superado!", centerX, centerY, 20, GamePalette.GOLD);
    }

    private void drawLog(Canvas canvas, GamePainter painter, float centerX, float centerY, float radius) {
        painter.drawBall(canvas, centerX, centerY, radius, WOOD_LIGHT);
        for (int ring = 1; ring <= 3; ring++) {
            painter.strokeCircle(canvas, centerX, centerY, radius * ring / 4f, GamePalette.withAlpha(WOOD_DARK, 150), painter.dp(2));
        }
        // Marca para que se note el giro
        bounds.set(centerX - radius * 0.06f, centerY - radius * 0.9f, centerX + radius * 0.06f, centerY - radius * 0.55f);
        painter.fillRoundRect(canvas, bounds, radius * 0.06f, GamePalette.withAlpha(WOOD_DARK, 200));
    }

    /**
     * Cuchillo vertical con la punta arriba en {@code tipY}: hoja triangular con filo claro y mango redondeado.
     */
    private void drawKnife(Canvas canvas, GamePainter painter, float centerX, float tipY, float length) {
        float bladeLength = length * 0.6f;
        float halfWidth = length * 0.075f;
        painter.fillPolygon(canvas, new float[]{
                centerX, tipY,
                centerX + halfWidth, tipY + bladeLength * 0.25f,
                centerX + halfWidth, tipY + bladeLength,
                centerX - halfWidth, tipY + bladeLength,
                centerX - halfWidth, tipY + bladeLength * 0.25f}, BLADE_COLOR);
        painter.fillPolygon(canvas, new float[]{
                centerX, tipY,
                centerX + halfWidth, tipY + bladeLength * 0.25f,
                centerX + halfWidth, tipY + bladeLength,
                centerX, tipY + bladeLength}, 0xFFFFFFFF);
        bounds.set(centerX - halfWidth * 1.6f, tipY + bladeLength - length * 0.02f, centerX + halfWidth * 1.6f, tipY + bladeLength + length * 0.06f);
        painter.fillRoundRect(canvas, bounds, halfWidth * 0.5f, GamePalette.GOLD);
        bounds.set(centerX - halfWidth * 1.1f, tipY + bladeLength + length * 0.05f, centerX + halfWidth * 1.1f, tipY + length);
        painter.drawBlock(canvas, bounds, halfWidth, HANDLE_COLOR);
    }

    /** Iconos pequeños en la esquina inferior izquierda con los cuchillos que quedan. */
    private void drawRemainingKnives(Canvas canvas, GamePainter painter) {
        float iconLength = painter.dp(22);
        float x = painter.dp(16);
        float bottom = game.getHeight() - painter.dp(10);
        for (int index = 0; index < game.getKnivesLeft(); index++) {
            float tipY = bottom - iconLength - index * (iconLength * 0.45f);
            if (tipY < game.getLogCenterY() + game.getLogRadius()) break;
            canvas.save();
            canvas.rotate(-90f, x + iconLength / 2, tipY + iconLength / 2);
            drawKnife(canvas, painter, x + iconLength / 2, tipY, iconLength);
            canvas.restore();
        }
    }
}
