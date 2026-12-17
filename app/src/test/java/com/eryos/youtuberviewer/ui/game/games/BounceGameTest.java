package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import org.junit.Test;

import java.util.Random;

public class BounceGameTest {

    @Test
    public void landingOnTheLineScores() {
        BounceGame game = GameTestSupport.start(new BounceGame(new Random(2)));
        game.placeForTest(500, 500);
        while (game.getScore() == 0 && !game.isOver()) game.update(GameTestSupport.FRAME_MILLIS);
        assertEquals(1, game.getScore());
    }

    @Test
    public void threeLandingsOffTheLineEndTheGame() {
        BounceGame game = GameTestSupport.start(new BounceGame(new Random(2)));
        for (long played = 0; played < 20_000 && !game.isOver(); played += GameTestSupport.FRAME_MILLIS) {
            game.placeForTest(50, 900);
            game.update(GameTestSupport.FRAME_MILLIS);
        }
        assertTrue(game.isOver());
        assertEquals(0, game.getScore());
    }

    @Test
    public void endsWhenNobodyPlays() {
        MiniGame game = GameTestSupport.start(new BounceGame(new Random(2)));
        assertTrue(GameTestSupport.endsWithoutInput(game, 60_000));
    }
}
