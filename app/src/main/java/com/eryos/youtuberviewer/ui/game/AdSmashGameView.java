package com.eryos.youtuberviewer.ui.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.eryos.youtuberviewer.R;

import java.util.Random;

/**
 * Dibuja y anima el minijuego {@link AdSmashGame} ("Caza-anuncios") con la paleta morada de la app.
 * La animación solo corre mientras la vista es visible y está en pantalla.
 */
public class AdSmashGameView extends View {

    private static final String PREFERENCES_NAME = "minigame";
    private static final String KEY_BEST_SCORE = "ad_smash_best_score";
    private static final long MAX_FRAME_DELTA_MILLIS = 50;

    private final AdSmashGame game = new AdSmashGame(new Random());
    private final SharedPreferences preferences;
    private final Paint adPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint adTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint particlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint backgroundPaint = new Paint();
    private final RectF adBounds = new RectF();
    private final int purple;
    private final int purpleSecondary;
    private final int pink;
    private final int gold = 0xFFFBBF24;
    private final float density;

    private long lastFrameAtMillis;
    private int bestScore;
    private boolean newRecordThisGame;

    public AdSmashGameView(Context context) {
        this(context, null);
    }

    public AdSmashGameView(Context context, AttributeSet attributes) {
        super(context, attributes);
        density = getResources().getDisplayMetrics().density;
        purple = ContextCompat.getColor(context, R.color.purple_primary);
        purpleSecondary = ContextCompat.getColor(context, R.color.purple_secondary);
        pink = ContextCompat.getColor(context, R.color.pink_accent);
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        bestScore = preferences.getInt(KEY_BEST_SCORE, 0);

        adTextPaint.setColor(0xFFFFFFFF);
        adTextPaint.setTextAlign(Paint.Align.CENTER);
        adTextPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        hudPaint.setColor(0xFFFFFFFF);
        hudPaint.setTextSize(20 * density);
        hudPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        titlePaint.setColor(0xFFFFFFFF);
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setTextSize(26 * density);
        titlePaint.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        subtitlePaint.setColor(0xCCFFFFFF);
        subtitlePaint.setTextAlign(Paint.Align.CENTER);
        subtitlePaint.setTextSize(14 * density);
    }

    /**
     * @return true si hay una partida en marcha (sirve para no interrumpir al jugador al terminar la carga)
     */
    public boolean isGameInProgress() {
        return game.getState() == AdSmashGame.State.PLAYING;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        backgroundPaint.setShader(new LinearGradient(0, 0, 0, height, 0xFF0F0B1A, 0xFF241446, Shader.TileMode.CLAMP));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN
                && event.getActionMasked() != MotionEvent.ACTION_POINTER_DOWN) {
            return true;
        }
        int pointerIndex = event.getActionIndex();
        AdSmashGame.State stateBeforeTap = game.getState();
        boolean smashed = game.tap(event.getX(pointerIndex), event.getY(pointerIndex), getWidth(), getHeight());
        if (smashed) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (stateBeforeTap == AdSmashGame.State.GAME_OVER) newRecordThisGame = false;
        lastFrameAtMillis = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) performClick();
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        advanceSimulation();

        canvas.drawRect(0, 0, getWidth(), getHeight(), backgroundPaint);
        drawParticles(canvas);
        drawAds(canvas);
        drawHud(canvas);
        drawStateMessage(canvas);

        boolean animating = game.getState() == AdSmashGame.State.PLAYING || !game.getParticles().isEmpty();
        if (animating && isShown()) postInvalidateOnAnimation();
    }

    private void advanceSimulation() {
        long now = SystemClock.uptimeMillis();
        long delta = lastFrameAtMillis == 0 ? 0 : Math.min(now - lastFrameAtMillis, MAX_FRAME_DELTA_MILLIS);
        lastFrameAtMillis = now;
        AdSmashGame.State stateBefore = game.getState();
        game.update(delta, getWidth(), getHeight());
        if (stateBefore == AdSmashGame.State.PLAYING && game.getState() == AdSmashGame.State.GAME_OVER) saveBestScore();
        if (game.getScore() > bestScore) {
            bestScore = game.getScore();
            newRecordThisGame = true;
        }
    }

    private void saveBestScore() {
        preferences.edit().putInt(KEY_BEST_SCORE, bestScore).apply();
    }

    private void drawAds(Canvas canvas) {
        for (AdSmashGame.FallingAd ad : game.getAds()) {
            canvas.save();
            canvas.rotate(ad.rotationDegrees, ad.centerX, ad.centerY);
            adBounds.set(ad.centerX - ad.width / 2, ad.centerY - ad.height / 2, ad.centerX + ad.width / 2, ad.centerY + ad.height / 2);
            int startColor = ad.golden ? gold : purple;
            int endColor = ad.golden ? 0xFFF59E0B : pink;
            adPaint.setShader(new LinearGradient(adBounds.left, adBounds.top, adBounds.right, adBounds.bottom,
                    startColor, endColor, Shader.TileMode.CLAMP));
            float corner = 12 * density;
            canvas.drawRoundRect(adBounds, corner, corner, adPaint);

            adTextPaint.setTextSize(ad.height * 0.3f);
            String label = ad.golden ? "×5" : "ANUNCIO";
            canvas.drawText(label, ad.centerX, ad.centerY + adTextPaint.getTextSize() * 0.35f, adTextPaint);
            canvas.restore();
        }
    }

    private void drawParticles(Canvas canvas) {
        for (AdSmashGame.Particle particle : game.getParticles()) {
            float remaining = particle.getRemainingFraction();
            particlePaint.setColor(particle.golden ? gold : (particle.velocityX > 0 ? purpleSecondary : pink));
            particlePaint.setAlpha((int) (255 * remaining));
            canvas.drawCircle(particle.x, particle.y, 6 * density * remaining + 2 * density, particlePaint);
        }
    }

    private void drawHud(Canvas canvas) {
        if (game.getState() == AdSmashGame.State.WAITING_FIRST_TAP) return;
        float margin = 16 * density;
        hudPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(String.valueOf(game.getScore()), margin, margin + hudPaint.getTextSize(), hudPaint);

        StringBuilder hearts = new StringBuilder();
        for (int index = 0; index < AdSmashGame.INITIAL_LIVES; index++) hearts.append(index < game.getLives() ? "♥" : "♡");
        hudPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(hearts.toString(), getWidth() - margin, margin + hudPaint.getTextSize(), hudPaint);

        if (game.getComboMultiplier() > 1 && game.getState() == AdSmashGame.State.PLAYING) {
            hudPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("COMBO ×" + game.getComboMultiplier(), getWidth() / 2f, margin + hudPaint.getTextSize(), hudPaint);
        }
    }

    private void drawStateMessage(Canvas canvas) {
        float centerX = getWidth() / 2f;
        float centerY = getHeight() / 2f;
        if (game.getState() == AdSmashGame.State.WAITING_FIRST_TAP) {
            canvas.drawText(getContext().getString(R.string.game_title), centerX, centerY - 12 * density, titlePaint);
            canvas.drawText(getContext().getString(R.string.game_instructions), centerX, centerY + 16 * density, subtitlePaint);
            canvas.drawText(getContext().getString(R.string.game_best_score, bestScore), centerX, centerY + 38 * density, subtitlePaint);
        } else if (game.getState() == AdSmashGame.State.GAME_OVER) {
            canvas.drawText(getContext().getString(R.string.game_over_title), centerX, centerY - 12 * density, titlePaint);
            String summary = getContext().getString(newRecordThisGame ? R.string.game_over_new_record : R.string.game_over_score,
                    game.getScore(), bestScore);
            canvas.drawText(summary, centerX, centerY + 16 * density, subtitlePaint);
            canvas.drawText(getContext().getString(R.string.game_retry), centerX, centerY + 38 * density, subtitlePaint);
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        lastFrameAtMillis = 0;
        if (visibility == VISIBLE) postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (bestScore > preferences.getInt(KEY_BEST_SCORE, 0)) saveBestScore();
        super.onDetachedFromWindow();
    }
}
