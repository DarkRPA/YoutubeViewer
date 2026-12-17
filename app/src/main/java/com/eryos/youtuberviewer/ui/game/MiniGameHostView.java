package com.eryos.youtuberviewer.ui.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePainter;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;

import java.util.List;
import java.util.Random;

/**
 * Anfitrión de los minijuegos: elige uno (fijo en Ajustes o al azar), lo anima y dibuja lo común a todos.
 * <ol>
 *     <li><b>Presentación</b>: nombre, cómo se juega, récord y botón "Otro juego". Un toque empieza la partida.</li>
 *     <li><b>Partida</b>: marcador (puntos, récord, vidas o barra de tiempo), temblor y destello al fallar,
 *     sonido y vibración según los {@link GameEvent}.</li>
 *     <li><b>Fin</b>: puntuación, las 5 mejores de ese juego y botones "Repetir" y "Otro juego".</li>
 * </ol>
 * El juego se dibuja en el área que queda entre el marcador y el margen inferior
 * (ver {@link #setBottomInset(float)}). La animación solo corre mientras la vista es visible.
 */
public class MiniGameHostView extends View {

    /** Avisa cuando el jugador empieza una partida (para dar más espacio al juego). */
    public interface GameStartListener {
        void onGameStarted();
    }

    private enum Screen { INTRO, PLAYING, GAME_OVER }

    private static final String PREFERENCES_NAME = "minigame";
    private static final String KEY_LAST_GAME_ID = "last_game_id";
    private static final String KEY_LEGACY_AD_SMASH_BEST = "ad_smash_best_score";
    private static final long MAX_FRAME_DELTA_MILLIS = 50;
    private static final long RESTART_GUARD_MILLIS = 700;
    private static final float HUD_HEIGHT_DP = 52;
    private static final float DEFAULT_BOTTOM_INSET_DP = 8;

    private final SharedPreferences preferences;
    private final AppPreferences appPreferences;
    private final MiniGameSelector selector = new MiniGameSelector(new Random());
    private final Random effectsRandom = new Random();
    private final GamePainter painter;
    private final TextPaint instructionsPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flashPaint = new Paint();
    private final RectF gameArea = new RectF();
    private final RectF cardBounds = new RectF();
    private final RectF timeBarBounds = new RectF();
    private final RectF primaryButton = new RectF();
    private final RectF secondaryButton = new RectF();
    private GameSoundPlayer soundPlayer;
    private GameStartListener gameStartListener;

    private MiniGameDefinition definition;
    private MiniGame game;
    private MiniGameRenderer renderer;
    private HighScoreTable highScores;
    private Screen screen = Screen.INTRO;
    private float bottomInset;
    private long lastFrameAtMillis;
    private long gameOverAtMillis;
    private int lastRank = -1;
    private int bestScoreAtGameStart;
    private boolean newRecordAnnounced;

    public MiniGameHostView(Context context) {
        this(context, null);
    }

    public MiniGameHostView(Context context, AttributeSet attributes) {
        super(context, attributes);
        float density = getResources().getDisplayMetrics().density;
        painter = new GamePainter(density);
        bottomInset = DEFAULT_BOTTOM_INSET_DP * density;
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        appPreferences = new AppPreferences(context);
        instructionsPaint.setColor(GamePalette.TEXT_DIM);
        flashPaint.setColor(GamePalette.RED);
        String chosenId = selector.choose(appPreferences.getMinigameChoice(),
                preferences.getString(KEY_LAST_GAME_ID, null), MiniGameCatalog.getIds());
        loadGame(chosenId);
    }

    // ---------------------------------------------------------------- API pública

    /** @return true si hay una partida en marcha (sirve para no interrumpir al jugador al terminar la carga) */
    public boolean isGameInProgress() {
        return screen == Screen.PLAYING;
    }

    public void setGameStartListener(GameStartListener listener) {
        this.gameStartListener = listener;
    }

    /**
     * Espacio inferior que el juego no debe usar (por ejemplo, la píldora de estado de la pantalla de carga).
     * @param insetPx Píxeles
     */
    public void setBottomInset(float insetPx) {
        bottomInset = insetPx;
        updateGameArea();
        invalidate();
    }

    /** @return Identificador del juego mostrado */
    public String getCurrentGameId() {
        return definition.getId();
    }

    /**
     * Cambia al juego indicado y muestra su presentación.
     * @param id Identificador del catálogo
     */
    public void loadGame(String id) {
        definition = MiniGameCatalog.find(id);
        game = MiniGameCatalog.createGame(definition.getId(), new Random());
        renderer = MiniGameRenderers.create(game);
        highScores = loadHighScores(definition);
        screen = Screen.INTRO;
        lastRank = -1;
        preferences.edit().putString(KEY_LAST_GAME_ID, definition.getId()).apply();
        updateGameArea();
        invalidate();
    }

    /** Lógica del juego actual (solo para los tests de capturas). */
    MiniGame getGameForTest() {
        return game;
    }

    /** Borde superior del área de juego en la vista (solo para los tests de capturas). */
    float getGameAreaTopForTest() {
        return gameArea.top;
    }

    // ---------------------------------------------------------------- Ciclo de vida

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
        updateGameArea();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        lastFrameAtMillis = 0;
        if (visibility == VISIBLE) postInvalidateOnAnimation();
    }

    private void updateGameArea() {
        gameArea.set(0, painter.dp(HUD_HEIGHT_DP), getWidth(), Math.max(painter.dp(HUD_HEIGHT_DP), getHeight() - bottomInset));
        game.setArea(gameArea.width(), gameArea.height());
    }

    private HighScoreTable loadHighScores(MiniGameDefinition gameDefinition) {
        HighScoreTable table = HighScoreTable.fromSerialized(preferences.getString(gameDefinition.getHighScoreKey(), null));
        if (MiniGameCatalog.AD_SMASH.equals(gameDefinition.getId())) {
            // Récord único de la primera versión del minijuego
            int legacyBest = preferences.getInt(KEY_LEGACY_AD_SMASH_BEST, 0);
            if (legacyBest > 0 && table.getScores().isEmpty()) table.add(legacyBest);
        }
        return table;
    }

    // ---------------------------------------------------------------- Toques

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int pointerIndex = event.getActionIndex();
        float x = event.getX(pointerIndex);
        float y = event.getY(pointerIndex);
        boolean isDown = action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN;

        if (screen == Screen.PLAYING) {
            forwardTouchToGame(event, action, x, y);
        } else if (isDown && screen == Screen.INTRO) {
            handleIntroTap(x, y);
        } else if (isDown && screen == Screen.GAME_OVER) {
            handleGameOverTap(x, y);
        }
        if (action == MotionEvent.ACTION_DOWN) performClick();
        lastFrameAtMillis = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void forwardTouchToGame(MotionEvent event, int action, float x, float y) {
        float gameX = x - gameArea.left;
        float gameY = y - gameArea.top;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            game.onPointerDown(gameX, gameY);
        } else if (action == MotionEvent.ACTION_MOVE) {
            // Los juegos de arrastrar siguen solo al primer dedo
            game.onPointerMove(event.getX(0) - gameArea.left, event.getY(0) - gameArea.top);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            game.onPointerUp(gameX, gameY);
        }
        handleGameEvents();
    }

    private void handleIntroTap(float x, float y) {
        if (secondaryButton.contains(x, y)) {
            loadGame(selector.chooseRandomExcept(definition.getId(), MiniGameCatalog.getIds()));
            return;
        }
        startGame();
    }

    private void handleGameOverTap(float x, float y) {
        if (SystemClock.uptimeMillis() - gameOverAtMillis < RESTART_GUARD_MILLIS) return;
        if (secondaryButton.contains(x, y)) {
            loadGame(selector.chooseRandomExcept(definition.getId(), MiniGameCatalog.getIds()));
            return;
        }
        startGame();
    }

    private void startGame() {
        updateGameArea();
        game.start();
        screen = Screen.PLAYING;
        bestScoreAtGameStart = highScores.getBest();
        newRecordAnnounced = false;
        lastRank = -1;
        lastFrameAtMillis = SystemClock.uptimeMillis();
        if (gameStartListener != null) gameStartListener.onGameStarted();
    }

    /**
     * Convierte los sucesos del juego en sonido, vibración y guardado de récords.
     */
    private void handleGameEvents() {
        List<GameEvent> events = game.consumeEvents();
        for (GameEvent gameEvent : events) {
            if (soundPlayer != null) soundPlayer.play(gameEvent, game.getComboLevel());
            if (gameEvent == GameEvent.POSITIVE || gameEvent == GameEvent.BONUS) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            } else if (gameEvent == GameEvent.NEGATIVE) {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } else if (gameEvent == GameEvent.GAME_OVER) {
                finishGame();
            }
        }
        if (screen == Screen.PLAYING && !newRecordAnnounced && bestScoreAtGameStart > 0
                && game.getScore() > bestScoreAtGameStart) {
            newRecordAnnounced = true;
            if (soundPlayer != null) soundPlayer.play(GameEvent.BONUS, 1);
        }
    }

    private void finishGame() {
        screen = Screen.GAME_OVER;
        gameOverAtMillis = SystemClock.uptimeMillis();
        lastRank = highScores.add(game.getScore());
        preferences.edit().putString(definition.getHighScoreKey(), highScores.serialize()).apply();
    }

    // ---------------------------------------------------------------- Dibujo

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        advanceSimulation();

        painter.drawBackground(canvas, getWidth(), getHeight());
        drawGame(canvas);
        drawHitFlash(canvas);
        if (screen != Screen.INTRO) drawHud(canvas);
        if (screen == Screen.INTRO) drawIntro(canvas);
        if (screen == Screen.GAME_OVER) drawGameOver(canvas);

        if (isShown()) postInvalidateOnAnimation();
    }

    private void advanceSimulation() {
        long now = SystemClock.uptimeMillis();
        long delta = lastFrameAtMillis == 0 ? 0 : Math.min(now - lastFrameAtMillis, MAX_FRAME_DELTA_MILLIS);
        lastFrameAtMillis = now;
        if (screen == Screen.INTRO) return;
        game.update(delta);
        if (screen == Screen.PLAYING) handleGameEvents();
    }

    /** El juego se dibuja recortado a su área, con temblor durante un instante tras un fallo. */
    private void drawGame(Canvas canvas) {
        canvas.save();
        canvas.clipRect(gameArea);
        canvas.translate(gameArea.left, gameArea.top);
        long sinceHit = game.getMillisSinceHit();
        if (screen == Screen.PLAYING && sinceHit < MiniGame.HIT_EFFECT_MILLIS) {
            float strength = (1f - (float) sinceHit / MiniGame.HIT_EFFECT_MILLIS) * painter.dp(10);
            canvas.translate((effectsRandom.nextFloat() - 0.5f) * strength, (effectsRandom.nextFloat() - 0.5f) * strength);
        }
        if (screen != Screen.INTRO) {
            renderer.draw(canvas, painter);
            painter.drawParticles(canvas, game.getParticles());
        }
        canvas.restore();
    }

    private void drawHitFlash(Canvas canvas) {
        long sinceHit = game.getMillisSinceHit();
        if (screen != Screen.PLAYING || sinceHit >= MiniGame.HIT_EFFECT_MILLIS) return;
        flashPaint.setAlpha((int) (80 * (1f - (float) sinceHit / MiniGame.HIT_EFFECT_MILLIS)));
        canvas.drawRect(0, 0, getWidth(), getHeight(), flashPaint);
    }

    /**
     * Marcador: puntos y récord a la izquierda; vidas o segundos a la derecha; barra de tiempo debajo.
     */
    private void drawHud(Canvas canvas) {
        float margin = painter.dp(16);
        float firstLine = painter.dp(28);
        float secondLine = painter.dp(44);
        painter.drawText(canvas, String.valueOf(game.getScore()), margin, firstLine, 22, GamePalette.WHITE, Paint.Align.LEFT);
        int shownBest = Math.max(highScores.getBest(), game.getScore());
        String bestText = newRecordAnnounced
                ? getContext().getString(R.string.game_hud_new_record)
                : getContext().getString(R.string.game_hud_best, shownBest);
        painter.drawText(canvas, bestText, margin, secondLine, 12,
                newRecordAnnounced ? GamePalette.GOLD : GamePalette.TEXT_DIM, Paint.Align.LEFT);

        // Arriba a la derecha el tiempo si es contra reloj; las vidas arriba o debajo del tiempo si hay ambos
        float right = getWidth() - margin;
        boolean timed = game.getTotalMillis() > 0;
        if (timed) drawTimer(canvas, right, firstLine);
        if (game.getMaxLives() > 0) {
            StringBuilder hearts = new StringBuilder();
            for (int index = 0; index < game.getMaxLives(); index++) hearts.append(index < game.getLives() ? "♥" : "♡");
            painter.drawText(canvas, hearts.toString(), right, timed ? secondLine : firstLine, timed ? 12 : 20,
                    GamePalette.PINK, Paint.Align.RIGHT);
        }
        painter.drawText(canvas, getContext().getString(definition.getNameRes()), getWidth() / 2f, firstLine, 13,
                GamePalette.TEXT_FAINT, Paint.Align.CENTER);
    }

    /** Segundos restantes y barra de progreso (roja en los últimos 10 s). */
    private void drawTimer(Canvas canvas, float right, float baseline) {
        long remaining = Math.max(0, game.getRemainingMillis());
        boolean hurry = remaining < 10_000;
        int timerColor = hurry ? GamePalette.RED : definition.getAccentColor();
        String seconds = ((remaining + 999) / 1000) + " s";
        painter.drawText(canvas, seconds, right, baseline, 20, hurry ? GamePalette.RED : GamePalette.WHITE, Paint.Align.RIGHT);

        float barTop = painter.dp(HUD_HEIGHT_DP) - painter.dp(5);
        float corner = painter.dp(2);
        timeBarBounds.set(painter.dp(16), barTop, getWidth() - painter.dp(16), barTop + painter.dp(4));
        painter.fillRoundRect(canvas, timeBarBounds, corner, 0x33FFFFFF);
        float fraction = (float) remaining / game.getTotalMillis();
        timeBarBounds.right = timeBarBounds.left + timeBarBounds.width() * fraction;
        painter.fillRoundRect(canvas, timeBarBounds, corner, timerColor);
    }

    /**
     * Tarjeta de presentación, adaptada a la altura disponible (en vertical el área del vídeo es baja).
     */
    private void drawIntro(Canvas canvas) {
        float scale = contentScale();
        float centerX = getWidth() / 2f;
        float usableBottom = getHeight() - bottomInset;
        float lineGap = painter.dp(10) * scale;

        String name = getContext().getString(definition.getNameRes());
        StaticLayout instructions = buildInstructionsLayout(scale);
        float titleHeight = painter.dp(28) * scale;
        float buttonHeight = painter.dp(36) * scale;
        float blockHeight = titleHeight + lineGap + instructions.getHeight() + lineGap
                + painter.dp(16) * scale + lineGap + buttonHeight;
        float top = Math.max(painter.dp(8), (usableBottom - blockHeight) / 2);

        float titleBaseline = top + titleHeight * 0.85f;
        painter.drawText(canvas, name, centerX, titleBaseline, 26 * scale, definition.getAccentColor() == GamePalette.PURPLE
                ? GamePalette.WHITE : GamePalette.lighten(definition.getAccentColor(), 0.35f), Paint.Align.CENTER);

        float instructionsTop = top + titleHeight + lineGap;
        canvas.save();
        canvas.translate(centerX - instructions.getWidth() / 2f, instructionsTop);
        instructions.draw(canvas);
        canvas.restore();

        float hintLine = instructionsTop + instructions.getHeight() + lineGap + painter.dp(12) * scale;
        float pulse = 0.65f + 0.35f * (float) Math.abs(Math.sin(SystemClock.uptimeMillis() / 400.0));
        String hint = getContext().getString(R.string.game_intro_hint, highScores.getBest());
        painter.drawText(canvas, hint, centerX, hintLine, 14 * scale,
                GamePalette.withAlpha(GamePalette.WHITE, (int) (255 * pulse)), Paint.Align.CENTER);

        String switchLabel = getContext().getString(R.string.game_switch);
        float buttonWidth = painter.measureText(switchLabel, 14 * scale) + painter.dp(32) * scale;
        float buttonTop = hintLine + lineGap;
        secondaryButton.set(centerX - buttonWidth / 2, buttonTop, centerX + buttonWidth / 2, buttonTop + buttonHeight);
        painter.drawButton(canvas, secondaryButton, switchLabel, GamePalette.SURFACE_LIGHT, 14 * scale);
        primaryButton.setEmpty();
    }

    private StaticLayout buildInstructionsLayout(float scale) {
        instructionsPaint.setTextSize(painter.dp(14) * scale);
        String text = getContext().getString(definition.getInstructionsRes());
        int layoutWidth = (int) Math.max(painter.dp(120), Math.min(getWidth() - painter.dp(40), painter.dp(420)));
        return StaticLayout.Builder.obtain(text, 0, text.length(), instructionsPaint, layoutWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0, 1.1f)
                .build();
    }

    /**
     * Pantalla final sobre el juego oscurecido: título, puntuación, mejores puntuaciones y botones.
     */
    private void drawGameOver(Canvas canvas) {
        canvas.drawColor(0xB30F0B1A);
        float scale = contentScale();
        float centerX = getWidth() / 2f;
        float usableBottom = getHeight() - bottomInset;
        List<Integer> scores = highScores.getScores();
        float rowHeight = painter.dp(19) * scale;
        float buttonHeight = painter.dp(40) * scale;
        float gap = painter.dp(10) * scale;
        // Si no cabe la tabla completa se muestran menos filas
        float fixedHeight = painter.dp(30) * scale + gap + painter.dp(20) * scale + gap * 2 + buttonHeight;
        int maxRows = (int) Math.max(0, (usableBottom - painter.dp(16) - fixedHeight) / rowHeight);
        int rows = Math.min(scores.size(), maxRows);
        float blockHeight = fixedHeight + rows * rowHeight;
        float top = Math.max(painter.dp(8), (usableBottom - blockHeight) / 2);

        cardBounds.set(painter.dp(16), top - painter.dp(10), getWidth() - painter.dp(16), top + blockHeight + painter.dp(10));
        painter.fillRoundRect(canvas, cardBounds, painter.dp(20), 0xE6201538);

        float line = top + painter.dp(26) * scale;
        painter.drawText(canvas, getContext().getString(R.string.game_over_generic_title), centerX, line, 24 * scale,
                GamePalette.WHITE, Paint.Align.CENTER);
        line += gap + painter.dp(18) * scale;
        String summary = lastRank == 1
                ? getContext().getString(R.string.game_over_new_record, game.getScore())
                : getContext().getString(R.string.game_over_score, game.getScore(), highScores.getBest());
        painter.drawText(canvas, summary, centerX, line, 15 * scale, lastRank == 1 ? GamePalette.GOLD : GamePalette.TEXT_DIM,
                Paint.Align.CENTER);
        line += gap;
        for (int index = 0; index < rows; index++) {
            line += rowHeight;
            boolean isThisGame = index + 1 == lastRank;
            String entry = getContext().getString(R.string.game_high_score_entry, index + 1, scores.get(index));
            painter.drawText(canvas, entry, centerX, line, 13 * scale, isThisGame ? GamePalette.GOLD : GamePalette.TEXT_DIM,
                    Paint.Align.CENTER);
        }

        float buttonTop = line + gap * 1.5f;
        float buttonWidth = Math.min(painter.dp(150) * scale, (cardBounds.width() - painter.dp(36)) / 2);
        primaryButton.set(centerX - buttonWidth - painter.dp(6), buttonTop, centerX - painter.dp(6), buttonTop + buttonHeight);
        secondaryButton.set(centerX + painter.dp(6), buttonTop, centerX + buttonWidth + painter.dp(6), buttonTop + buttonHeight);
        boolean guardActive = SystemClock.uptimeMillis() - gameOverAtMillis < RESTART_GUARD_MILLIS;
        int retryColor = guardActive ? GamePalette.SURFACE_LIGHT : definition.getAccentColor();
        painter.drawButton(canvas, primaryButton, getContext().getString(R.string.game_retry_button), retryColor, 14 * scale);
        painter.drawButton(canvas, secondaryButton, getContext().getString(R.string.game_other_button),
                GamePalette.SURFACE_LIGHT, 14 * scale);
    }

    /** Escala de los textos de las tarjetas según el espacio disponible (0,7 – 1,1). */
    private float contentScale() {
        float available = Math.min(getWidth(), getHeight() - bottomInset);
        return Math.max(0.7f, Math.min(1.1f, available / painter.dp(320)));
    }
}
