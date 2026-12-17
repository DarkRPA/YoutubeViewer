package com.eryos.youtuberviewer.ui.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class MiniGameSelectorTest {

    private static final List<String> IDS = Arrays.asList("a", "b", "c", "d");

    @Test
    public void fixedChoiceIsAlwaysReturned() {
        MiniGameSelector selector = new MiniGameSelector(new Random(1));
        for (int attempt = 0; attempt < 20; attempt++) assertEquals("c", selector.choose("c", "c", IDS));
    }

    @Test
    public void randomNeverRepeatsTheLastGameAndCoversAll() {
        MiniGameSelector selector = new MiniGameSelector(new Random(1));
        Set<String> seen = new HashSet<>();
        String last = "a";
        for (int attempt = 0; attempt < 200; attempt++) {
            String chosen = selector.choose(MiniGameSelector.CHOICE_RANDOM, last, IDS);
            assertNotEquals(last, chosen);
            seen.add(chosen);
            last = chosen;
        }
        assertEquals(new HashSet<>(IDS), seen);
    }

    @Test
    public void unknownFixedChoiceFallsBackToRandom() {
        MiniGameSelector selector = new MiniGameSelector(new Random(1));
        assertTrue(IDS.contains(selector.choose("desconocido", null, IDS)));
    }
}
