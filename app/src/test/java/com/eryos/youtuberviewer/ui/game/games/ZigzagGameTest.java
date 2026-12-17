package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class ZigzagGameTest {

    @Test
    public void tappingChangesDirection() {
        ZigzagGame game = GameTestSupport.start(new ZigzagGame(new Random(6)));
        int direction = game.getDirection();
        GameTestSupport.tap(game, 500, 500);
        assertEquals(-direction, game.getDirection());
    }

    @Test
    public void ballLeavesThePathWhenNobodyPlays() {
        assertTrue(GameTestSupport.endsWithoutInput(GameTestSupport.start(new ZigzagGame(new Random(6))), 30_000));
    }
}
