package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class CountGameTest {

    @Test
    public void roundShowsTheRightNumberOfTargetDots() {
        CountGame game = GameTestSupport.start(new CountGame(new Random(16)));
        int targets = 0;
        for (CountGame.Dot dot : game.getDots()) {
            if (dot.isTarget) targets++;
        }
        assertEquals(game.getTargetCount(), targets);
        assertTrue(game.getCorrectOptionIndex() >= 0);
    }

    @Test
    public void rightAnswerGivesAtLeastTenPoints() {
        CountGame game = GameTestSupport.start(new CountGame(new Random(16)));
        waitForQuestion(game);
        game.choose(game.getCorrectOptionIndex());
        assertTrue(game.getScore() >= 10);
    }

    @Test
    public void wrongAnswerGivesNoPoints() {
        CountGame game = GameTestSupport.start(new CountGame(new Random(16)));
        waitForQuestion(game);
        game.choose((game.getCorrectOptionIndex() + 1) % CountGame.OPTION_COUNT);
        assertEquals(0, game.getScore());
    }

    @Test
    public void unansweredRoundsTimeOutUntilTheGameEnds() {
        assertTrue(GameTestSupport.endsWithoutInput(GameTestSupport.start(new CountGame(new Random(16))), 120_000));
    }

    private void waitForQuestion(CountGame game) {
        while (game.getPhase() != CountGame.Phase.ASK) game.update(GameTestSupport.FRAME_MILLIS);
    }
}
