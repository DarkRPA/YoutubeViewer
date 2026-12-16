package com.eryos.youtuberviewer.innertube;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.eryos.youtuberviewer.extractor.BestBitrateFormatSelector;
import com.eryos.youtuberviewer.extractor.SelectedStreams;
import com.eryos.youtuberviewer.extractor.StreamFormat;
import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.extractor.VideoCodecFamily;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;

/**
 * Pruebas de la conversión de la respuesta del cliente iOS (vía rápida de los Shorts) al modelo de yt-dlp,
 * con una respuesta real de un Short vertical (URLs anonimizadas).
 */
public class PlayerResponseConverterTest {

    private static final String USER_AGENT = "test-agent";

    @Test
    public void convertsFormatsAndMetadata() throws IOException {
        StreamInfo info = new PlayerResponseConverter().convert("s01sTNsBzdQ", loadFixture(), USER_AGENT);

        assertEquals("VybexSonic", info.uploader);
        assertTrue(info.title.startsWith("Lofi Hip Hop Mix"));
        assertEquals(23, info.getFormatsOrEmpty().size());
        for (StreamFormat format : info.getFormatsOrEmpty()) {
            assertEquals("https", format.protocol);
            assertEquals(USER_AGENT, format.httpHeaders.get("User-Agent"));
            assertTrue(format.isVideoOnly() || format.isAudioOnly());
        }
    }

    @Test
    public void selectorPicksVertical1080pAndAudio() throws IOException {
        StreamInfo info = new PlayerResponseConverter().convert("s01sTNsBzdQ", loadFixture(), USER_AGENT);
        SelectedStreams selected = new BestBitrateFormatSelector(1080,
                EnumSet.of(VideoCodecFamily.AVC, VideoCodecFamily.VP9), null).select(info);

        assertNotNull(selected);
        assertEquals(1080, selected.getVideoFormat().getResolution());
        assertEquals(VideoCodecFamily.VP9, selected.getVideoFormat().getVideoCodecFamily());
        assertTrue(selected.hasSeparateAudio());
    }

    @Test
    public void livestreamUsesTheHlsMasterPlaylist() throws IOException {
        JsonElement live = JsonParser.parseString("{\"playabilityStatus\":{\"status\":\"OK\"},"
                + "\"videoDetails\":{\"title\":\"Directo\",\"author\":\"Canal\"},"
                + "\"streamingData\":{\"hlsManifestUrl\":\"https://manifest.example.invalid/master.m3u8\"}}");
        StreamInfo info = new PlayerResponseConverter().convert("live", live, USER_AGENT);
        SelectedStreams selected = new BestBitrateFormatSelector(1080, EnumSet.of(VideoCodecFamily.AVC), null).select(info);

        assertTrue(selected.isHls());
        assertEquals("https://manifest.example.invalid/master.m3u8", selected.getVideoFormat().url);
    }

    @Test(expected = IOException.class)
    public void unplayableResponseIsRejected() throws IOException {
        JsonElement loginRequired = JsonParser.parseString(
                "{\"playabilityStatus\":{\"status\":\"LOGIN_REQUIRED\",\"reason\":\"bot\"}}");
        new PlayerResponseConverter().convert("x", loginRequired, USER_AGENT);
    }

    @Test
    public void parsesMimeTypes() {
        assertEquals("webm", PlayerResponseConverter.parseContainer("video/webm; codecs=\"vp9\""));
        assertArrayEquals(new String[]{"avc1.42001E", "mp4a.40.2"},
                PlayerResponseConverter.parseCodecs("video/mp4; codecs=\"avc1.42001E, mp4a.40.2\""));
    }

    private JsonElement loadFixture() throws IOException {
        InputStream input = getClass().getClassLoader().getResourceAsStream("innertube/player_ios.json");
        assertNotNull(input);
        try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        }
    }
}
