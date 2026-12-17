package com.eryos.youtuberviewer.ui.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MiniGameCatalogTest {

    private static final int EXPECTED_GAMES = 17;

    @Test
    public void everyGameCanBeCreatedStartedAndPlayedForAWhile() {
        assertEquals(EXPECTED_GAMES, MiniGameCatalog.getIds().size());
        for (String id : MiniGameCatalog.getIds()) {
            MiniGame game = MiniGameCatalog.createGame(id, new Random(1));
            assertNotNull(id, game);
            game.setArea(1080, 1080);
            game.start();
            for (int frame = 0; frame < 120; frame++) {
                game.update(16);
                if (frame % 10 == 0) {
                    game.onPointerDown(540, 540);
                    game.onPointerUp(540, 540);
                }
            }
            assertFalse(id, game.getScore() < 0);
        }
    }

    @Test
    public void settingsListOffersRandomAndEveryGameInCatalogOrder() throws IOException {
        String arrays = new String(Files.readAllBytes(Paths.get("src/main/res/values/arrays.xml")), StandardCharsets.UTF_8);
        int start = arrays.indexOf("name=\"minigame_choice_values\"");
        String block = arrays.substring(start, arrays.indexOf("</string-array>", start));
        List<String> values = new ArrayList<>();
        Matcher matcher = Pattern.compile("<item>([^<]+)</item>").matcher(block);
        while (matcher.find()) values.add(matcher.group(1));

        List<String> expected = new ArrayList<>();
        expected.add(MiniGameSelector.CHOICE_RANDOM);
        expected.addAll(MiniGameCatalog.getIds());
        assertEquals(expected, values);
    }
}
