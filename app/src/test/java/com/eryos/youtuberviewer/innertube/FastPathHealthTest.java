package com.eryos.youtuberviewer.innertube;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

/**
 * Pruebas de la desactivación temporal de la vía rápida tras fallos de descarga.
 */
public class FastPathHealthTest {

    @After
    public void resetState() {
        FastPathHealth.reset();
    }

    @Test
    public void disablesAfterRepeatedStreamFailures() {
        assertFalse(FastPathHealth.isTemporarilyDisabled());
        FastPathHealth.recordStreamFailure();
        assertFalse("Un único fallo puede ser puntual", FastPathHealth.isTemporarilyDisabled());
        FastPathHealth.recordStreamFailure();
        assertTrue(FastPathHealth.isTemporarilyDisabled());
    }

    @Test
    public void convertedStreamsAreMarkedAsFastPath() throws java.io.IOException {
        com.google.gson.JsonElement response = com.google.gson.JsonParser.parseString(
                "{\"playabilityStatus\":{\"status\":\"OK\"},\"streamingData\":{\"adaptiveFormats\":["
                        + "{\"itag\":140,\"url\":\"https://x/140\",\"mimeType\":\"audio/mp4; codecs=\\\"mp4a.40.2\\\"\",\"bitrate\":130000}]}}");
        assertTrue(new PlayerResponseConverter().convert("v", response, "ua").resolvedByFastPath);
    }
}
