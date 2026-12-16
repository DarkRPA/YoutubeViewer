package com.eryos.youtuberviewer.ui.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

/**
 * Pruebas de las reglas del minijuego "Caza-anuncios".
 */
public class AdSmashGameTest {

    private static final float WIDTH = 1000;
    private static final float HEIGHT = 2000;

    @Test
    public void firstTapStartsTheGameAndSpawnsAnAd() {
        AdSmashGame game = new AdSmashGame(new Random(1));
        assertEquals(AdSmashGame.State.WAITING_FIRST_TAP, game.getState());

        game.tap(0, 0, WIDTH, HEIGHT);

        assertEquals(AdSmashGame.State.PLAYING, game.getState());
        assertEquals(1, game.getAds().size());
    }

    @Test
    public void tappingAnAdScoresAndCreatesParticles() {
        AdSmashGame game = startedGame();
        AdSmashGame.FallingAd ad = game.getAds().get(0);
        game.update(500, WIDTH, HEIGHT);

        boolean smashed = game.tap(ad.centerX, ad.centerY, WIDTH, HEIGHT);

        assertTrue(smashed);
        assertTrue(game.getScore() >= 1);
        assertFalse(game.getParticles().isEmpty());
        assertFalse(game.getAds().contains(ad));
    }

    @Test
    public void consecutiveSmashesBuildACombo() {
        AdSmashGame game = startedGame();
        AdSmashGame.FallingAd first = game.getAds().get(0);
        game.tap(first.centerX, first.centerY, WIDTH, HEIGHT);
        int firstMultiplier = game.getComboMultiplier();

        game.update(1100, WIDTH, HEIGHT);
        AdSmashGame.FallingAd second = game.getAds().get(game.getAds().size() - 1);
        game.update(10, WIDTH, HEIGHT);
        // Tras 1,1 s el combo ya caducó: el segundo vuelve a x1
        game.tap(second.centerX, second.centerY, WIDTH, HEIGHT);
        assertEquals(1, firstMultiplier);
        assertEquals(1, game.getComboMultiplier());
    }

    @Test
    public void missingTapsWhereThereIsNoAdDoesNothing() {
        AdSmashGame game = startedGame();
        assertFalse(game.tap(-500, -500, WIDTH, HEIGHT));
        assertEquals(0, game.getScore());
    }

    @Test
    public void adsReachingTheFloorCostLivesUntilGameOver() {
        AdSmashGame game = startedGame();
        for (int step = 0; step < 400 && game.getState() == AdSmashGame.State.PLAYING; step++) {
            game.update(100, WIDTH, HEIGHT);
        }
        assertEquals(AdSmashGame.State.GAME_OVER, game.getState());
        assertEquals(0, game.getLives());

        game.tap(0, 0, WIDTH, HEIGHT);
        assertEquals(AdSmashGame.State.WAITING_FIRST_TAP, game.getState());
        assertEquals(AdSmashGame.INITIAL_LIVES, game.getLives());
    }

    private AdSmashGame startedGame() {
        AdSmashGame game = new AdSmashGame(new Random(42));
        game.tap(0, 0, WIDTH, HEIGHT);
        return game;
    }
}
