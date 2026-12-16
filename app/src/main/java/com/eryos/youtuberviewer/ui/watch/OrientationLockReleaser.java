package com.eryos.youtuberviewer.ui.watch;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.view.OrientationEventListener;

/**
 * Gestiona la orientación forzada por el botón de pantalla completa, como hace YouTube:
 * al pulsarlo se fuerza horizontal (o vertical) y, en cuanto el usuario gira físicamente el móvil
 * a esa misma posición, se libera el bloqueo para que el giro automático vuelva a funcionar.
 * Sin esta liberación la pantalla quedaría bloqueada en la orientación forzada.
 */
public class OrientationLockReleaser {

    private static final int ANGLE_TOLERANCE_DEGREES = 25;

    private final Activity activity;
    private final DeviceOrientationListener orientationListener;
    private boolean locked;
    private boolean lockedToLandscape;

    public OrientationLockReleaser(Activity activity) {
        this.activity = activity;
        this.orientationListener = new DeviceOrientationListener(activity);
    }

    /**
     * Fuerza la orientación y espera a que el dispositivo la alcance físicamente para liberarla.
     * @param landscape true para horizontal, false para vertical
     */
    public void lockTo(boolean landscape) {
        locked = true;
        lockedToLandscape = landscape;
        activity.setRequestedOrientation(landscape
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
        if (orientationListener.canDetectOrientation()) orientationListener.enable();
    }

    /** Deja de escuchar el sensor (al pausar o destruir la pantalla). */
    public void stopListening() {
        orientationListener.disable();
    }

    /** Vuelve a escuchar el sensor si había un bloqueo pendiente de liberar. */
    public void resumeListening() {
        if (locked && orientationListener.canDetectOrientation()) orientationListener.enable();
    }

    /**
     * @param degrees Ángulo del sensor (0 = vertical normal, 90/270 = horizontal)
     * @param landscape Orientación buscada
     * @return true si el dispositivo está físicamente en esa orientación
     */
    static boolean deviceMatchesOrientation(int degrees, boolean landscape) {
        if (degrees == OrientationEventListener.ORIENTATION_UNKNOWN) return false;
        if (landscape) {
            return isNear(degrees, 90) || isNear(degrees, 270);
        }
        return isNear(degrees, 0) || isNear(degrees, 360) || isNear(degrees, 180);
    }

    private static boolean isNear(int degrees, int target) {
        return Math.abs(degrees - target) <= ANGLE_TOLERANCE_DEGREES;
    }

    private void releaseLock() {
        locked = false;
        orientationListener.disable();
        // La orientación ya coincide con la del dispositivo: liberar no provoca ninguna rotación
        activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    }

    private class DeviceOrientationListener extends OrientationEventListener {
        DeviceOrientationListener(Activity activity) {
            super(activity);
        }

        @Override
        public void onOrientationChanged(int degrees) {
            if (locked && deviceMatchesOrientation(degrees, lockedToLandscape)) releaseLock();
        }
    }
}
