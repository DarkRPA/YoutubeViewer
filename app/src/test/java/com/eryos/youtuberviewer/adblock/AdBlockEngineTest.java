package com.eryos.youtuberviewer.adblock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;

/**
 * Pruebas del analizador de listas y del motor de bloqueo.
 */
public class AdBlockEngineTest {

    private static final String SAMPLE_LIST = String.join("\n",
            "! Comentario",
            "[Adblock Plus 2.0]",
            "||doubleclick.net^",
            "||youtube.com/pagead/",
            "||youtube.com/api/stats/qoe?*adformat",
            "/generic-banner/*",
            "@@||allowed.doubleclick.net^",
            "||onlyothersite.com^$domain=example.com",
            "/regex[0-9]+/",
            "youtube.com##ytm-promoted-video-renderer",
            "##.generic-ad",
            "example.com##.not-for-youtube",
            "youtube.com##+js(json-prune, adPlacements)");

    private FilterListParser parser;
    private AdBlockEngine engine;

    @Before
    public void parseSampleList() throws IOException {
        parser = new FilterListParser();
        parser.parse(new StringReader(SAMPLE_LIST), false);
        engine = parser.buildEngine();
    }

    @Test
    public void blocksDomainAndSubdomains() {
        assertTrue(engine.shouldBlock("doubleclick.net", "https://doubleclick.net/x"));
        assertTrue(engine.shouldBlock("ad.g.doubleclick.net", "https://ad.g.doubleclick.net/pagead/id"));
        assertFalse(engine.shouldBlock("notdoubleclick.net", "https://notdoubleclick.net/"));
    }

    @Test
    public void exceptionsHavePriority() {
        assertFalse(engine.shouldBlock("allowed.doubleclick.net", "https://allowed.doubleclick.net/x"));
    }

    @Test
    public void blocksAnchoredPathRules() {
        assertTrue(engine.shouldBlock("www.youtube.com", "https://www.youtube.com/pagead/viewthroughconversion/1"));
        assertTrue(engine.shouldBlock("m.youtube.com", "https://m.youtube.com/api/stats/qoe?event=x&adformat=15"));
        assertFalse(engine.shouldBlock("m.youtube.com", "https://m.youtube.com/api/stats/qoe?event=x"));
        assertFalse(engine.shouldBlock("m.youtube.com", "https://m.youtube.com/watch?v=abc"));
    }

    @Test
    public void blocksGenericPathRules() {
        assertTrue(engine.shouldBlock("cdn.example.org", "https://cdn.example.org/generic-banner/a.png"));
    }

    @Test
    public void ignoresUnsupportedRules() {
        assertFalse(engine.shouldBlock("onlyothersite.com", "https://onlyothersite.com/"));
        assertFalse(engine.shouldBlock("x.com", "https://x.com/regex123/"));
    }

    @Test
    public void collectsOnlyYoutubeAndGenericCosmeticSelectors() {
        assertEquals(2, parser.getCosmeticSelectors().size());
        assertTrue(parser.getCosmeticSelectors().contains("ytm-promoted-video-renderer"));
        assertTrue(parser.getCosmeticSelectors().contains(".generic-ad"));
    }

    @Test
    public void domainRulesOnlyModeSkipsPatternsAndCosmetics() throws IOException {
        FilterListParser domainOnlyParser = new FilterListParser();
        domainOnlyParser.parse(new StringReader(SAMPLE_LIST), true);
        AdBlockEngine domainOnlyEngine = domainOnlyParser.buildEngine();

        assertTrue(domainOnlyEngine.shouldBlock("doubleclick.net", "https://doubleclick.net/"));
        assertFalse(domainOnlyEngine.shouldBlock("www.youtube.com", "https://www.youtube.com/pagead/x"));
        assertTrue(domainOnlyParser.getCosmeticSelectors().isEmpty());
    }
}
