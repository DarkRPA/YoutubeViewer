package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class OnTimeGameTest {

    @Test
    public void tappingInTheCenterOfTheZoneIsPerfect() {
        OnTimeGame game = GameTestSupport.start(new OnTimeGame(new Random(18)));
        game.setNeedleForTest(game.getZoneCenter());
        GameTestSupport.tap(game, 500, 500);
        assertEquals(2, game.getScore());
        assertTrue(game.wasLastTapPerfect());
    }

    @Test
    public void tappingOutsideTheZoneCostsALife() {
        OnTimeGame game = GameTestSupport.start(new OnTimeGame(new Random(18)));
        float outside = game.getZoneCenter() > 0.5f ? 0f : 1f;
        game.setNeedleForTest(outside);
        GameTestSupport.tap(game, 500, 500);
        assertEquals(0, game.getScore());
        assertEquals(OnTimeGame.MAX_LIVES - 1, game.getLives());
    }

    @Test
    public void zoneShrinksWithHits() {
        OnTimeGame game = GameTestSupport.start(new OnTimeGame(new Random(18)));
        float initialWidth = game.getZoneWidth();
        for (int hit = 0; hit < 5; hit++) {
            game.setNeedleForTest(game.getZoneCenter());
            GameTestSupport.tap(game, 500, 500);
        }
        assertTrue(game.getZoneWidth() < initialWidth);
    }

    @Test
    public void ignoringTheZoneEndsTheGame() {
        assertTrue(GameTestSupport.endsWithoutInput(GameTestSupport.start(new OnTimeGame(new Random(18))), 60_000));
    }
}
