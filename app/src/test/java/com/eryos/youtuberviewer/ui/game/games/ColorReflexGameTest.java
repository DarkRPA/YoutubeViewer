package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import com.eryos.youtuberviewer.ui.game.core.GameRect;

import org.junit.Test;

import java.util.Random;

public class ColorReflexGameTest {

    @Test
    public void tappingTheColorTheWordSaysScores() {
        ColorReflexGame game = GameTestSupport.start(new ColorReflexGame(new Random(14)));
        tapButtonWithColor(game, game.getWordIndex());
        assertEquals(1, game.getScore());
    }

    @Test
    public void tappingAnotherColorCostsTime() {
        ColorReflexGame game = GameTestSupport.start(new ColorReflexGame(new Random(14)));
        long remainingBefore = game.getRemainingMillis();
        tapButtonWithColor(game, (game.getWordIndex() + 1) % ColorReflexGame.COLOR_NAMES.length);
        assertEquals(0, game.getScore());
        assertEquals(remainingBefore - 2000, game.getRemainingMillis());
    }

    @Test
    public void mostWordsUseAMisleadingInk() {
        ColorReflexGame game = GameTestSupport.start(new ColorReflexGame(new Random(15)));
        int mismatches = 0;
        for (int question = 0; question < 100; question++) {
            if (game.getWordIndex() != game.getInkIndex()) mismatches++;
            game.nextQuestion();
        }
        assertNotEquals(0, mismatches);
        assertEquals(true, mismatches > 50);
    }

    private void tapButtonWithColor(ColorReflexGame game, int colorIndex) {
        for (int index = 0; index < game.getButtons().length; index++) {
            if (game.getButtonColors()[index] != colorIndex) continue;
            GameRect button = game.getButtons()[index];
            GameTestSupport.tap(game, button.centerX(), button.centerY());
            return;
        }
    }
}
