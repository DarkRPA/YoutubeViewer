package com.eryos.youtuberviewer.extractor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.eryos.youtuberviewer.innertube.PlayerResponseConverter;
import com.google.gson.Gson;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.io.IOException;
import java.util.List;

/**
 * Pruebas de la lista de subtítulos ofrecida al usuario.
 */
public class SubtitleOptionsBuilderTest {

    @Test
    public void ytDlpManualFirstWithDeviceLanguageOnTopAndOnlyUsefulAutomatic() {
        String json = "{\"id\":\"v\",\"formats\":[],"
                + "\"subtitles\":{\"en\":[" + track("json3", "en.json3") + "," + track("vtt", "en.vtt") + "],"
                + "\"es-419\":[" + track("vtt", "es.vtt") + "]},"
                + "\"automatic_captions\":{\"en-orig\":[" + track("vtt", "orig.vtt") + "],"
                + "\"es\":[" + track("vtt", "auto-es.vtt") + "],\"fr\":[" + track("vtt", "fr.vtt") + "],"
                + "\"de\":[" + track("vtt", "de.vtt") + "]}}";
        List<SubtitleOption> options = SubtitleOptionsBuilder.build(new Gson().fromJson(json, StreamInfo.class), "es");

        assertEquals(4, options.size());
        assertEquals("es-419", options.get(0).languageCode);
        assertFalse(options.get(0).automatic);
        assertEquals("https://x/en.vtt", options.get(1).vttUrl);
        assertTrue(options.get(2).automatic);
        assertEquals("en", options.get(2).languageCode);
        assertEquals("es", options.get(3).languageCode);
    }

    @Test
    public void fastPathCaptionsBecomeOptionsWithTranslationToDeviceLanguage() throws IOException {
        String response = "{\"playabilityStatus\":{\"status\":\"OK\"},"
                + "\"streamingData\":{\"hlsManifestUrl\":\"https://m/master.m3u8\"},"
                + "\"captions\":{\"playerCaptionsTracklistRenderer\":{\"captionTracks\":["
                + "{\"baseUrl\":\"https://t/de\",\"languageCode\":\"de-DE\",\"name\":{\"runs\":[{\"text\":\"Alemán\"}]}},"
                + "{\"baseUrl\":\"https://t/asr\",\"languageCode\":\"en\",\"kind\":\"asr\",\"name\":{\"runs\":[{\"text\":\"Inglés (auto)\"}]}}]}}}";
        StreamInfo info = new PlayerResponseConverter().convert("v", JsonParser.parseString(response), "ua");
        List<SubtitleOption> options = SubtitleOptionsBuilder.build(info, java.util.Locale.getDefault().getLanguage());

        assertTrue(options.size() >= 2);
        assertEquals("https://t/de&fmt=vtt", options.get(0).vttUrl);
        boolean hasOriginalAutomatic = false;
        for (SubtitleOption option : options) {
            if (option.automatic && option.vttUrl.equals("https://t/asr&fmt=vtt")) hasOriginalAutomatic = true;
        }
        assertTrue(hasOriginalAutomatic);
    }

    private static String track(String ext, String file) {
        return "{\"ext\":\"" + ext + "\",\"url\":\"https://x/" + file + "\",\"name\":\"" + file + "\"}";
    }
}
