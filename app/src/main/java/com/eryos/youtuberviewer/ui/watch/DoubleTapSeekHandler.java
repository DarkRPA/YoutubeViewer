package com.eryos.youtuberviewer.ui.watch;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.ui.PlayerView;

import com.eryos.youtuberviewer.R;

/**
 * Gestos táctiles del reproductor, como en YouTube:
 * <ul>
 *     <li>Toque simple: muestra u oculta los controles.</li>
 *     <li>Doble toque en el tercio izquierdo/derecho: retrocede/avanza 10 s.</li>
 *     <li>Toques adicionales seguidos en el mismo lado suman otros 10 s cada uno.</li>
 * </ul>
 * Se instala como {@link View.OnTouchListener} del {@link PlayerView}; los botones de los controles
 * siguen funcionando porque reciben el toque antes que la propia vista.
 *
 * Importante: {@code PlayerView.performClick()} ya alterna los controles por sí mismo. Por eso el único punto
 * que alterna es {@link #toggleControls()} (que llama a {@code performClick()}); llamar además a
 * {@code performClick()} en cada {@code ACTION_UP} los alternaba dos veces y no se podían ocultar.
 */
@OptIn(markerClass = UnstableApi.class)
public class DoubleTapSeekHandler implements View.OnTouchListener {

    private static final long SEEK_STEP_MILLIS = 10_000;
    private static final long CONTINUE_SEEKING_WINDOW_MILLIS = 650;
    private static final float SIDE_ZONE_FRACTION = 0.38f;

    private final PlayerView playerView;
    private final Player player;
    private final TextView backIndicator;
    private final TextView forwardIndicator;
    private final GestureDetector gestureDetector;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final EndSeekingSession endSeekingSession = new EndSeekingSession();

    /** Dirección de la sesión de toques en curso: -1 atrás, 1 adelante, 0 ninguna. */
    private int seekingDirection;
    private int accumulatedSeconds;

    public DoubleTapSeekHandler(Context context, PlayerView playerView, Player player,
                                TextView backIndicator, TextView forwardIndicator) {
        this.playerView = playerView;
        this.player = player;
        this.backIndicator = backIndicator;
        this.forwardIndicator = forwardIndicator;
        this.gestureDetector = new GestureDetector(context, new PlayerGestureListener());
    }

    @Override
    public boolean onTouch(View view, MotionEvent event) {
        gestureDetector.onTouchEvent(event);
        return true;
    }

    /**
     * @return -1 si el toque cae en la zona izquierda, 1 en la derecha, 0 en el centro
     */
    private int directionForTouch(float touchX) {
        float width = playerView.getWidth();
        if (touchX < width * SIDE_ZONE_FRACTION) return -1;
        if (touchX > width * (1 - SIDE_ZONE_FRACTION)) return 1;
        return 0;
    }

    private void seek(int direction) {
        long target = player.getCurrentPosition() + direction * SEEK_STEP_MILLIS;
        long duration = player.getDuration();
        if (target < 0) target = 0;
        if (duration > 0 && target > duration) target = duration;
        player.seekTo(target);

        if (direction != seekingDirection) accumulatedSeconds = 0;
        seekingDirection = direction;
        accumulatedSeconds += SEEK_STEP_MILLIS / 1000;
        showIndicator(direction);

        handler.removeCallbacks(endSeekingSession);
        handler.postDelayed(endSeekingSession, CONTINUE_SEEKING_WINDOW_MILLIS);
    }

    /**
     * Muestra la burbuja morada con los segundos acumulados y un pequeño "rebote".
     */
    private void showIndicator(int direction) {
        TextView indicator = direction < 0 ? backIndicator : forwardIndicator;
        int textResource = direction < 0 ? R.string.seek_back : R.string.seek_forward;
        indicator.setText(indicator.getContext().getString(textResource, accumulatedSeconds));
        indicator.animate().cancel();
        indicator.setAlpha(1f);
        indicator.setScaleX(0.85f);
        indicator.setScaleY(0.85f);
        indicator.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
    }

    private void hideIndicators() {
        backIndicator.animate().alpha(0f).setDuration(300).start();
        forwardIndicator.animate().alpha(0f).setDuration(300).start();
    }

    /**
     * Muestra u oculta los controles. Se delega en {@code performClick()} del {@link PlayerView}, que los alterna
     * y además notifica el clic a los servicios de accesibilidad.
     */
    private void toggleControls() {
        playerView.performClick();
    }

    private class EndSeekingSession implements Runnable {
        @Override
        public void run() {
            seekingDirection = 0;
            accumulatedSeconds = 0;
            hideIndicators();
        }
    }

    private class PlayerGestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onDown(@NonNull MotionEvent event) {
            return true;
        }

        @Override
        public boolean onSingleTapUp(@NonNull MotionEvent event) {
            // Durante una sesión de avance, cada toque simple en el mismo lado suma otros 10 s
            int direction = directionForTouch(event.getX());
            if (seekingDirection != 0 && direction == seekingDirection) {
                seek(direction);
                return true;
            }
            return false;
        }

        @Override
        public boolean onSingleTapConfirmed(@NonNull MotionEvent event) {
            if (seekingDirection == 0) toggleControls();
            return true;
        }

        @Override
        public boolean onDoubleTap(@NonNull MotionEvent event) {
            int direction = directionForTouch(event.getX());
            if (direction == 0) {
                toggleControls();
            } else {
                seek(direction);
            }
            return true;
        }
    }
}
