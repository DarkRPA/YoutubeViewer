package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.eryos.youtuberviewer.ui.game.core.GameRect;

import org.junit.Test;

import java.util.Random;

public class ColorMemoryGameTest {

    @Test
    public void repeatingTheSequenceScoresAndAddsAColor() {
        ColorMemoryGame game = GameTestSupport.start(new ColorMemoryGame(new Random(13)));
        waitForInput(game);
        int length = game.getSequence().size();
        for (int index = 0; index < length; index++) tapPad(game, game.getSequence().get(index));
        assertFalse(game.isOver());
        assertEquals(length, game.getScore());
        assertEquals(length + 1, game.getSequence().size());
        assertEquals(ColorMemoryGame.Phase.SHOWING, game.getPhase());
    }

    @Test
    public void wrongPadEndsTheGame() {
        ColorMemoryGame game = GameTestSupport.start(new ColorMemoryGame(new Random(13)));
        waitForInput(game);
        tapPad(game, (game.getSequence().get(0) + 1) % ColorMemoryGame.PAD_COUNT);
        assertTrue(game.isOver());
    }

    @Test
    public void waitingTooLongEndsTheGame() {
        ColorMemoryGame game = GameTestSupport.start(new ColorMemoryGame(new Random(13)));
        waitForInput(game);
        assertTrue(GameTestSupport.endsWithoutInput(game, ColorMemoryGame.INPUT_TIMEOUT_MILLIS + 100));
    }

    private void waitForInput(ColorMemoryGame game) {
        while (game.getPhase() != ColorMemoryGame.Phase.INPUT) game.update(GameTestSupport.FRAME_MILLIS);
    }

    private void tapPad(ColorMemoryGame game, int pad) {
        GameRect bounds = game.getPads()[pad];
        GameTestSupport.tap(game, bounds.centerX(), bounds.centerY());
    }
}
