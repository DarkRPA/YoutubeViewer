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

import java.util.List;
import java.util.Random;

/**
 * Dibuja y anima el minijuego {@link AdSmashGame} ("Caza-anuncios") con la paleta morada de la app:
 * anuncios con su color según el tipo, partículas, temblor y destello rojo al perder vida, zigzag del
 * modo errático, marcador (puntos, récord, nivel, vidas, combo) y tabla de récords al terminar.
 * La animación solo corre mientras la vista es visible.
 */
public class AdSmashGameView extends View {

    private static final String PREFERENCES_NAME = "minigame";
    private static final String KEY_HIGH_SCORES = "ad_smash_high_scores";
    private static final String KEY_LEGACY_BEST_SCORE = "ad_smash_best_score";
    private static final long MAX_FRAME_DELTA_MILLIS = 50;
    private static final long LIFE_LOST_EFFECT_MILLIS = 350;

    private static final int COLOR_GOLD = 0xFFFBBF24;
    private static final int COLOR_GOLD_DARK = 0xFFF59E0B;
    private static final int COLOR_VIRUS = 0xFFEF4444;
    private static final int COLOR_VIRUS_DARK = 0xFF7F1D1D;
    private static final int COLOR_GLITCH = 0xFF22D3EE;
    private static final int COLOR_GLITCH_DARK = 0xFF0D9488;
    private static final int COLOR_HEART = 0xFFF9A8D4;
    private static final int COLOR_HEART_DARK = 0xFFDB2777;

    private final AdSmashGame game = new AdSmashGame(new Random());
    private final Random effectsRandom = new Random();
    private final SharedPreferences preferences;
    private final HighScoreTable highScores;
    private GameSoundPlayer soundPlayer;

    private final Paint adPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint adBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint adTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint particlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudSmallPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flashPaint = new Paint();
    private final Paint backgroundPaint = new Paint();
    private final RectF adBounds = new RectF();
    private final int purple;
    private final int purpleSecondary;
    private final int pink;
    private final float density;

    /** Avisa cuando el jugador empieza una partida (para dar más espacio al juego). */
    public interface GameStartListener {
        void onGameStarted();
    }

    private GameStartListener gameStartListener;
    private long lastFrameAtMillis;
    private int lastRank = -1;
    private int bestScoreAtGameStart;
    private boolean newRecordAnnounced;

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
        highScores = loadHighScores();
        bestScoreAtGameStart = highScores.getBest();
        configurePaints();
    }

    /**
     * @return true si hay una partida en marcha (sirve para no interrumpir al jugador al terminar la carga)
     */
    public boolean isGameInProgress() {
        return game.getState() == AdSmashGame.State.PLAYING;
    }

    public void setGameStartListener(GameStartListener listener) {
        this.gameStartListener = listener;
    }

    private void configurePaints() {
        adTextPaint.setColor(0xFFFFFFFF);
        adTextPaint.setTextAlign(Paint.Align.CENTER);
        adTextPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        adBorderPaint.setStyle(Paint.Style.STROKE);
        adBorderPaint.setStrokeWidth(3 * density);
        hudPaint.setColor(0xFFFFFFFF);
        hudPaint.setTextSize(20 * density);
        hudPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        hudSmallPaint.setColor(0xCCFFFFFF);
        hudSmallPaint.setTextSize(12 * density);
        titlePaint.setColor(0xFFFFFFFF);
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setTextSize(26 * density);
        titlePaint.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        subtitlePaint.setColor(0xCCFFFFFF);
        subtitlePaint.setTextAlign(Paint.Align.CENTER);
        subtitlePaint.setTextSize(14 * density);
        flashPaint.setColor(COLOR_VIRUS);
    }

    /**
     * Carga la tabla de récords (y migra el récord único de la versión anterior).
     */
    private HighScoreTable loadHighScores() {
        HighScoreTable table = HighScoreTable.fromSerialized(preferences.getString(KEY_HIGH_SCORES, null));
        int legacyBest = preferences.getInt(KEY_LEGACY_BEST_SCORE, 0);
        if (legacyBest > 0 && table.getScores().isEmpty()) table.add(legacyBest);
        return table;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (soundPlayer == null) soundPlayer = new GameSoundPlayer(getContext());
    }

    @Override
    protected void onDetachedFromWindow() {
        if (soundPlayer != null) {
            soundPlayer.release();
            soundPlayer = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        backgroundPaint.setShader(new LinearGradient(0, 0, 0, height, 0xFF0F0B1A, 0xFF241446, Shader.TileMode.CLAMP));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_POINTER_DOWN) return true;

        int pointerIndex = event.getActionIndex();
        AdSmashGame.State stateBeforeTap = game.getState();
        game.tap(event.getX(pointerIndex), event.getY(pointerIndex), getWidth(), getHeight());
        if (stateBeforeTap != AdSmashGame.State.PLAYING && game.getState() == AdSmashGame.State.PLAYING) {
            startNewGameTracking();
            if (gameStartListener != null) gameStartListener.onGameStarted();
        }
        handleGameEvents();
        lastFrameAtMillis = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
        if (action == MotionEvent.ACTION_DOWN) performClick();
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void startNewGameTracking() {
        bestScoreAtGameStart = highScores.getBest();
        newRecordAnnounced = false;
        lastRank = -1;
    }

    /**
     * Convierte los sucesos del juego en sonido, vibración y guardado de récords.
     */
    private void handleGameEvents() {
        List<AdSmashGame.Event> events = game.consumeEvents();
        for (AdSmashGame.Event gameEvent : events) {
            if (soundPlayer != null) soundPlayer.play(gameEvent, game.getComboMultiplier());
            if (gameEvent == AdSmashGame.Event.SMASH || gameEvent == AdSmashGame.Event.BONUS) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            } else if (gameEvent == AdSmashGame.Event.LIFE_LOST) {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } else if (gameEvent == AdSmashGame.Event.GAME_OVER) {
                lastRank = highScores.add(game.getScore());
                preferences.edit().putString(KEY_HIGH_SCORES, highScores.serialize()).apply();
            }
        }
        if (!newRecordAnnounced && bestScoreAtGameStart > 0 && game.getScore() > bestScoreAtGameStart) {
            newRecordAnnounced = true;
            if (soundPlayer != null) soundPlayer.play(AdSmashGame.Event.BONUS, 1);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        advanceSimulation();

        canvas.drawRect(0, 0, getWidth(), getHeight(), backgroundPaint);
        canvas.save();
        applyScreenShake(canvas);
        drawParticles(canvas);
        drawAds(canvas);
        canvas.restore();
        drawLifeLostFlash(canvas);
        drawHud(canvas);
        drawStateMessage(canvas);

        // Tras perder se sigue animando solo durante la pausa anti-reinicio (y las partículas finales)
        boolean animating = game.getState() == AdSmashGame.State.PLAYING || !game.getParticles().isEmpty()
                || game.isRestartGuardActive();
        if (animating && isShown()) postInvalidateOnAnimation();
    }

    private void advanceSimulation() {
        long now = SystemClock.uptimeMillis();
        long delta = lastFrameAtMillis == 0 ? 0 : Math.min(now - lastFrameAtMillis, MAX_FRAME_DELTA_MILLIS);
        lastFrameAtMillis = now;
        game.update(delta, getWidth(), getHeight());
        handleGameEvents();
    }

    /** Temblor de pantalla durante un instante tras perder una vida. */
    private void applyScreenShake(Canvas canvas) {
        long sinceLifeLost = game.getMillisSinceLifeLost();
        if (game.getState() != AdSmashGame.State.PLAYING || sinceLifeLost > LIFE_LOST_EFFECT_MILLIS) return;
        float strength = (1f - (float) sinceLifeLost / LIFE_LOST_EFFECT_MILLIS) * 10 * density;
        canvas.translate((effectsRandom.nextFloat() - 0.5f) * strength, (effectsRandom.nextFloat() - 0.5f) * strength);
    }

    private void drawLifeLostFlash(Canvas canvas) {
        long sinceLifeLost = game.getMillisSinceLifeLost();
        if (game.getState() != AdSmashGame.State.PLAYING || sinceLifeLost > LIFE_LOST_EFFECT_MILLIS) return;
        flashPaint.setAlpha((int) (90 * (1f - (float) sinceLifeLost / LIFE_LOST_EFFECT_MILLIS)));
        canvas.drawRect(0, 0, getWidth(), getHeight(), flashPaint);
    }

    private void drawAds(Canvas canvas) {
        for (AdSmashGame.FallingAd ad : game.getAds()) {
            canvas.save();
            float jitter = ad.kind == AdSmashGame.AdKind.GLITCH ? (effectsRandom.nextFloat() - 0.5f) * 4 * density : 0;
            canvas.translate(jitter, 0);
            canvas.rotate(ad.rotationDegrees, ad.centerX, ad.centerY);
            adBounds.set(ad.centerX - ad.width / 2, ad.centerY - ad.height / 2, ad.centerX + ad.width / 2, ad.centerY + ad.height / 2);
            adPaint.setShader(new LinearGradient(adBounds.left, adBounds.top, adBounds.right, adBounds.bottom,
                    startColorFor(ad.kind), endColorFor(ad.kind), Shader.TileMode.CLAMP));
            float corner = 12 * density;
            canvas.drawRoundRect(adBounds, corner, corner, adPaint);
            if (ad.kind == AdSmashGame.AdKind.VIRUS) {
                // Borde parpadeante para que el anuncio malo se distinga de un vistazo
                adBorderPaint.setColor((SystemClock.uptimeMillis() / 150) % 2 == 0 ? 0xFFFFFFFF : COLOR_VIRUS_DARK);
                canvas.drawRoundRect(adBounds, corner, corner, adBorderPaint);
            }
            adTextPaint.setTextSize(ad.height * (ad.kind == AdSmashGame.AdKind.NORMAL ? 0.3f : 0.36f));
            canvas.drawText(labelFor(ad.kind), ad.centerX, ad.centerY + adTextPaint.getTextSize() * 0.35f, adTextPaint);
            canvas.restore();
        }
    }

    private int startColorFor(AdSmashGame.AdKind kind) {
        if (kind == AdSmashGame.AdKind.GOLDEN) return COLOR_GOLD;
        if (kind == AdSmashGame.AdKind.VIRUS) return COLOR_VIRUS;
        if (kind == AdSmashGame.AdKind.GLITCH) return COLOR_GLITCH;
        if (kind == AdSmashGame.AdKind.HEART) return COLOR_HEART;
        return purple;
    }

    private int endColorFor(AdSmashGame.AdKind kind) {
        if (kind == AdSmashGame.AdKind.GOLDEN) return COLOR_GOLD_DARK;
        if (kind == AdSmashGame.AdKind.VIRUS) return COLOR_VIRUS_DARK;
        if (kind == AdSmashGame.AdKind.GLITCH) return COLOR_GLITCH_DARK;
        if (kind == AdSmashGame.AdKind.HEART) return COLOR_HEART_DARK;
        return pink;
    }

    private String labelFor(AdSmashGame.AdKind kind) {
        if (kind == AdSmashGame.AdKind.GOLDEN) return "×5";
        if (kind == AdSmashGame.AdKind.VIRUS) return "☠ VIRUS";
        if (kind == AdSmashGame.AdKind.GLITCH) return "GL!TCH";
        if (kind == AdSmashGame.AdKind.HEART) return "♥ +1";
        return "ANUNCIO";
    }

    private void drawParticles(Canvas canvas) {
        for (AdSmashGame.Particle particle : game.getParticles()) {
            float remaining = particle.getRemainingFraction();
            int color = particle.kind == AdSmashGame.AdKind.NORMAL
                    ? (particle.velocityX > 0 ? purpleSecondary : pink)
                    : startColorFor(particle.kind);
            particlePaint.setColor(color);
            particlePaint.setAlpha((int) (255 * remaining));
            canvas.drawCircle(particle.x, particle.y, 6 * density * remaining + 2 * density, particlePaint);
        }
    }

    private void drawHud(Canvas canvas) {
        if (game.getState() == AdSmashGame.State.WAITING_FIRST_TAP) return;
        float margin = 16 * density;
        float firstLine = margin + hudPaint.getTextSize();
        float secondLine = firstLine + hudSmallPaint.getTextSize() + 4 * density;

        hudPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(String.valueOf(game.getScore()), margin, firstLine, hudPaint);
        hudSmallPaint.setTextAlign(Paint.Align.LEFT);
        int shownBest = Math.max(highScores.getBest(), game.getScore());
        canvas.drawText(getContext().getString(R.string.game_hud_best, shownBest), margin, secondLine, hudSmallPaint);

        StringBuilder hearts = new StringBuilder();
        for (int index = 0; index < AdSmashGame.MAX_LIVES; index++) hearts.append(index < game.getLives() ? "♥" : "♡");
        hudPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(hearts.toString(), getWidth() - margin, firstLine, hudPaint);
        hudSmallPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(getContext().getString(R.string.game_hud_level, game.getLevel()), getWidth() - margin, secondLine, hudSmallPaint);

        if (game.getState() != AdSmashGame.State.PLAYING) return;
        hudPaint.setTextAlign(Paint.Align.CENTER);
        float centerLine = firstLine;
        if (newRecordAnnounced) {
            canvas.drawText(getContext().getString(R.string.game_hud_new_record), getWidth() / 2f, centerLine, hudPaint);
            centerLine += hudPaint.getTextSize() + 4 * density;
        }
        if (game.getComboMultiplier() > 1) {
            canvas.drawText("COMBO ×" + game.getComboMultiplier(), getWidth() / 2f, centerLine, hudPaint);
            centerLine += hudPaint.getTextSize() + 4 * density;
        }
        if (game.isErratic()) {
            hudSmallPaint.setTextAlign(Paint.Align.CENTER);
            long secondsLeft = (game.getErraticRemainingMillis() + 999) / 1000;
            canvas.drawText(getContext().getString(R.string.game_hud_erratic, secondsLeft), getWidth() / 2f, centerLine, hudSmallPaint);
        }
    }

    private void drawStateMessage(Canvas canvas) {
        float centerX = getWidth() / 2f;
        float centerY = getHeight() / 2f;
        if (game.getState() == AdSmashGame.State.WAITING_FIRST_TAP) {
            canvas.drawText(getContext().getString(R.string.game_title), centerX, centerY - 36 * density, titlePaint);
            canvas.drawText(getContext().getString(R.string.game_instructions), centerX, centerY - 8 * density, subtitlePaint);
            canvas.drawText(getContext().getString(R.string.game_instructions_bad), centerX, centerY + 14 * density, subtitlePaint);
            canvas.drawText(getContext().getString(R.string.game_best_score, highScores.getBest()), centerX, centerY + 40 * density, subtitlePaint);
        } else if (game.getState() == AdSmashGame.State.GAME_OVER) {
            drawGameOver(canvas, centerX, centerY);
        }
    }

    private void drawGameOver(Canvas canvas, float centerX, float centerY) {
        float top = centerY - 90 * density;
        canvas.drawText(getContext().getString(R.string.game_over_title), centerX, top, titlePaint);
        String summary = lastRank == 1
                ? getContext().getString(R.string.game_over_new_record, game.getScore())
                : getContext().getString(R.string.game_over_score, game.getScore(), highScores.getBest());
        canvas.drawText(summary, centerX, top + 28 * density, subtitlePaint);

        float line = top + 62 * density;
        List<Integer> scores = highScores.getScores();
        for (int index = 0; index < scores.size(); index++) {
            boolean isThisGame = index + 1 == lastRank;
            subtitlePaint.setColor(isThisGame ? COLOR_GOLD : 0xCCFFFFFF);
            canvas.drawText(getContext().getString(R.string.game_high_score_entry, index + 1, scores.get(index)), centerX, line, subtitlePaint);
            line += 20 * density;
        }
        subtitlePaint.setColor(0xCCFFFFFF);
        canvas.drawText(getContext().getString(R.string.game_retry), centerX, line + 16 * density, subtitlePaint);
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        lastFrameAtMillis = 0;
        if (visibility == VISIBLE) postInvalidateOnAnimation();
    }
}
