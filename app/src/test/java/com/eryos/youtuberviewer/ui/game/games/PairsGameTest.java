package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class PairsGameTest {

    @Test
    public void boardHasSixPairs() {
        PairsGame game = GameTestSupport.start(new PairsGame(new Random(17)));
        int[] countBySymbol = new int[PairsGame.SYMBOL_COUNT];
        for (PairsGame.Card card : game.getCards()) countBySymbol[card.symbol]++;
        for (int count : countBySymbol) assertEquals(2, count);
    }

    @Test
    public void matchingPairStaysUpAndScores() {
        PairsGame game = GameTestSupport.start(new PairsGame(new Random(17)));
        PairsGame.Card first = game.getCards().get(0);
        game.pick(first);
        game.pick(findPartner(game, first));
        assertTrue(first.matched);
        assertTrue(game.getScore() > 0);
    }

    @Test
    public void mismatchedCardsTurnBackDown() {
        PairsGame game = GameTestSupport.start(new PairsGame(new Random(17)));
        PairsGame.Card first = game.getCards().get(0);
        PairsGame.Card other = findDifferent(game, first);
        game.pick(first);
        game.pick(other);
        GameTestSupport.advance(game, 1000);
        assertFalse(first.faceUp);
        assertFalse(other.faceUp);
        assertEquals(0, game.getScore());
    }

    @Test
    public void clearingTheBoardDealsANewOne() {
        PairsGame game = GameTestSupport.start(new PairsGame(new Random(17)));
        for (PairsGame.Card card : game.getCards()) {
            if (card.matched) continue;
            game.pick(card);
            game.pick(findPartner(game, card));
        }
        GameTestSupport.advance(game, 1000);
        assertEquals(1, game.getBoardsCleared());
        assertFalse(game.getCards().get(0).matched);
    }

    private PairsGame.Card findPartner(PairsGame game, PairsGame.Card card) {
        for (PairsGame.Card candidate : game.getCards()) {
            if (candidate != card && candidate.symbol == card.symbol) return candidate;
        }
        throw new AssertionError("Carta sin pareja");
    }

    private PairsGame.Card findDifferent(PairsGame game, PairsGame.Card card) {
        for (PairsGame.Card candidate : game.getCards()) {
            if (candidate.symbol != card.symbol) return candidate;
        }
        throw new AssertionError("Todas las cartas son iguales");
    }
}
