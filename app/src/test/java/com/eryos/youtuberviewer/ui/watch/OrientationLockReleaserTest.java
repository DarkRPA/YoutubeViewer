package com.eryos.youtuberviewer.ui.watch;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pruebas de la detección de la orientación física del dispositivo.
 */
public class OrientationLockReleaserTest {

    @Test
    public void detectsLandscapeInBothDirections() {
        assertTrue(OrientationLockReleaser.deviceMatchesOrientation(90, true));
        assertTrue(OrientationLockReleaser.deviceMatchesOrientation(275, true));
        assertFalse(OrientationLockReleaser.deviceMatchesOrientation(10, true));
    }

    @Test
    public void detectsPortraitIncludingAnglesNear360() {
        assertTrue(OrientationLockReleaser.deviceMatchesOrientation(5, false));
        assertTrue(OrientationLockReleaser.deviceMatchesOrientation(350, false));
        assertFalse(OrientationLockReleaser.deviceMatchesOrientation(45, false));
        assertFalse(OrientationLockReleaser.deviceMatchesOrientation(90, false));
    }

    @Test
    public void unknownOrientationNeverMatches() {
        assertFalse(OrientationLockReleaser.deviceMatchesOrientation(-1, true));
        assertFalse(OrientationLockReleaser.deviceMatchesOrientation(-1, false));
    }
}
