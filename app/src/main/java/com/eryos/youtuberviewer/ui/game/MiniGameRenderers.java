package com.eryos.youtuberviewer.ui.game;

import com.eryos.youtuberviewer.ui.game.core.MiniGame;
import com.eryos.youtuberviewer.ui.game.core.MiniGameRenderer;
import com.eryos.youtuberviewer.ui.game.games.AdSmashMiniGame;
import com.eryos.youtuberviewer.ui.game.games.AdSmashRenderer;
import com.eryos.youtuberviewer.ui.game.games.ColorReflexGame;
import com.eryos.youtuberviewer.ui.game.games.ColorReflexRenderer;
import com.eryos.youtuberviewer.ui.game.games.CountGame;
import com.eryos.youtuberviewer.ui.game.games.CountRenderer;
import com.eryos.youtuberviewer.ui.game.games.PairsGame;
import com.eryos.youtuberviewer.ui.game.games.PairsRenderer;
import com.eryos.youtuberviewer.ui.game.games.OnTimeGame;
import com.eryos.youtuberviewer.ui.game.games.OnTimeRenderer;
import com.eryos.youtuberviewer.ui.game.games.KeysGame;
import com.eryos.youtuberviewer.ui.game.games.KeysRenderer;
import com.eryos.youtuberviewer.ui.game.games.ReactGame;
import com.eryos.youtuberviewer.ui.game.games.ReactRenderer;
import com.eryos.youtuberviewer.ui.game.games.MathsGame;
import com.eryos.youtuberviewer.ui.game.games.MathsRenderer;
import com.eryos.youtuberviewer.ui.game.games.ColorMemoryGame;
import com.eryos.youtuberviewer.ui.game.games.ColorMemoryRenderer;
import com.eryos.youtuberviewer.ui.game.games.SlicerGame;
import com.eryos.youtuberviewer.ui.game.games.SlicerRenderer;
import com.eryos.youtuberviewer.ui.game.games.ZigzagGame;
import com.eryos.youtuberviewer.ui.game.games.ZigzagRenderer;
import com.eryos.youtuberviewer.ui.game.games.KnivesGame;
import com.eryos.youtuberviewer.ui.game.games.KnivesRenderer;
import com.eryos.youtuberviewer.ui.game.games.SnakeGame;
import com.eryos.youtuberviewer.ui.game.games.SnakeRenderer;
import com.eryos.youtuberviewer.ui.game.games.TowerGame;
import com.eryos.youtuberviewer.ui.game.games.TowerRenderer;
import com.eryos.youtuberviewer.ui.game.games.FlapGame;
import com.eryos.youtuberviewer.ui.game.games.FlapRenderer;
import com.eryos.youtuberviewer.ui.game.games.BounceGame;
import com.eryos.youtuberviewer.ui.game.games.BounceRenderer;
import com.eryos.youtuberviewer.ui.game.games.KeepUpGame;
import com.eryos.youtuberviewer.ui.game.games.KeepUpRenderer;

/**
 * Crea el renderer que corresponde a la lógica de cada juego (parte Android del catálogo).
 */
public final class MiniGameRenderers {

    private MiniGameRenderers() {
    }

    /**
     * @param game Lógica creada por {@link MiniGameCatalog#createGame}
     * @return Su renderer
     * @throws IllegalArgumentException Si el juego no tiene renderer (falta registrarlo aquí)
     */
    public static MiniGameRenderer create(MiniGame game) {
        if (game instanceof AdSmashMiniGame) return new AdSmashRenderer((AdSmashMiniGame) game);
        if (game instanceof TowerGame) return new TowerRenderer((TowerGame) game);
        if (game instanceof FlapGame) return new FlapRenderer((FlapGame) game);
        if (game instanceof BounceGame) return new BounceRenderer((BounceGame) game);
        if (game instanceof KeepUpGame) return new KeepUpRenderer((KeepUpGame) game);
        if (game instanceof SlicerGame) return new SlicerRenderer((SlicerGame) game);
        if (game instanceof ZigzagGame) return new ZigzagRenderer((ZigzagGame) game);
        if (game instanceof KnivesGame) return new KnivesRenderer((KnivesGame) game);
        if (game instanceof SnakeGame) return new SnakeRenderer((SnakeGame) game);
        if (game instanceof KeysGame) return new KeysRenderer((KeysGame) game);
        if (game instanceof ReactGame) return new ReactRenderer((ReactGame) game);
        if (game instanceof MathsGame) return new MathsRenderer((MathsGame) game);
        if (game instanceof ColorMemoryGame) return new ColorMemoryRenderer((ColorMemoryGame) game);
        if (game instanceof ColorReflexGame) return new ColorReflexRenderer((ColorReflexGame) game);
        if (game instanceof CountGame) return new CountRenderer((CountGame) game);
        if (game instanceof PairsGame) return new PairsRenderer((PairsGame) game);
        if (game instanceof OnTimeGame) return new OnTimeRenderer((OnTimeGame) game);
        throw new IllegalArgumentException("Juego sin renderer: " + game.getClass().getSimpleName());
    }
}
