package com.eryos.youtuberviewer.ui.game.games;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;

import com.eryos.youtuberviewer.ui.game.AdSmashGame;
import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

import java.util.Random;

/**
 * Dibuja "Caza-anuncios": anuncios con el color de su tipo, partículas, zigzag del modo errático y, arriba,
 * el nivel, el combo y el aviso del modo errático.
 */
public class AdSmashRenderer implements MiniGameRenderer {

    private final AdSmashMiniGame miniGame;
    private final Random jitterRandom = new Random();
    private final RectF adBounds = new RectF();

    public AdSmashRenderer(AdSmashMiniGame miniGame) {
        this.miniGame = miniGame;
    }

    @Override
    public void draw(Canvas canvas, GamePainter painter) {
        AdSmashGame game = miniGame.getAdSmashGame();
        drawParticles(canvas, painter, game);
        for (AdSmashGame.FallingAd ad : game.getAds()) drawAd(canvas, painter, ad);
        drawStatus(canvas, painter, game);
    }

    private void drawAd(Canvas canvas, GamePainter painter, AdSmashGame.FallingAd ad) {
        canvas.save();
        float jitter = ad.kind == AdSmashGame.AdKind.GLITCH ? (jitterRandom.nextFloat() - 0.5f) * painter.dp(4) : 0;
        canvas.translate(jitter, 0);
        canvas.rotate(ad.rotationDegrees, ad.centerX, ad.centerY);
        adBounds.set(ad.centerX - ad.width / 2, ad.centerY - ad.height / 2, ad.centerX + ad.width / 2, ad.centerY + ad.height / 2);
        float corner = painter.dp(12);
        painter.drawBlock(canvas, adBounds, corner, colorFor(ad.kind));
        if (ad.kind == AdSmashGame.AdKind.VIRUS) {
            // Borde parpadeante para que el anuncio malo se distinga de un vistazo
            int borderColor = (SystemClock.uptimeMillis() / 150) % 2 == 0 ? GamePalette.WHITE : 0xFF7F1D1D;
            painter.strokeRoundRect(canvas, adBounds, corner, borderColor, painter.dp(3));
        }
        float textSizeDp = ad.height * (ad.kind == AdSmashGame.AdKind.NORMAL ? 0.3f : 0.36f) / painter.dp(1);
        painter.drawCenteredText(canvas, labelFor(ad.kind), ad.centerX, ad.centerY, textSizeDp, GamePalette.WHITE);
        canvas.restore();
    }

    private void drawParticles(Canvas canvas, GamePainter painter, AdSmashGame game) {
        for (AdSmashGame.Particle particle : game.getParticles()) {
            float remaining = particle.getRemainingFraction();
            int color = particle.kind == AdSmashGame.AdKind.NORMAL
                    ? (particle.velocityX > 0 ? GamePalette.PURPLE_LIGHT : GamePalette.PINK)
                    : colorFor(particle.kind);
            painter.fillCircle(canvas, particle.x, particle.y, painter.dp(6) * remaining + painter.dp(2),
                    GamePalette.withAlpha(color, (int) (255 * remaining)));
        }
    }

    /** Nivel, combo y modo errático, centrados en la parte superior del área. */
    private void drawStatus(Canvas canvas, GamePainter painter, AdSmashGame game) {
        if (game.getState() != AdSmashGame.State.PLAYING) return;
        float centerX = miniGame.getWidth() / 2;
        float line = painter.dp(18);
        painter.drawText(canvas, "Nivel " + game.getLevel(), centerX, line, 13, GamePalette.TEXT_DIM, Paint.Align.CENTER);
        if (game.getComboMultiplier() > 1) {
            line += painter.dp(22);
            painter.drawText(canvas, "COMBO ×" + game.getComboMultiplier(), centerX, line, 18, GamePalette.GOLD, Paint.Align.CENTER);
        }
        if (game.isErratic()) {
            line += painter.dp(20);
            long secondsLeft = (game.getErraticRemainingMillis() + 999) / 1000;
            painter.drawText(canvas, "¡MODO ERRÁTICO! " + secondsLeft + " s", centerX, line, 13, GamePalette.CYAN, Paint.Align.CENTER);
        }
    }

    private int colorFor(AdSmashGame.AdKind kind) {
        if (kind == AdSmashGame.AdKind.GOLDEN) return GamePalette.GOLD;
        if (kind == AdSmashGame.AdKind.VIRUS) return GamePalette.RED;
        if (kind == AdSmashGame.AdKind.GLITCH) return GamePalette.CYAN;
        if (kind == AdSmashGame.AdKind.HEART) return 0xFFF9A8D4;
        return GamePalette.PURPLE;
    }

    private String labelFor(AdSmashGame.AdKind kind) {
        if (kind == AdSmashGame.AdKind.GOLDEN) return "×5";
        if (kind == AdSmashGame.AdKind.VIRUS) return "☠ VIRUS";
        if (kind == AdSmashGame.AdKind.GLITCH) return "GL!TCH";
        if (kind == AdSmashGame.AdKind.HEART) return "♥ +1";
        return "ANUNCIO";
    }
}
