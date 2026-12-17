package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class SlicerGameTest {

    @Test
    public void swipingThroughACubeScores() {
        SlicerGame game = GameTestSupport.start(new SlicerGame(new Random(5)));
        game.getCubes().clear();
        game.addCubeForTest(500, 500, false);
        swipeHorizontally(game, 500);
        assertTrue(game.getScore() > 0);
    }

    @Test
    public void cuttingABlackCubeCostsALife() {
        SlicerGame game = GameTestSupport.start(new SlicerGame(new Random(5)));
        game.getCubes().clear();
        int livesBefore = game.getLives();
        game.addCubeForTest(500, 500, true);
        swipeHorizontally(game, 500);
        assertEquals(livesBefore - 1, game.getLives());
    }

    private void swipeHorizontally(SlicerGame game, float y) {
        game.onPointerDown(300, y);
        game.onPointerMove(450, y);
        game.onPointerMove(550, y);
        game.onPointerMove(700, y);
        game.onPointerUp(700, y);
    }
}
