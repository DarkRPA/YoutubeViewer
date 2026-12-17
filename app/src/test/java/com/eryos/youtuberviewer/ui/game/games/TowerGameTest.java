package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class TowerGameTest {

    @Test
    public void perfectDropKeepsTheWidthAndScores() {
        TowerGame game = GameTestSupport.start(new TowerGame(new Random(3)));
        float widthBefore = game.getTopFloor().width;
        game.moveBlockTo(game.getTopFloor().left);
        GameTestSupport.tap(game, 500, 500);
        assertFalse(game.isOver());
        assertTrue(game.getScore() >= 1);
        assertEquals(widthBefore, game.getTopFloor().width, 0.5f);
    }

    @Test
    public void droppingOutsideTheTowerEndsTheGame() {
        TowerGame game = GameTestSupport.start(new TowerGame(new Random(3)));
        game.moveBlockTo(game.getTopFloor().right() + 10);
        GameTestSupport.tap(game, 500, 500);
        assertTrue(game.isOver());
    }
}
