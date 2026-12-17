package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * "Memoria de colores": cuatro botones de colores se iluminan en secuencia y el jugador debe repetirla tocándolos.
 * Cada acierto suma un punto; al completar la secuencia se añade un color más y se muestra otra vez (más deprisa).
 * Un error termina la partida. La primera secuencia tiene dos colores.
 */
public class ColorMemoryGame extends MiniGame {

    public static final int PAD_COUNT = 4;
    public static final int[] PAD_COLORS = {GamePalette.RED, GamePalette.GREEN, GamePalette.BLUE, GamePalette.GOLD};
    private static final int INITIAL_LENGTH = 2;
    private static final long INPUT_LIGHT_MILLIS = 220;
    private static final long PAUSE_BEFORE_SHOWING_MILLIS = 700;
    /** Tiempo máximo sin tocar durante el turno del jugador antes de perder. */
    public static final long INPUT_TIMEOUT_MILLIS = 5000;

    public enum Phase { SHOWING, INPUT }

    private final List<Integer> sequence = new ArrayList<>();
    private final GameRect[] pads = new GameRect[PAD_COUNT];
    private Phase phase;
    private long phaseStartedAtMillis;
    private int inputIndex;
    private int litPad = -1;
    private long litUntilMillis;
    private int wrongPad = -1;
    private long lastInputAtMillis;

    public ColorMemoryGame(Random random) {
        super(random);
        for (int index = 0; index < PAD_COUNT; index++) pads[index] = new GameRect();
    }

    @Override
    protected void onStart() {
        layoutPads();
        sequence.clear();
        wrongPad = -1;
        for (int index = 0; index < INITIAL_LENGTH; index++) sequence.add(random.nextInt(PAD_COUNT));
        startShowing();
    }

    @Override
    protected void onAreaChanged() {
        layoutPads();
    }

    /** Cuadrícula 2×2 centrada. */
    private void layoutPads() {
        float side = Math.min(width, height) * 0.86f;
        float gap = side * 0.05f;
        float padSize = (side - gap) / 2;
        float left = (width - side) / 2;
        float top = (height - side) / 2;
        for (int index = 0; index < PAD_COUNT; index++) {
            float padLeft = left + (index % 2) * (padSize + gap);
            float padTop = top + (index / 2) * (padSize + gap);
            pads[index].set(padLeft, padTop, padLeft + padSize, padTop + padSize);
        }
    }

    private void startShowing() {
        phase = Phase.SHOWING;
        phaseStartedAtMillis = elapsedMillis;
        inputIndex = 0;
        litPad = -1;
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        if (phase == Phase.SHOWING) {
            updateShowing();
        } else {
            if (elapsedMillis >= litUntilMillis) litPad = -1;
            if (elapsedMillis - lastInputAtMillis >= INPUT_TIMEOUT_MILLIS) {
                registerHit();
                endGame();
            }
        }
    }

    /** Ilumina el color que toca según el tiempo transcurrido; al acabar la secuencia pasa al turno del jugador. */
    private void updateShowing() {
        long showTime = elapsedMillis - phaseStartedAtMillis - PAUSE_BEFORE_SHOWING_MILLIS;
        if (showTime < 0) return;
        long onMillis = getLightOnMillis();
        long stepMillis = onMillis + getLightGapMillis();
        int step = (int) (showTime / stepMillis);
        if (step >= sequence.size()) {
            phase = Phase.INPUT;
            lastInputAtMillis = elapsedMillis;
            litPad = -1;
            return;
        }
        int previous = litPad;
        litPad = showTime % stepMillis < onMillis ? sequence.get(step) : -1;
        if (litPad >= 0 && litPad != previous) emit(GameEvent.TONE);
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver() || phase != Phase.INPUT) return;
        int pad = findPad(x, y);
        if (pad < 0) return;
        litPad = pad;
        lastInputAtMillis = elapsedMillis;
        litUntilMillis = elapsedMillis + INPUT_LIGHT_MILLIS;
        if (pad != sequence.get(inputIndex)) {
            wrongPad = pad;
            registerHit();
            endGame();
            return;
        }
        inputIndex++;
        addScore(1);
        if (inputIndex == sequence.size()) {
            emit(GameEvent.BONUS);
            particles.burst(width / 2, height / 2, PAD_COLORS[pad], 20, Math.min(width, height) * 0.0012f,
                    Math.min(width, height) * 0.012f);
            sequence.add(random.nextInt(PAD_COUNT));
            startShowing();
        } else {
            emit(GameEvent.POSITIVE);
        }
    }

    private int findPad(float x, float y) {
        for (int index = 0; index < PAD_COUNT; index++) {
            if (pads[index].contains(x, y)) return index;
        }
        return -1;
    }

    private long getLightOnMillis() {
        return Math.max(260, 520 - (sequence.size() - INITIAL_LENGTH) * 25L);
    }

    private long getLightGapMillis() {
        return 160;
    }

    /** Cada color suena con un tono distinto (el anfitrión sube el tono con este valor). */
    @Override
    public int getComboLevel() {
        return litPad >= 0 ? 1 + litPad * 2 : 1;
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public GameRect[] getPads() {
        return pads;
    }

    public Phase getPhase() {
        return phase;
    }

    /** @return Botón iluminado ahora o -1 */
    public int getLitPad() {
        return litPad;
    }

    /** @return Botón tocado por error (al perder) o -1 */
    public int getWrongPad() {
        return wrongPad;
    }

    /** @return Botón correcto que se esperaba en el momento del error */
    public int getExpectedPad() {
        return inputIndex < sequence.size() ? sequence.get(inputIndex) : -1;
    }

    public List<Integer> getSequence() {
        return sequence;
    }

    /** @return Fracción (1-0) del tiempo que queda para el siguiente toque */
    public float getInputTimeRemainingFraction() {
        if (phase != Phase.INPUT) return 1f;
        return Math.max(0f, 1f - (elapsedMillis - lastInputAtMillis) / (float) INPUT_TIMEOUT_MILLIS);
    }

    public int getInputIndex() {
        return inputIndex;
    }
}
