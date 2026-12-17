package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class ReactGameTest {

    @Test
    public void tappingTooEarlyGivesNoPoints() {
        ReactGame game = GameTestSupport.start(new ReactGame(new Random(10)));
        GameTestSupport.tap(game, 500, 500);
        assertEquals(ReactGame.Outcome.TOO_EARLY, game.getLastOutcome());
        assertEquals(0, game.getScore());
    }

    @Test
    public void fastReactionGivesPointsAndFiveRoundsEndTheGame() {
        ReactGame game = GameTestSupport.start(new ReactGame(new Random(10)));
        while (!game.isOver()) {
            game.update(GameTestSupport.FRAME_MILLIS);
            if (game.getPhase() == ReactGame.Phase.GO && game.getMillisInPhase() >= 200) GameTestSupport.tap(game, 500, 500);
        }
        // Cinco reacciones de unos 200 ms: unos 500 puntos cada una
        assertTrue(game.getScore() > 2000);
        assertTrue(game.getAverageReactionMillis() < 260);
    }

    @Test
    public void endsWhenNobodyPlays() {
        assertTrue(GameTestSupport.endsWithoutInput(GameTestSupport.start(new ReactGame(new Random(10))), 30_000));
    }
}
