package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.TimedMiniGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * "Parejas": doce cartas boca abajo (seis parejas de símbolos). Se dan la vuelta de dos en dos; si coinciden se
 * quedan descubiertas y suman puntos (más con racha), si no se vuelven a tapar. Al completar el tablero se suma un
 * extra y aparece uno nuevo. La partida dura un minuto.
 */
public class PairsGame extends TimedMiniGame {

    public static final int SYMBOL_COUNT = 6;
    private static final long DURATION_MILLIS = 60_000;
    private static final long MISMATCH_VISIBLE_MILLIS = 650;
    private static final long NEW_BOARD_DELAY_MILLIS = 600;
    private static final int BOARD_CLEAR_BONUS = 5;

    /** Una carta del tablero. */
    public static class Card {
        public final int symbol;
        public final GameRect bounds = new GameRect();
        public boolean faceUp;
        public boolean matched;
        /** Momento del último giro, para animarlo. */
        public long flippedAtMillis = -10_000;

        Card(int symbol) {
            this.symbol = symbol;
        }
    }

    private final List<Card> cards = new ArrayList<>();
    private Card firstPick;
    private Card secondPick;
    private long hideAtMillis = -1;
    private long newBoardAtMillis = -1;
    private int streak;
    private int boardsCleared;

    public PairsGame(Random random) {
        super(random, DURATION_MILLIS);
    }

    @Override
    protected void onTimedStart() {
        streak = 0;
        boardsCleared = 0;
        dealBoard();
    }

    /** Baraja seis parejas y las coloca en la cuadrícula. */
    private void dealBoard() {
        cards.clear();
        List<Integer> symbols = new ArrayList<>();
        for (int symbol = 0; symbol < SYMBOL_COUNT; symbol++) {
            symbols.add(symbol);
            symbols.add(symbol);
        }
        Collections.shuffle(symbols, random);
        for (Integer symbol : symbols) cards.add(new Card(symbol));
        firstPick = null;
        secondPick = null;
        hideAtMillis = -1;
        newBoardAtMillis = -1;
        layoutCards();
    }

    @Override
    protected void onAreaChanged() {
        layoutCards();
    }

    /** 4×3 en un área apaisada y 3×4 en una alta; cartas con proporción 4:5 centradas. */
    private void layoutCards() {
        if (cards.isEmpty()) return;
        boolean wide = width >= height;
        int columns = wide ? 4 : 3;
        int rows = wide ? 3 : 4;
        float gap = Math.min(width, height) * 0.025f;
        float cardWidth = Math.min((width - gap * (columns + 1)) / columns, ((height - gap * (rows + 1)) / rows) * 0.8f);
        float cardHeight = cardWidth * 1.25f;
        float gridWidth = cardWidth * columns + gap * (columns - 1);
        float gridHeight = cardHeight * rows + gap * (rows - 1);
        float left = (width - gridWidth) / 2;
        float top = (height - gridHeight) / 2;
        for (int index = 0; index < cards.size(); index++) {
            float cardLeft = left + (index % columns) * (cardWidth + gap);
            float cardTop = top + (index / columns) * (cardHeight + gap);
            cards.get(index).bounds.set(cardLeft, cardTop, cardLeft + cardWidth, cardTop + cardHeight);
        }
    }

    @Override
    protected void onTimedUpdate(long deltaMillis) {
        if (hideAtMillis >= 0 && elapsedMillis >= hideAtMillis) {
            flip(firstPick, false);
            flip(secondPick, false);
            firstPick = null;
            secondPick = null;
            hideAtMillis = -1;
        }
        if (newBoardAtMillis >= 0 && elapsedMillis >= newBoardAtMillis) dealBoard();
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver() || hideAtMillis >= 0 || newBoardAtMillis >= 0) return;
        for (Card card : cards) {
            if (card.bounds.contains(x, y)) {
                pick(card);
                return;
            }
        }
    }

    /** Da la vuelta a una carta y, si es la segunda, comprueba la pareja. */
    void pick(Card card) {
        if (card.faceUp || card.matched) return;
        flip(card, true);
        if (firstPick == null) {
            firstPick = card;
            emit(GameEvent.TONE);
            return;
        }
        secondPick = card;
        if (firstPick.symbol == card.symbol) {
            firstPick.matched = true;
            card.matched = true;
            streak++;
            addScore(2 + streak);
            emit(streak >= 3 ? GameEvent.BONUS : GameEvent.POSITIVE);
            particles.burst(card.bounds.centerX(), card.bounds.centerY(), PairsSymbols.colorOf(card.symbol), 12,
                    Math.min(width, height) * 0.001f, Math.min(width, height) * 0.01f);
            firstPick = null;
            secondPick = null;
            if (allMatched()) {
                boardsCleared++;
                addScore(BOARD_CLEAR_BONUS);
                emit(GameEvent.BONUS);
                newBoardAtMillis = elapsedMillis + NEW_BOARD_DELAY_MILLIS;
            }
        } else {
            streak = 0;
            emit(GameEvent.NEGATIVE);
            hideAtMillis = elapsedMillis + MISMATCH_VISIBLE_MILLIS;
        }
    }

    private void flip(Card card, boolean faceUp) {
        if (card == null) return;
        card.faceUp = faceUp;
        card.flippedAtMillis = elapsedMillis;
    }

    private boolean allMatched() {
        for (Card card : cards) {
            if (!card.matched) return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public List<Card> getCards() {
        return cards;
    }

    public int getBoardsCleared() {
        return boardsCleared;
    }

    @Override
    public int getComboLevel() {
        return Math.max(1, streak);
    }
}
