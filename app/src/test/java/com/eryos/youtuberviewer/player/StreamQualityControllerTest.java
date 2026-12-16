package com.eryos.youtuberviewer.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.extractor.VideoCodecFamily;
import com.google.gson.Gson;

import org.junit.Test;

import java.util.Arrays;
import java.util.EnumSet;

/**
 * Pruebas de la elección de calidad automática, manual, por conexión lenta y por cortes.
 */
public class StreamQualityControllerTest {

    private static final String SAMPLE = "{\"id\":\"v\",\"formats\":["
            + video("137", 1080, 4500) + "," + video("136", 720, 2500) + "," + video("135", 480, 1200) + ","
            + video("134", 360, 700) + "," + video("401", 2160, 18000)
            + ",{\"format_id\":\"140\",\"url\":\"https://x/140\",\"protocol\":\"https\",\"vcodec\":\"none\","
            + "\"acodec\":\"mp4a.40.2\",\"abr\":129}]}";

    private final StreamInfo info = new Gson().fromJson(SAMPLE, StreamInfo.class);

    @Test
    public void automaticQualityRespectsTheMaximum() {
        StreamQualityController controller = newController();
        controller.startWith(info, 1080);
        assertEquals(1080, controller.getCurrentResolution());

        controller.startWith(info, ConnectionPolicy.automaticMaxResolution(1080, true));
        assertEquals(480, controller.getCurrentResolution());
    }

    @Test
    public void manualChoiceOverridesAndCanReturnToAutomatic() {
        StreamQualityController controller = newController();
        controller.startWith(info, 1080);

        controller.chooseResolution(2160);
        assertEquals(2160, controller.getCurrentResolution());
        controller.chooseResolution(360);
        assertEquals(360, controller.getCurrentResolution());
        controller.chooseResolution(StreamQualityController.AUTOMATIC);
        assertEquals(1080, controller.getCurrentResolution());
        assertEquals(Arrays.asList(2160, 1080, 720, 480, 360), controller.getSelectableResolutions());
    }

    @Test
    public void rebufferingDowngradesOneStepOnlyInAutomatic() {
        StreamQualityController controller = newController();
        controller.startWith(info, 1080);

        controller.downgradeAfterRebuffering();
        assertEquals(720, controller.getCurrentResolution());

        controller.chooseResolution(1080);
        assertNull(controller.downgradeAfterRebuffering());
        assertEquals(1080, controller.getCurrentResolution());
    }

    @Test
    public void slowConnectionDetection() {
        assertTrue(ConnectionPolicy.isSlowConnection(ConnectionPolicy.MODE_ALWAYS, 100_000));
        assertFalse(ConnectionPolicy.isSlowConnection(ConnectionPolicy.MODE_OFF, 100));
        assertTrue(ConnectionPolicy.isSlowConnection(ConnectionPolicy.MODE_AUTOMATIC, 1500));
        assertFalse(ConnectionPolicy.isSlowConnection(ConnectionPolicy.MODE_AUTOMATIC, 50_000));
        assertFalse("Sin estimación no se asume lenta", ConnectionPolicy.isSlowConnection(ConnectionPolicy.MODE_AUTOMATIC, 0));
    }

    private StreamQualityController newController() {
        return new StreamQualityController(EnumSet.of(VideoCodecFamily.AVC, VideoCodecFamily.AV1), null, 1080);
    }

    private static String video(String id, int height, int tbr) {
        String codec = height > 1080 ? "av01.0.12M.08" : "avc1.640028";
        return "{\"format_id\":\"" + id + "\",\"url\":\"https://x/" + id + "\",\"protocol\":\"https\",\"vcodec\":\""
                + codec + "\",\"acodec\":\"none\",\"height\":" + height + ",\"fps\":30,\"tbr\":" + tbr + "}";
    }
}
