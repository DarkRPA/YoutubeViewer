package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.AdSmashGame;
import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.List;
import java.util.Random;

/**
 * Adapta el juego original "Caza-anuncios" ({@link AdSmashGame}, con su propia lógica y tests) al marco común
 * de minijuegos: el anfitrión se encarga ahora de la presentación y de la pantalla final.
 */
public class AdSmashMiniGame extends MiniGame {

    private final AdSmashGame game;

    public AdSmashMiniGame(Random random) {
        super(random);
        game = new AdSmashGame(random);
    }

    /** @return La lógica original, para que el renderer dibuje anuncios y partículas */
    public AdSmashGame getAdSmashGame() {
        return game;
    }

    @Override
    protected void onStart() {
        game.reset();
        // El primer toque del juego original solo sirve para empezar: se simula fuera del área
        game.tap(-1, -1, width, height);
        forwardEvents();
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        game.update(deltaMillis, width, height);
        forwardEvents();
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        game.tap(x, y, width, height);
        forwardEvents();
    }

    /**
     * Traduce los sucesos del juego original a los comunes y termina la partida cuando él la termina.
     */
    private void forwardEvents() {
        setScore(game.getScore());
        List<AdSmashGame.Event> events = game.consumeEvents();
        for (AdSmashGame.Event event : events) {
            if (event == AdSmashGame.Event.SMASH) emit(GameEvent.POSITIVE);
            if (event == AdSmashGame.Event.BONUS) emit(GameEvent.BONUS);
            if (event == AdSmashGame.Event.LIFE_LOST) emit(GameEvent.NEGATIVE);
            if (event == AdSmashGame.Event.LIFE_GAINED) emit(GameEvent.LIFE_GAINED);
            if (event == AdSmashGame.Event.ERRATIC_STARTED) emit(GameEvent.SPECIAL);
        }
        if (game.getState() == AdSmashGame.State.GAME_OVER) endGame();
    }

    @Override
    public int getLives() {
        return game.getLives();
    }

    @Override
    public int getMaxLives() {
        return AdSmashGame.MAX_LIVES;
    }

    @Override
    public int getComboLevel() {
        return game.getComboMultiplier();
    }

    @Override
    public long getMillisSinceHit() {
        return game.getMillisSinceLifeLost();
    }
}
