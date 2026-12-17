package com.eryos.youtuberviewer.ui.game.games;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class SnakeGameTest {

    @Test
    public void eatingAFruitGrowsTheSnakeAndScores() {
        SnakeGame game = GameTestSupport.start(new SnakeGame(new Random(8)));
        int lengthBefore = game.getBody().size();
        SnakeGame.Cell head = game.getBody().get(0);
        game.placeFruitForTest(new SnakeGame.Cell(head.column + game.getDirectionX(), head.row + game.getDirectionY()));
        GameTestSupport.advance(game, 1000);
        assertTrue(game.getScore() > 0);
        assertTrue(game.getBody().size() > lengthBefore);
    }

    @Test
    public void hittingTheWallEndsTheGame() {
        SnakeGame game = GameTestSupport.start(new SnakeGame(new Random(8)));
        game.placeFruitForTest(new SnakeGame.Cell(0, 0));
        assertTrue(GameTestSupport.endsWithoutInput(game, 30_000));
    }
}
