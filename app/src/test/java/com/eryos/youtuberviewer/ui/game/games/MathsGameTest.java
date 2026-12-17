package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class MathsGameTest {

    @Test
    public void rightAnswerScoresAndWrongAnswerCostsTime() {
        MathsGame game = GameTestSupport.start(new MathsGame(new Random(11)));
        game.answer(game.isQuestionCorrect());
        assertEquals(1, game.getScore());

        long remainingBefore = game.getRemainingMillis();
        game.answer(!game.isQuestionCorrect());
        assertEquals(1, game.getScore());
        assertEquals(remainingBefore - 3000, game.getRemainingMillis());
    }

    @Test
    public void shownOperationsAreConsistentWithTheirFlag() {
        MathsGame game = GameTestSupport.start(new MathsGame(new Random(12)));
        for (int question = 0; question < 200; question++) {
            assertEquals(game.getQuestionText(), game.isQuestionCorrect(), evaluate(game.getQuestionText()));
            game.answer(game.isQuestionCorrect());
        }
    }

    @Test
    public void timeRunsOut() {
        assertTrue(GameTestSupport.endsWithoutInput(GameTestSupport.start(new MathsGame(new Random(11))), 61_000));
    }

    /** Comprueba "a op b = c" con los símbolos que muestra el juego. */
    private boolean evaluate(String question) {
        String[] parts = question.split(" ");
        int first = Integer.parseInt(parts[0]);
        int second = Integer.parseInt(parts[2]);
        int shown = Integer.parseInt(parts[4]);
        if (parts[1].equals("+")) return first + second == shown;
        if (parts[1].equals("×")) return first * second == shown;
        return first - second == shown;
    }
}
