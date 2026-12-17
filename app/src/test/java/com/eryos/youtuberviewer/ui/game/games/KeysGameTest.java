package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class KeysGameTest {

    @Test
    public void tappingTheDarkKeyScores() {
        KeysGame game = GameTestSupport.start(new KeysGame(new Random(9)));
        KeysGame.Row row = game.getLowestPendingRow();
        GameTestSupport.tap(game, keyCenterX(game, row.keyColumn), row.top + game.getRowHeight() / 2);
        assertEquals(1, game.getScore());
        assertFalse(game.isOver());
    }

    @Test
    public void tappingAnEmptyCellEndsTheGame() {
        KeysGame game = GameTestSupport.start(new KeysGame(new Random(9)));
        KeysGame.Row row = game.getLowestPendingRow();
        int emptyColumn = (row.keyColumn + 1) % KeysGame.COLUMNS;
        GameTestSupport.tap(game, keyCenterX(game, emptyColumn), row.top + game.getRowHeight() / 2);
        assertTrue(game.isOver());
    }

    @Test
    public void lettingAKeyEscapeEndsTheGame() {
        assertTrue(GameTestSupport.endsWithoutInput(GameTestSupport.start(new KeysGame(new Random(9))), 10_000));
    }

    private float keyCenterX(KeysGame game, int column) {
        return (column + 0.5f) * game.getColumnWidth();
    }
}
