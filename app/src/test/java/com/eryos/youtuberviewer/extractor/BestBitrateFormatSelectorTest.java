package com.eryos.youtuberviewer.extractor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Before;
import org.junit.Test;

import java.util.EnumSet;

/**
 * Pruebas del selector de streams con una salida reducida de {@code yt-dlp --dump-json}.
 */
public class BestBitrateFormatSelectorTest {

    private static final String SAMPLE_DUMP_JSON = "{"
            + "\"id\":\"abc123\",\"title\":\"Vídeo de prueba\",\"duration\":120.0,"
            + "\"formats\":["
            + format("18", "https", "avc1.42001E", "mp4a.40.2", 360, 30, 500, null, null, "SDR")
            + "," + format("137", "https", "avc1.640028", "none", 1080, 30, 4500, null, null, "SDR")
            + "," + format("248", "https", "vp9", "none", 1080, 30, 2800, null, null, "SDR")
            + "," + format("399", "https", "av01.0.08M.08", "none", 1080, 30, 2200, null, null, "SDR")
            + "," + format("299", "https", "avc1.64002a", "none", 1080, 60, 6000, null, null, "SDR")
            + "," + format("303", "https", "vp9", "none", 1080, 60, 4400, null, null, "SDR")
            + "," + format("401", "https", "av01.0.12M.08", "none", 2160, 60, 18000, null, null, "SDR")
            + "," + format("337", "https", "vp09.02.51.10", "none", 1080, 60, 9000, null, null, "HDR10")
            + "," + format("616", "m3u8_native", "vp09.00.40.08", "none", 1080, 60, 9500, null, null, "SDR")
            + "," + format("140", "https", "none", "mp4a.40.2", null, null, 129, 129.0, 10, null)
            + "," + format("251", "https", "none", "opus", null, null, 135, 135.0, 10, null)
            + "," + format("251-drc", "https", "none", "opus", null, null, 140, 140.0, 10, null)
            + "," + format("251-1", "https", "none", "opus", null, null, 160, 160.0, -1, null)
            + "]}";

    private StreamInfo streamInfo;

    @Before
    public void parseSample() {
        streamInfo = new Gson().fromJson(SAMPLE_DUMP_JSON, StreamInfo.class);
    }

    @Test
    public void choosesHighestFpsThenMostEfficientHardwareCodecAt1080p() {
        BestBitrateFormatSelector selector = new BestBitrateFormatSelector(1080,
                EnumSet.of(VideoCodecFamily.AVC, VideoCodecFamily.VP9), null);
        SelectedStreams selected = selector.select(streamInfo);

        assertNotNull(selected);
        assertEquals("303", selected.getVideoFormat().formatId);
    }

    @Test
    public void fallsBackToAvcWhenNoOtherHardwareDecoder() {
        BestBitrateFormatSelector selector = new BestBitrateFormatSelector(1080,
                EnumSet.of(VideoCodecFamily.AVC), null);
        assertEquals("299", selector.select(streamInfo).getVideoFormat().formatId);
    }

    @Test
    public void userPreferredCodecWinsOverEfficiency() {
        BestBitrateFormatSelector selector = new BestBitrateFormatSelector(1080,
                EnumSet.of(VideoCodecFamily.AVC, VideoCodecFamily.VP9, VideoCodecFamily.AV1), VideoCodecFamily.AVC);
        assertEquals("299", selector.select(streamInfo).getVideoFormat().formatId);
    }

    @Test
    public void excludesHdrManifestsAndResolutionsAboveLimit() {
        BestBitrateFormatSelector selector = new BestBitrateFormatSelector(1080,
                EnumSet.of(VideoCodecFamily.AVC, VideoCodecFamily.VP9, VideoCodecFamily.AV1), null);
        StreamFormat video = selector.select(streamInfo).getVideoFormat();

        assertFalse("337".equals(video.formatId));
        assertFalse("616".equals(video.formatId));
        assertFalse("401".equals(video.formatId));
        assertTrue(video.getHeightOrZero() <= 1080);
    }

    @Test
    public void choosesOriginalLanguageAudioWithoutDrc() {
        BestBitrateFormatSelector selector = new BestBitrateFormatSelector(1080,
                EnumSet.of(VideoCodecFamily.AVC), null);
        SelectedStreams selected = selector.select(streamInfo);

        assertTrue(selected.hasSeparateAudio());
        assertEquals("251", selected.getAudioFormat().formatId);
    }

    @Test
    public void fallsBackToCombinedFormatWithoutDashStreams() {
        StreamInfo combinedOnly = new Gson().fromJson("{\"id\":\"x\",\"formats\":["
                + format("18", "https", "avc1.42001E", "mp4a.40.2", 360, 30, 500, null, null, "SDR") + "]}", StreamInfo.class);
        SelectedStreams selected = new BestBitrateFormatSelector(1080, EnumSet.of(VideoCodecFamily.AVC), null)
                .select(combinedOnly);

        assertEquals("18", selected.getVideoFormat().formatId);
        assertNull(selected.getAudioFormat());
    }

    @Test
    public void verticalShortAt1080x1920CountsAs1080p() {
        StreamInfo verticalShort = new Gson().fromJson("{\"id\":\"short\",\"formats\":["
                + "{\"format_id\":\"137\",\"url\":\"https://x/137\",\"protocol\":\"https\",\"vcodec\":\"avc1.640028\","
                + "\"acodec\":\"none\",\"width\":1080,\"height\":1920,\"fps\":30,\"tbr\":3000}"
                + ",{\"format_id\":\"136\",\"url\":\"https://x/136\",\"protocol\":\"https\",\"vcodec\":\"avc1.4d401f\","
                + "\"acodec\":\"none\",\"width\":720,\"height\":1280,\"fps\":30,\"tbr\":1500}"
                + "," + format("140", "https", "none", "mp4a.40.2", null, null, 129, 129.0, 10, null)
                + "]}", StreamInfo.class);
        SelectedStreams selected = new BestBitrateFormatSelector(1080, EnumSet.of(VideoCodecFamily.AVC), null).select(verticalShort);
        assertEquals("137", selected.getVideoFormat().formatId);
    }

    @Test
    public void livestreamFallsBackToBestHlsVariant() {
        StreamInfo live = new Gson().fromJson("{\"id\":\"live\",\"formats\":["
                + format("93", "m3u8_native", "avc1.4D401E", "mp4a.40.2", 360, 30, 900, null, null, "SDR")
                + "," + format("96", "m3u8_native", "avc1.640028", "mp4a.40.2", 1080, 30, 4500, null, null, "SDR")
                + "," + format("300", "m3u8_native", "avc1.640032", "mp4a.40.2", 1440, 60, 9000, null, null, "SDR")
                + "]}", StreamInfo.class);
        SelectedStreams selected = new BestBitrateFormatSelector(1080, EnumSet.of(VideoCodecFamily.AVC), null).select(live);

        assertEquals("96", selected.getVideoFormat().formatId);
        assertTrue(selected.isHls());
    }

    private static String format(String id, String protocol, String vcodec, String acodec, Integer height,
                                 Integer fps, double tbr, Double abr, Integer languagePreference, String dynamicRange) {
        return "{\"format_id\":\"" + id + "\",\"url\":\"https://rr1.googlevideo.com/" + id + "\""
                + ",\"protocol\":\"" + protocol + "\",\"vcodec\":\"" + vcodec + "\",\"acodec\":\"" + acodec + "\""
                + ",\"height\":" + height + ",\"fps\":" + fps + ",\"tbr\":" + tbr + ",\"abr\":" + abr
                + ",\"language_preference\":" + languagePreference
                + (dynamicRange == null ? "" : ",\"dynamic_range\":\"" + dynamicRange + "\"") + "}";
    }
}
