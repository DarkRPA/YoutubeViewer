package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.TimedMiniGame;

import java.util.Random;

/**
 * "Reflejo de color": aparece el nombre de un color escrito con tinta de otro color (por ejemplo "AZUL" en rojo).
 * Hay que tocar el botón del color que dice la palabra, no el de la tinta. Un minuto de partida; cada acierto
 * suma un punto (más con racha) y cada fallo resta 2 segundos. Los botones cambian de sitio en cada pregunta.
 */
public class ColorReflexGame extends TimedMiniGame {

    public static final String[] COLOR_NAMES = {"ROJO", "AZUL", "VERDE", "AMARILLO"};
    public static final int[] COLOR_VALUES = {GamePalette.RED, GamePalette.BLUE, GamePalette.GREEN, GamePalette.GOLD};
    private static final long DURATION_MILLIS = 60_000;
    private static final long WRONG_ANSWER_PENALTY_MILLIS = 2000;
    private static final float MISMATCH_PROBABILITY = 0.75f;

    private final GameRect[] buttons = new GameRect[COLOR_NAMES.length];
    /** Color (índice) que muestra cada botón. */
    private final int[] buttonColors = new int[COLOR_NAMES.length];
    private int wordIndex;
    private int inkIndex;
    private int streak;
    private long lastAnswerAtMillis = -10_000;
    private boolean lastAnswerRight;

    public ColorReflexGame(Random random) {
        super(random, DURATION_MILLIS);
        for (int index = 0; index < buttons.length; index++) {
            buttons[index] = new GameRect();
            buttonColors[index] = index;
        }
    }

    @Override
    protected void onTimedStart() {
        streak = 0;
        lastAnswerAtMillis = -10_000;
        layoutButtons();
        nextQuestion();
    }

    @Override
    protected void onAreaChanged() {
        layoutButtons();
    }

    /** Cuadrícula 2×2 en la mitad inferior. */
    private void layoutButtons() {
        float unit = Math.min(width, height);
        float gap = unit * 0.04f;
        float gridWidth = Math.min(width - gap * 2, unit * 1.1f);
        float gridHeight = Math.min(height * 0.5f, unit * 0.5f);
        float left = (width - gridWidth) / 2;
        float top = height - gap - gridHeight;
        float buttonWidth = (gridWidth - gap) / 2;
        float buttonHeight = (gridHeight - gap) / 2;
        for (int index = 0; index < buttons.length; index++) {
            float buttonLeft = left + (index % 2) * (buttonWidth + gap);
            float buttonTop = top + (index / 2) * (buttonHeight + gap);
            buttons[index].set(buttonLeft, buttonTop, buttonLeft + buttonWidth, buttonTop + buttonHeight);
        }
    }

    /** Nueva palabra, tinta (normalmente distinta) y orden de los botones. */
    void nextQuestion() {
        wordIndex = random.nextInt(COLOR_NAMES.length);
        inkIndex = wordIndex;
        if (random.nextFloat() < MISMATCH_PROBABILITY) {
            inkIndex = (wordIndex + 1 + random.nextInt(COLOR_NAMES.length - 1)) % COLOR_NAMES.length;
        }
        for (int index = buttonColors.length - 1; index > 0; index--) {
            int swapWith = random.nextInt(index + 1);
            int temporary = buttonColors[index];
            buttonColors[index] = buttonColors[swapWith];
            buttonColors[swapWith] = temporary;
        }
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        for (int index = 0; index < buttons.length; index++) {
            if (buttons[index].contains(x, y)) {
                answer(buttonColors[index], buttons[index]);
                return;
            }
        }
    }

    /** @param chosenColor Índice del color elegido */
    void answer(int chosenColor, GameRect pressedButton) {
        lastAnswerAtMillis = elapsedMillis;
        lastAnswerRight = chosenColor == wordIndex;
        if (lastAnswerRight) {
            streak++;
            addScore(streak >= 5 ? 2 : 1);
            emit(streak % 5 == 0 ? GameEvent.BONUS : GameEvent.POSITIVE);
            if (pressedButton != null) {
                particles.burst(pressedButton.centerX(), pressedButton.centerY(), COLOR_VALUES[chosenColor], 10,
                        Math.min(width, height) * 0.001f, Math.min(width, height) * 0.01f);
            }
        } else {
            streak = 0;
            registerHit();
            penalize(WRONG_ANSWER_PENALTY_MILLIS);
        }
        if (!isOver()) nextQuestion();
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public GameRect[] getButtons() {
        return buttons;
    }

    /** @return Índice de color de cada botón */
    public int[] getButtonColors() {
        return buttonColors;
    }

    public int getWordIndex() {
        return wordIndex;
    }

    public int getInkIndex() {
        return inkIndex;
    }

    public int getStreak() {
        return streak;
    }

    public long getMillisSinceAnswer() {
        return elapsedMillis - lastAnswerAtMillis;
    }

    public boolean wasLastAnswerRight() {
        return lastAnswerRight;
    }

    @Override
    public int getComboLevel() {
        return Math.max(1, streak);
    }
}
