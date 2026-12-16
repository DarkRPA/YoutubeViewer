package com.eryos.youtuberviewer.sponsorblock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.util.List;

/**
 * Pruebas del análisis de la respuesta por prefijo de hash de SponsorBlock.
 */
public class SponsorBlockClientTest {

    private static final String HASH_PREFIX_RESPONSE = "["
            + "{\"videoID\":\"otherVideo\",\"segments\":[{\"segment\":[1.0,5.0],\"category\":\"sponsor\",\"actionType\":\"skip\",\"UUID\":\"x\"}]},"
            + "{\"videoID\":\"wantedVideo\",\"segments\":["
            + "{\"segment\":[10.5,40.25],\"category\":\"sponsor\",\"actionType\":\"skip\",\"UUID\":\"a\"},"
            + "{\"segment\":[60.0,70.0],\"category\":\"poi_highlight\",\"actionType\":\"poi\",\"UUID\":\"b\"},"
            + "{\"segment\":[90.0,80.0],\"category\":\"selfpromo\",\"actionType\":\"skip\",\"UUID\":\"c\"}"
            + "]}]";

    @Test
    public void keepsOnlyValidSkipSegmentsOfRequestedVideo() throws IOException {
        List<SponsorSegment> segments = new SponsorBlockClient().parseHashPrefixResponse(HASH_PREFIX_RESPONSE, "wantedVideo");

        assertEquals(1, segments.size());
        assertEquals("a", segments.get(0).UUID);
        assertEquals(10500, segments.get(0).getStartMillis());
        assertEquals(40250, segments.get(0).getEndMillis());
    }

    @Test
    public void returnsEmptyListWhenVideoNotInResponse() throws IOException {
        assertTrue(new SponsorBlockClient().parseHashPrefixResponse(HASH_PREFIX_RESPONSE, "missing").isEmpty());
    }

    @Test(expected = IOException.class)
    public void rejectsInvalidJson() throws IOException {
        new SponsorBlockClient().parseHashPrefixResponse("{not json", "wantedVideo");
    }
}
