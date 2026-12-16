package com.eryos.youtuberviewer.ui.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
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
    public void smashingANormalAdScoresAndEmitsSmashEvent() {
        AdSmashGame game = startedGame();
        AdSmashGame.FallingAd ad = game.getAds().get(0);

        assertTrue(game.tap(ad.centerX, ad.centerY, WIDTH, HEIGHT));

        assertEquals(1, game.getScore());
        assertFalse(game.getParticles().isEmpty());
        assertTrue(game.consumeEvents().contains(AdSmashGame.Event.SMASH));
    }

    @Test
    public void tappingAVirusCostsALife() {
        AdSmashGame game = startedGame();
        AdSmashGame.FallingAd virus = game.spawnAd(AdSmashGame.AdKind.VIRUS, WIDTH, HEIGHT);
        virus.centerY = 500;

        game.tap(virus.centerX, virus.centerY, WIDTH, HEIGHT);

        assertEquals(AdSmashGame.MAX_LIVES - 1, game.getLives());
        assertEquals(0, game.getScore());
        assertTrue(game.consumeEvents().contains(AdSmashGame.Event.LIFE_LOST));
    }

    @Test
    public void lettingBadAdsFallHasNoPenalty() {
        AdSmashGame game = startedGame();
        game.getAds().clear();
        AdSmashGame.FallingAd virus = game.spawnAd(AdSmashGame.AdKind.VIRUS, WIDTH, HEIGHT);
        virus.centerY = HEIGHT + virus.height;

        game.update(1, WIDTH, HEIGHT);

        assertEquals(AdSmashGame.MAX_LIVES, game.getLives());
    }

    @Test
    public void tappingAGlitchStartsErraticModeThatExpires() {
        AdSmashGame game = startedGame();
        AdSmashGame.FallingAd glitch = game.spawnAd(AdSmashGame.AdKind.GLITCH, WIDTH, HEIGHT);
        glitch.centerY = 400;

        game.tap(glitch.centerX, glitch.centerY, WIDTH, HEIGHT);
        assertTrue(game.isErratic());
        assertTrue(game.consumeEvents().contains(AdSmashGame.Event.ERRATIC_STARTED));

        game.update(AdSmashGame.ERRATIC_DURATION_MILLIS + 10, WIDTH, HEIGHT);
        assertFalse(game.isErratic());
    }

    @Test
    public void heartRestoresALifeButNeverAboveTheMaximum() {
        AdSmashGame game = startedGame();
        AdSmashGame.FallingAd virus = game.spawnAd(AdSmashGame.AdKind.VIRUS, WIDTH, HEIGHT);
        virus.centerY = 300;
        game.tap(virus.centerX, virus.centerY, WIDTH, HEIGHT);
        assertEquals(2, game.getLives());

        for (int heartNumber = 0; heartNumber < 3; heartNumber++) {
            AdSmashGame.FallingAd heart = game.spawnAd(AdSmashGame.AdKind.HEART, WIDTH, HEIGHT);
            heart.centerY = 900;
            game.tap(heart.centerX, heart.centerY, WIDTH, HEIGHT);
        }
        assertEquals(AdSmashGame.MAX_LIVES, game.getLives());
    }

    @Test
    public void speedIncreasesOverTimeUpToTheCap() {
        AdSmashGame game = startedGame();
        float initial = game.getSpeedMultiplier();
        game.update(20_000, WIDTH, HEIGHT);
        float later = game.getSpeedMultiplier();
        assertTrue(later > initial);
        assertTrue(game.getLevel() > 1);

        for (int step = 0; step < 600; step++) {
            game.update(1000, WIDTH, HEIGHT);
            game.getAds().clear();
        }
        assertEquals(AdSmashGame.MAX_SPEED_MULTIPLIER, game.getSpeedMultiplier(), 0.0001f);
    }

    @Test
    public void goodAdsReachingTheFloorEndTheGameAfterThreeLives() {
        AdSmashGame game = startedGame();
        for (int lifeNumber = 0; lifeNumber < AdSmashGame.MAX_LIVES; lifeNumber++) {
            game.getAds().clear();
            AdSmashGame.FallingAd normal = game.spawnAd(AdSmashGame.AdKind.NORMAL, WIDTH, HEIGHT);
            normal.centerY = HEIGHT + normal.height;
            game.update(1, WIDTH, HEIGHT);
        }
        assertEquals(AdSmashGame.State.GAME_OVER, game.getState());
        List<AdSmashGame.Event> events = game.consumeEvents();
        assertTrue(events.contains(AdSmashGame.Event.GAME_OVER));

        // Un toque inmediato no reinicia (evita reinicios accidentales); tras la pausa sí
        game.tap(0, 0, WIDTH, HEIGHT);
        assertEquals(AdSmashGame.State.GAME_OVER, game.getState());
        game.update(800, WIDTH, HEIGHT);
        game.tap(0, 0, WIDTH, HEIGHT);
        assertEquals(AdSmashGame.State.WAITING_FIRST_TAP, game.getState());
        assertEquals(AdSmashGame.MAX_LIVES, game.getLives());
    }

    @Test
    public void highScoreTableKeepsTheBestFiveInOrder() {
        HighScoreTable table = HighScoreTable.fromSerialized("10,50,x,30");
        assertEquals(50, table.getBest());
        assertEquals(1, table.add(80));
        table.add(5);
        table.add(40);
        assertEquals(-1, table.add(1));
        assertEquals("80,50,40,30,10", table.serialize());
        assertEquals(-1, table.add(0));
    }

    private AdSmashGame startedGame() {
        AdSmashGame game = new AdSmashGame(new Random(42));
        game.tap(0, 0, WIDTH, HEIGHT);
        game.getAds().get(0).centerY = 600;
        return game;
    }
}
