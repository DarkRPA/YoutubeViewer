package com.eryos.youtuberviewer.ui.game;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;
import com.eryos.youtuberviewer.ui.game.games.AdSmashMiniGame;
import com.eryos.youtuberviewer.ui.game.games.ColorReflexGame;
import com.eryos.youtuberviewer.ui.game.games.CountGame;
import com.eryos.youtuberviewer.ui.game.games.PairsGame;
import com.eryos.youtuberviewer.ui.game.games.OnTimeGame;
import com.eryos.youtuberviewer.ui.game.games.KeysGame;
import com.eryos.youtuberviewer.ui.game.games.ReactGame;
import com.eryos.youtuberviewer.ui.game.games.MathsGame;
import com.eryos.youtuberviewer.ui.game.games.ColorMemoryGame;
import com.eryos.youtuberviewer.ui.game.games.SlicerGame;
import com.eryos.youtuberviewer.ui.game.games.ZigzagGame;
import com.eryos.youtuberviewer.ui.game.games.KnivesGame;
import com.eryos.youtuberviewer.ui.game.games.SnakeGame;
import com.eryos.youtuberviewer.ui.game.games.TowerGame;
import com.eryos.youtuberviewer.ui.game.games.FlapGame;
import com.eryos.youtuberviewer.ui.game.games.BounceGame;
import com.eryos.youtuberviewer.ui.game.games.KeepUpGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Lista de los minijuegos disponibles y creación de su lógica a partir del identificador.
 * Los identificadores deben coincidir con los valores de {@code minigame_choice_values} (Ajustes).
 */
public final class MiniGameCatalog {

    public static final String AD_SMASH = "adsmash";

    private static final String HIGH_SCORE_KEY_PREFIX = "high_scores_";
    /** Ad Smash conserva la clave de récords de antes de que hubiera varios juegos. */
    private static final String AD_SMASH_HIGH_SCORE_KEY = "ad_smash_high_scores";

    private static final List<MiniGameDefinition> DEFINITIONS = createDefinitions();

    private MiniGameCatalog() {
    }

    private static List<MiniGameDefinition> createDefinitions() {
        List<MiniGameDefinition> definitions = new ArrayList<>();
        definitions.add(new MiniGameDefinition(AD_SMASH, R.string.game_title, R.string.game_howto_adsmash,
                GamePalette.PURPLE, AD_SMASH_HIGH_SCORE_KEY));
        definitions.add(define("tower", R.string.game_name_tower, R.string.game_howto_tower, GamePalette.ORANGE));
        definitions.add(define("flap", R.string.game_name_flap, R.string.game_howto_flap, GamePalette.GREEN));
        definitions.add(define("bounce", R.string.game_name_bounce, R.string.game_howto_bounce, GamePalette.RED));
        definitions.add(define("slicer", R.string.game_name_slicer, R.string.game_howto_slicer, GamePalette.PINK));
        definitions.add(define("zigzag", R.string.game_name_zigzag, R.string.game_howto_zigzag, GamePalette.CYAN));
        definitions.add(define("knives", R.string.game_name_knives, R.string.game_howto_knives, GamePalette.GOLD));
        definitions.add(define("snake", R.string.game_name_snake, R.string.game_howto_snake, GamePalette.GREEN));
        definitions.add(define("keys", R.string.game_name_keys, R.string.game_howto_keys, GamePalette.PURPLE_LIGHT));
        definitions.add(define("keepup", R.string.game_name_keepup, R.string.game_howto_keepup, GamePalette.BLUE));
        definitions.add(define("react", R.string.game_name_react, R.string.game_howto_react, GamePalette.GREEN));
        definitions.add(define("maths", R.string.game_name_maths, R.string.game_howto_maths, GamePalette.BLUE));
        definitions.add(define("colormem", R.string.game_name_colormem, R.string.game_howto_colormem, GamePalette.GOLD));
        definitions.add(define("colorreflex", R.string.game_name_colorreflex, R.string.game_howto_colorreflex, GamePalette.PINK));
        definitions.add(define("count", R.string.game_name_count, R.string.game_howto_count, GamePalette.PURPLE_LIGHT));
        definitions.add(define("pairs", R.string.game_name_pairs, R.string.game_howto_pairs, GamePalette.CYAN));
        definitions.add(define("ontime", R.string.game_name_ontime, R.string.game_howto_ontime, GamePalette.GREEN));
        return Collections.unmodifiableList(definitions);
    }

    private static MiniGameDefinition define(String id, int nameRes, int instructionsRes, int accentColor) {
        return new MiniGameDefinition(id, nameRes, instructionsRes, accentColor, HIGH_SCORE_KEY_PREFIX + id);
    }

    /** @return Todos los juegos, en el orden en que aparecen en Ajustes */
    public static List<MiniGameDefinition> getDefinitions() {
        return DEFINITIONS;
    }

    /** @return Los identificadores de todos los juegos */
    public static List<String> getIds() {
        List<String> ids = new ArrayList<>();
        for (MiniGameDefinition definition : DEFINITIONS) ids.add(definition.getId());
        return ids;
    }

    /** @return La definición con ese id, o la de Ad Smash si no existe */
    public static MiniGameDefinition find(String id) {
        for (MiniGameDefinition definition : DEFINITIONS) {
            if (definition.getId().equals(id)) return definition;
        }
        return DEFINITIONS.get(0);
    }

    /**
     * Crea la lógica de un juego.
     * @param id Identificador del catálogo
     * @param random Fuente de aleatoriedad (fija en los tests)
     * @return Juego nuevo, aún sin empezar
     */
    public static MiniGame createGame(String id, Random random) {
        switch (id) {
            case "tower":
                return new TowerGame(random);
            case "flap":
                return new FlapGame(random);
            case "bounce":
                return new BounceGame(random);
            case "keepup":
                return new KeepUpGame(random);
            case "slicer":
                return new SlicerGame(random);
            case "zigzag":
                return new ZigzagGame(random);
            case "knives":
                return new KnivesGame(random);
            case "snake":
                return new SnakeGame(random);
            case "keys":
                return new KeysGame(random);
            case "react":
                return new ReactGame(random);
            case "maths":
                return new MathsGame(random);
            case "colormem":
                return new ColorMemoryGame(random);
            case "colorreflex":
                return new ColorReflexGame(random);
            case "count":
                return new CountGame(random);
            case "pairs":
                return new PairsGame(random);
            case "ontime":
                return new OnTimeGame(random);
            default:
                return new AdSmashMiniGame(random);
        }
    }
}
