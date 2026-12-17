package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class FlapGameTest {

    @Test
    public void birdFallsToTheGroundWithoutFlapping() {
        assertTrue(GameTestSupport.endsWithoutInput(GameTestSupport.start(new FlapGame(new Random(1))), 10_000));
    }

    @Test
    public void flappingMovesTheBirdUp() {
        FlapGame game = GameTestSupport.start(new FlapGame(new Random(1)));
        float startY = game.getBirdY();
        GameTestSupport.tap(game, 500, 500);
        GameTestSupport.advance(game, 100);
        assertFalse(game.isOver());
        assertTrue(game.getBirdY() < startY);
    }
}
