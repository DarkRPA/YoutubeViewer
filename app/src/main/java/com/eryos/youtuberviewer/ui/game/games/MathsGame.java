package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.TimedMiniGame;

import java.util.Random;

/**
 * "Cálculo rápido": aparece una operación con su resultado ("7 + 5 = 12") y hay que decir si es correcta con los
 * botones "Sí" o "No". Un minuto de partida; cada acierto suma un punto (y cada cinco seguidos, dos más) y cada
 * fallo resta 3 segundos. Las operaciones se complican con los puntos: sumas, restas y después multiplicaciones
 * con números mayores.
 */
public class MathsGame extends TimedMiniGame {

    private static final long DURATION_MILLIS = 60_000;
    private static final long WRONG_ANSWER_PENALTY_MILLIS = 3000;
    private static final int STREAK_FOR_BONUS = 5;
    private static final int POINTS_PER_LEVEL = 4;

    private final GameRect yesButton = new GameRect();
    private final GameRect noButton = new GameRect();
    private String questionText;
    private boolean questionIsCorrect;
    private int streak;
    private long lastAnswerAtMillis = -10_000;
    private boolean lastAnswerRight;

    public MathsGame(Random random) {
        super(random, DURATION_MILLIS);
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

    /** Dos botones en la parte inferior, uno junto a otro. */
    private void layoutButtons() {
        float margin = Math.min(width, height) * 0.05f;
        float buttonHeight = Math.min(height * 0.26f, Math.min(width, height) * 0.24f);
        float top = height - margin - buttonHeight;
        float buttonWidth = Math.min((width - margin * 3) / 2, Math.min(width, height) * 0.6f);
        float centerX = width / 2;
        yesButton.set(centerX - margin / 2 - buttonWidth, top, centerX - margin / 2, top + buttonHeight);
        noButton.set(centerX + margin / 2, top, centerX + margin / 2 + buttonWidth, top + buttonHeight);
    }

    /**
     * Crea una operación según el nivel; la mitad de las veces se muestra con un resultado cercano pero falso.
     */
    void nextQuestion() {
        int level = getScore() / POINTS_PER_LEVEL;
        int first;
        int second;
        int result;
        String operator;
        int kind = level < 1 ? 0 : random.nextInt(level < 2 ? 2 : 3);
        if (kind == 2) {
            int maxFactor = Math.min(12, 5 + level);
            first = 2 + random.nextInt(maxFactor - 1);
            second = 2 + random.nextInt(maxFactor - 1);
            result = first * second;
            operator = "×";
        } else {
            int maxOperand = Math.min(60, 10 + level * 6);
            first = 1 + random.nextInt(maxOperand);
            second = 1 + random.nextInt(maxOperand);
            if (kind == 1) {
                if (second > first) {
                    int swap = first;
                    first = second;
                    second = swap;
                }
                result = first - second;
                operator = "−";
            } else {
                result = first + second;
                operator = "+";
            }
        }
        questionIsCorrect = random.nextBoolean();
        int shownResult = questionIsCorrect ? result : nearbyWrongResult(result, kind == 2 ? first : 1);
        questionText = first + " " + operator + " " + second + " = " + shownResult;
    }

    /** Un resultado falso creíble: desviado de 1 a 3 unidades, o en un factor en las multiplicaciones. */
    private int nearbyWrongResult(int result, int step) {
        int offset = (1 + random.nextInt(3)) * (step > 1 && random.nextBoolean() ? step : 1);
        int wrong = random.nextBoolean() ? result + offset : result - offset;
        return wrong < 0 || wrong == result ? result + offset : wrong;
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        if (yesButton.contains(x, y)) {
            answer(true);
        } else if (noButton.contains(x, y)) {
            answer(false);
        }
    }

    /** @param saysCorrect true si el jugador ha pulsado "Sí" */
    void answer(boolean saysCorrect) {
        lastAnswerAtMillis = elapsedMillis;
        lastAnswerRight = saysCorrect == questionIsCorrect;
        GameRect pressed = saysCorrect ? yesButton : noButton;
        if (lastAnswerRight) {
            streak++;
            addScore(1);
            if (streak % STREAK_FOR_BONUS == 0) {
                addScore(2);
                emit(GameEvent.BONUS);
            } else {
                emit(GameEvent.POSITIVE);
            }
            particles.burst(pressed.centerX(), pressed.centerY(), 0xFF34D399, 10, Math.min(width, height) * 0.001f,
                    Math.min(width, height) * 0.01f);
        } else {
            streak = 0;
            registerHit();
            penalize(WRONG_ANSWER_PENALTY_MILLIS);
        }
        if (!isOver()) nextQuestion();
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public String getQuestionText() {
        return questionText;
    }

    public boolean isQuestionCorrect() {
        return questionIsCorrect;
    }

    public GameRect getYesButton() {
        return yesButton;
    }

    public GameRect getNoButton() {
        return noButton;
    }

    public int getStreak() {
        return streak;
    }

    /** @return Milisegundos desde la última respuesta (para el destello de acierto o fallo) */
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
