package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * "Cuenta": diez rondas. En cada una aparecen durante un instante varios círculos morados (y, a partir de la
 * cuarta, algunos dorados para despistar); después hay que elegir cuántos morados había entre cuatro opciones.
 * Acertar da 10 puntos más un extra por responder rápido. Cada ronda tiene más círculos y se muestran menos tiempo.
 */
public class CountGame extends MiniGame {

    public static final int TOTAL_ROUNDS = 10;
    public static final int OPTION_COUNT = 4;
    private static final float DOT_RADIUS_FRACTION = 0.045f;
    private static final long FEEDBACK_MILLIS = 900;
    private static final int BASE_POINTS = 10;
    private static final int MAX_SPEED_BONUS = 10;
    /** Tiempo para responder; si se agota la ronda cuenta como fallada. */
    public static final long ANSWER_TIMEOUT_MILLIS = 6000;

    public enum Phase { SHOW, ASK, FEEDBACK }

    /** Un círculo de la ronda. */
    public static class Dot {
        public final float x;
        public final float y;
        public final boolean isTarget;

        Dot(float x, float y, boolean isTarget) {
            this.x = x;
            this.y = y;
            this.isTarget = isTarget;
        }
    }

    private final List<Dot> dots = new ArrayList<>();
    private final int[] options = new int[OPTION_COUNT];
    private final GameRect[] optionButtons = new GameRect[OPTION_COUNT];
    private Phase phase;
    private int round;
    private int targetCount;
    private long phaseStartedAtMillis;
    private int chosenOption = -1;

    public CountGame(Random random) {
        super(random);
        for (int index = 0; index < OPTION_COUNT; index++) optionButtons[index] = new GameRect();
    }

    @Override
    protected void onStart() {
        round = 0;
        layoutButtons();
        startRound();
    }

    @Override
    protected void onAreaChanged() {
        layoutButtons();
    }

    /** Cuatro botones en fila, centrados verticalmente. */
    private void layoutButtons() {
        float unit = Math.min(width, height);
        float gap = unit * 0.035f;
        float rowWidth = Math.min(width - gap * 2, unit * 1.2f);
        float size = Math.min((rowWidth - gap * (OPTION_COUNT - 1)) / OPTION_COUNT, height * 0.4f);
        rowWidth = size * OPTION_COUNT + gap * (OPTION_COUNT - 1);
        float left = (width - rowWidth) / 2;
        float top = height * 0.55f - size / 2;
        for (int index = 0; index < OPTION_COUNT; index++) {
            float buttonLeft = left + index * (size + gap);
            optionButtons[index].set(buttonLeft, top, buttonLeft + size, top + size);
        }
    }

    private void startRound() {
        phase = Phase.SHOW;
        phaseStartedAtMillis = elapsedMillis;
        chosenOption = -1;
        targetCount = 3 + round + random.nextInt(3);
        int distractors = round >= 3 ? 1 + random.nextInt(round / 2 + 1) : 0;
        placeDots(targetCount, distractors);
        prepareOptions();
    }

    /** Coloca los círculos al azar sin que se toquen (si no cabe alguno, se acepta tras varios intentos). */
    private void placeDots(int targets, int distractors) {
        dots.clear();
        float radius = getDotRadius();
        float minimumDistance = radius * 2.6f;
        for (int index = 0; index < targets + distractors; index++) {
            float x = 0;
            float y = 0;
            for (int attempt = 0; attempt < 60; attempt++) {
                x = randomBetween(radius * 1.5f, width - radius * 1.5f);
                y = randomBetween(Math.max(radius * 1.5f, height * 0.1f), height - radius * 1.5f);
                if (isFarFromDots(x, y, minimumDistance)) break;
            }
            dots.add(new Dot(x, y, index < targets));
        }
    }

    private boolean isFarFromDots(float x, float y, float minimumDistance) {
        for (Dot dot : dots) {
            float dx = dot.x - x;
            float dy = dot.y - y;
            if (dx * dx + dy * dy < minimumDistance * minimumDistance) return false;
        }
        return true;
    }

    /** La respuesta correcta y tres números cercanos distintos, ordenados de menor a mayor. */
    private void prepareOptions() {
        List<Integer> values = new ArrayList<>();
        values.add(targetCount);
        while (values.size() < OPTION_COUNT) {
            int candidate = targetCount + (random.nextBoolean() ? 1 : -1) * (1 + random.nextInt(3));
            if (candidate >= 1 && !values.contains(candidate)) values.add(candidate);
        }
        Collections.sort(values);
        for (int index = 0; index < OPTION_COUNT; index++) options[index] = values.get(index);
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        long inPhase = elapsedMillis - phaseStartedAtMillis;
        if (phase == Phase.SHOW && inPhase >= getShowMillis()) {
            phase = Phase.ASK;
            phaseStartedAtMillis = elapsedMillis;
        } else if (phase == Phase.ASK && inPhase >= ANSWER_TIMEOUT_MILLIS) {
            chosenOption = -1;
            registerHit();
            phase = Phase.FEEDBACK;
            phaseStartedAtMillis = elapsedMillis;
        } else if (phase == Phase.FEEDBACK && inPhase >= FEEDBACK_MILLIS) {
            round++;
            if (round >= TOTAL_ROUNDS) {
                endGame();
            } else {
                startRound();
            }
        }
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver() || phase != Phase.ASK) return;
        for (int index = 0; index < OPTION_COUNT; index++) {
            if (optionButtons[index].contains(x, y)) {
                choose(index);
                return;
            }
        }
    }

    /** Responde con la opción de esa posición. */
    void choose(int optionIndex) {
        chosenOption = optionIndex;
        long answerMillis = elapsedMillis - phaseStartedAtMillis;
        if (options[optionIndex] == targetCount) {
            int speedBonus = (int) Math.max(0, MAX_SPEED_BONUS - answerMillis / 300);
            addScore(BASE_POINTS + speedBonus);
            emit(speedBonus >= MAX_SPEED_BONUS / 2 ? GameEvent.BONUS : GameEvent.POSITIVE);
            GameRect button = optionButtons[optionIndex];
            particles.burst(button.centerX(), button.centerY(), GamePalette.PURPLE_LIGHT, 12,
                    Math.min(width, height) * 0.001f, Math.min(width, height) * 0.01f);
        } else {
            registerHit();
        }
        phase = Phase.FEEDBACK;
        phaseStartedAtMillis = elapsedMillis;
    }

    private long getShowMillis() {
        return Math.max(900, 1900 - round * 100L);
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public Phase getPhase() {
        return phase;
    }

    public List<Dot> getDots() {
        return dots;
    }

    public int[] getOptions() {
        return options;
    }

    public GameRect[] getOptionButtons() {
        return optionButtons;
    }

    public int getTargetCount() {
        return targetCount;
    }

    /** @return Ronda actual empezando en 1 */
    public int getRoundNumber() {
        return Math.min(TOTAL_ROUNDS, round + 1);
    }

    public int getChosenOption() {
        return chosenOption;
    }

    public float getDotRadius() {
        return Math.min(width, height) * DOT_RADIUS_FRACTION;
    }

    /** @return Fracción (1-0) del tiempo de muestra que queda */
    public float getShowRemainingFraction() {
        if (phase != Phase.SHOW) return 0f;
        return Math.max(0f, 1f - (elapsedMillis - phaseStartedAtMillis) / (float) getShowMillis());
    }

    /** @return Fracción (1-0) del tiempo que queda para responder */
    public float getAnswerRemainingFraction() {
        if (phase != Phase.ASK) return 0f;
        return Math.max(0f, 1f - (elapsedMillis - phaseStartedAtMillis) / (float) ANSWER_TIMEOUT_MILLIS);
    }

    /** @return Índice de la opción correcta */
    public int getCorrectOptionIndex() {
        for (int index = 0; index < OPTION_COUNT; index++) {
            if (options[index] == targetCount) return index;
        }
        return -1;
    }
}
