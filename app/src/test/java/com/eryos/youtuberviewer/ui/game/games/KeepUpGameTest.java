package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class KeepUpGameTest {

    @Test
    public void touchingTheBallScoresAndPushesItUp() {
        KeepUpGame game = GameTestSupport.start(new KeepUpGame(new Random(4)));
        GameTestSupport.advance(game, 300);
        float yBefore = game.getBallY();
        GameTestSupport.tap(game, game.getBallX(), game.getBallY());
        GameTestSupport.advance(game, 100);
        assertEquals(1, game.getScore());
        assertTrue(game.getBallY() < yBefore);
    }

    @Test
    public void touchingFarFromTheBallDoesNothing() {
        KeepUpGame game = GameTestSupport.start(new KeepUpGame(new Random(4)));
        GameTestSupport.tap(game, 0, 999);
        assertEquals(0, game.getScore());
    }

    @Test
    public void ballFallsWhenNobodyPlays() {
        assertTrue(GameTestSupport.endsWithoutInput(GameTestSupport.start(new KeepUpGame(new Random(4))), 20_000));
    }
}
