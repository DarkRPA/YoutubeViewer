package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class KnivesGameTest {

    @Test
    public void knifeSticksAndAnotherAtTheSameSpotEndsTheGame() {
        KnivesGame game = GameTestSupport.start(new KnivesGame(new Random(7)));
        int stuckBefore = game.getStuckKnives().size();
        throwWithFrozenLog(game);
        assertFalse(game.isOver());
        assertEquals(stuckBefore + 1, game.getStuckKnives().size());
        assertEquals(1, game.getScore());

        throwWithFrozenLog(game);
        assertTrue(game.isOver());
    }

    @Test
    public void throwingEveryKnifeAdvancesTheLevel() {
        KnivesGame game = GameTestSupport.start(new KnivesGame(new Random(7)));
        float rotation = 0;
        while (game.getLevel() == 1 && !game.isOver()) {
            if (game.isBreakingLevel()) {
                game.update(GameTestSupport.FRAME_MILLIS);
                continue;
            }
            rotation += 40;
            game.setLogRotationForTest(rotation);
            GameTestSupport.tap(game, 500, 500);
            while (game.isKnifeFlying()) {
                game.setLogRotationForTest(rotation);
                game.update(GameTestSupport.FRAME_MILLIS);
            }
        }
        assertFalse(game.isOver());
        assertEquals(2, game.getLevel());
    }

    /** Lanza un cuchillo con el tronco sin girar, para que todos lleguen al mismo punto. */
    private void throwWithFrozenLog(KnivesGame game) {
        game.setLogRotationForTest(0);
        GameTestSupport.tap(game, 500, 500);
        while (game.isKnifeFlying()) {
            game.setLogRotationForTest(0);
            game.update(GameTestSupport.FRAME_MILLIS);
        }
    }
}
