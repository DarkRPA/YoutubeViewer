package com.eryos.youtuberviewer.ui.game.core;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * Utilidades de dibujo compartidas por todos los minijuegos para que tengan el mismo estilo:
 * fondos con degradado, piezas redondeadas con sombra suave y brillo, bolas con reflejo y texto con sombra.
 */
public class GamePainter {

    private final float density;
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint backgroundPaint = new Paint();
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF scratchRect = new RectF();
    private final Path scratchPath = new Path();
    private float backgroundWidth;
    private float backgroundHeight;

    public GamePainter(float density) {
        this.density = density;
        strokePaint.setStyle(Paint.Style.STROKE);
        shadowPaint.setColor(GamePalette.SHADOW);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        dotPaint.setColor(0x0FFFFFFF);
    }

    /** @return Píxeles equivalentes a esos dp */
    public float dp(float value) {
        return value * density;
    }

    // ---------------------------------------------------------------- Fondo

    /**
     * Fondo común: degradado morado oscuro con una retícula de puntos muy tenue que da profundidad.
     */
    public void drawBackground(Canvas canvas, float width, float height) {
        if (width != backgroundWidth || height != backgroundHeight) {
            backgroundWidth = width;
            backgroundHeight = height;
            backgroundPaint.setShader(new LinearGradient(0, 0, 0, height,
                    GamePalette.BACKGROUND_TOP, GamePalette.BACKGROUND_BOTTOM, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, width, height, backgroundPaint);
        float spacing = dp(22);
        float radius = dp(1.2f);
        for (float y = spacing / 2; y < height; y += spacing) {
            for (float x = spacing / 2; x < width; x += spacing) canvas.drawCircle(x, y, radius, dotPaint);
        }
    }

    // ---------------------------------------------------------------- Piezas

    /**
     * Rectángulo redondeado con sombra, degradado vertical y un brillo en la parte superior.
     */
    public void drawBlock(Canvas canvas, RectF bounds, float cornerRadius, int color) {
        scratchRect.set(bounds);
        scratchRect.offset(0, dp(3));
        canvas.drawRoundRect(scratchRect, cornerRadius, cornerRadius, shadowPaint);

        // Con degradado la opacidad del Paint también se aplica: debe ser total
        fillPaint.setColor(0xFF000000);
        fillPaint.setShader(new LinearGradient(0, bounds.top, 0, bounds.bottom,
                GamePalette.lighten(color, 0.18f), GamePalette.darken(color, 0.22f), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, fillPaint);
        fillPaint.setShader(null);

        // Brillo: una franja clara en el tercio superior
        float inset = Math.min(dp(3), bounds.width() / 6);
        scratchRect.set(bounds.left + inset, bounds.top + inset, bounds.right - inset,
                bounds.top + Math.max(inset * 2, bounds.height() * 0.32f));
        fillPaint.setColor(0x26FFFFFF);
        float innerRadius = Math.max(0, cornerRadius - inset);
        canvas.drawRoundRect(scratchRect, innerRadius, innerRadius, fillPaint);
    }

    /** Rectángulo redondeado plano (sin sombra ni brillo), con la opacidad incluida en el color. */
    public void fillRoundRect(Canvas canvas, RectF bounds, float cornerRadius, int color) {
        fillPaint.setShader(null);
        fillPaint.setColor(color);
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, fillPaint);
    }

    /** Contorno de un rectángulo redondeado. */
    public void strokeRoundRect(Canvas canvas, RectF bounds, float cornerRadius, int color, float strokeWidthPx) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(strokeWidthPx);
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, strokePaint);
    }

    /**
     * Bola con sombra en el suelo virtual y reflejo (degradado radial desplazado hacia arriba a la izquierda).
     */
    public void drawBall(Canvas canvas, float centerX, float centerY, float radius, int color) {
        canvas.drawCircle(centerX, centerY + dp(3), radius, shadowPaint);
        fillPaint.setColor(0xFF000000);
        fillPaint.setShader(new RadialGradient(centerX - radius * 0.35f, centerY - radius * 0.35f, radius * 1.4f,
                GamePalette.lighten(color, 0.55f), GamePalette.darken(color, 0.25f), Shader.TileMode.CLAMP));
        canvas.drawCircle(centerX, centerY, radius, fillPaint);
        fillPaint.setShader(null);
    }

    /** Círculo plano. */
    public void fillCircle(Canvas canvas, float centerX, float centerY, float radius, int color) {
        fillPaint.setShader(null);
        fillPaint.setColor(color);
        canvas.drawCircle(centerX, centerY, radius, fillPaint);
    }

    /** Contorno de un círculo. */
    public void strokeCircle(Canvas canvas, float centerX, float centerY, float radius, int color, float strokeWidthPx) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(strokeWidthPx);
        canvas.drawCircle(centerX, centerY, radius, strokePaint);
    }

    /** Línea con extremos redondeados. */
    public void drawLine(Canvas canvas, float startX, float startY, float endX, float endY, int color, float widthPx) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(widthPx);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(startX, startY, endX, endY, strokePaint);
        strokePaint.setStrokeCap(Paint.Cap.BUTT);
    }

    /**
     * Arco con extremos redondeados.
     * @param startDegrees Ángulo inicial (0 = derecha, sentido horario)
     * @param sweepDegrees Amplitud
     */
    public void drawArc(Canvas canvas, float centerX, float centerY, float radius, float startDegrees, float sweepDegrees,
                        int color, float widthPx) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(widthPx);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        scratchRect.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius);
        canvas.drawArc(scratchRect, startDegrees, sweepDegrees, false, strokePaint);
        strokePaint.setStrokeCap(Paint.Cap.BUTT);
    }

    /** Polígono relleno a partir de pares de coordenadas {x0, y0, x1, y1…}. */
    public void fillPolygon(Canvas canvas, float[] points, int color) {
        scratchPath.reset();
        scratchPath.moveTo(points[0], points[1]);
        for (int index = 2; index < points.length; index += 2) scratchPath.lineTo(points[index], points[index + 1]);
        scratchPath.close();
        fillPaint.setShader(null);
        fillPaint.setColor(color);
        canvas.drawPath(scratchPath, fillPaint);
    }

    /** Partículas de explosión del juego, que se desvanecen y encogen con la edad. */
    public void drawParticles(Canvas canvas, ParticleSystem particles) {
        fillPaint.setShader(null);
        for (ParticleSystem.Particle particle : particles.getParticles()) {
            float remaining = particle.getRemainingFraction();
            fillPaint.setColor(GamePalette.withAlpha(particle.color, (int) (255 * remaining)));
            canvas.drawCircle(particle.x, particle.y, particle.radius * (0.4f + 0.6f * remaining), fillPaint);
        }
    }

    // ---------------------------------------------------------------- Texto

    /**
     * Texto en negrita con una sombra suave debajo para que se lea sobre cualquier fondo.
     * @param sizeDp Tamaño en dp
     * @param align Alineación respecto a {@code x}
     */
    public void drawText(Canvas canvas, String text, float x, float baselineY, float sizeDp, int color, Paint.Align align) {
        textPaint.setTextSize(dp(sizeDp));
        textPaint.setTextAlign(align);
        textPaint.setColor(GamePalette.withAlpha(0xFF000000, (color >>> 24) / 2));
        canvas.drawText(text, x, baselineY + dp(1.5f), textPaint);
        textPaint.setColor(color);
        canvas.drawText(text, x, baselineY, textPaint);
    }

    /** Texto centrado verticalmente en {@code centerY}. */
    public void drawCenteredText(Canvas canvas, String text, float centerX, float centerY, float sizeDp, int color) {
        textPaint.setTextSize(dp(sizeDp));
        float baseline = centerY - (textPaint.descent() + textPaint.ascent()) / 2;
        drawText(canvas, text, centerX, baseline, sizeDp, color, Paint.Align.CENTER);
    }

    /** @return Ancho en píxeles que ocuparía el texto con ese tamaño */
    public float measureText(String text, float sizeDp) {
        textPaint.setTextSize(dp(sizeDp));
        return textPaint.measureText(text);
    }

    /**
     * Botón redondeado con texto centrado.
     */
    public void drawButton(Canvas canvas, RectF bounds, String label, int color, float textSizeDp) {
        drawBlock(canvas, bounds, bounds.height() / 2, color);
        drawCenteredText(canvas, label, bounds.centerX(), bounds.centerY(), textSizeDp, GamePalette.WHITE);
    }
}
