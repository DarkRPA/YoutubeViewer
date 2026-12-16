package com.eryos.youtuberviewer.player;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pruebas de la detección de cortes repetidos.
 */
public class RebufferDetectorTest {

    @Test
    public void twoRebuffersWithinAMinuteTriggerDowngrade() {
        RebufferDetector detector = new RebufferDetector();
        assertFalse(detector.registerRebuffer(1_000));
        assertTrue(detector.registerRebuffer(30_000));
        assertFalse("El historial se reinicia tras bajar", detector.registerRebuffer(31_000));
    }

    @Test
    public void spacedRebuffersDoNotTriggerDowngrade() {
        RebufferDetector detector = new RebufferDetector();
        assertFalse(detector.registerRebuffer(0));
        assertFalse(detector.registerRebuffer(90_000));
    }
}
