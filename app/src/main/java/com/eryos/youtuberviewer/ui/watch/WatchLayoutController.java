package com.eryos.youtuberviewer.ui.watch;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;

import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.transition.ChangeBounds;
import androidx.transition.Fade;
import androidx.transition.Slide;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;

import com.eryos.youtuberviewer.R;

/**
 * Coloca el vídeo, los detalles y el panel de comentarios según la orientación, sin tapar nunca el vídeo:
 * <ul>
 *     <li><b>Vertical</b>: vídeo 16:9 arriba; debajo detalles y relacionados. Los comentarios suben
 *     desde abajo ocupando el lugar de los detalles.</li>
 *     <li><b>Horizontal</b>: vídeo a pantalla completa. Al abrir los comentarios el vídeo se encoge al
 *     65 % del ancho y los comentarios ocupan el 35 % derecho (estilo Twitch).</li>
 * </ul>
 */
public class WatchLayoutController {

    private static final float COMMENTS_OPEN_VIDEO_FRACTION = 0.65f;
    private static final long TRANSITION_DURATION_MILLIS = 280;
    private static final String VIDEO_RATIO = "H,16:9";
    private static final String EXPANDED_GAME_RATIO = "H,1:1";

    private final Activity activity;
    private final ConstraintLayout root;
    private final ConstraintSet portraitBase = new ConstraintSet();
    private boolean landscape;
    private boolean commentsOpen;
    private boolean gameExpanded;

    public WatchLayoutController(Activity activity, ConstraintLayout root) {
        this.activity = activity;
        this.root = root;
        portraitBase.clone(root);
    }

    public boolean isCommentsOpen() {
        return commentsOpen;
    }

    public boolean isLandscape() {
        return landscape;
    }

    /**
     * Cambia de orientación sin animar (lo llama la actividad al rotar).
     */
    public void setLandscape(boolean newLandscape) {
        landscape = newLandscape;
        applySystemBars();
        buildConstraintSet().applyTo(root);
    }

    /**
     * Abre o cierra los comentarios con transición animada.
     */
    public void setCommentsOpen(boolean open) {
        if (open == commentsOpen) return;
        commentsOpen = open;
        TransitionManager.beginDelayedTransition(root, buildTransition());
        buildConstraintSet().applyTo(root);
    }

    /**
     * Mientras se juega al minijuego en vertical, el área del vídeo pasa de 16:9 a cuadrada para dar más
     * espacio de juego. Los detalles siguen debajo y se pueden desplazar con normalidad.
     * @param expanded true al empezar una partida, false al cerrarse la pantalla de carga
     */
    public void setGameExpanded(boolean expanded) {
        if (expanded == gameExpanded) return;
        gameExpanded = expanded;
        if (landscape) return;
        TransitionManager.beginDelayedTransition(root, new ChangeBounds().setDuration(TRANSITION_DURATION_MILLIS));
        buildConstraintSet().applyTo(root);
    }

    private ConstraintSet buildConstraintSet() {
        ConstraintSet set = new ConstraintSet();
        set.clone(portraitBase);
        if (landscape) {
            applyLandscapeConstraints(set);
        } else {
            set.setVisibility(R.id.comments_panel, commentsOpen ? View.VISIBLE : View.GONE);
            set.setVisibility(R.id.watch_details_list, View.VISIBLE);
            set.setDimensionRatio(R.id.player_container, gameExpanded ? EXPANDED_GAME_RATIO : VIDEO_RATIO);
        }
        return set;
    }

    private void applyLandscapeConstraints(ConstraintSet set) {
        set.setGuidelinePercent(R.id.comments_guideline, commentsOpen ? COMMENTS_OPEN_VIDEO_FRACTION : 1f);

        set.clear(R.id.player_container);
        set.constrainWidth(R.id.player_container, ConstraintSet.MATCH_CONSTRAINT);
        set.constrainHeight(R.id.player_container, ConstraintSet.MATCH_CONSTRAINT);
        set.connect(R.id.player_container, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP);
        set.connect(R.id.player_container, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM);
        set.connect(R.id.player_container, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START);
        set.connect(R.id.player_container, ConstraintSet.END, R.id.comments_guideline, ConstraintSet.START);

        set.clear(R.id.comments_panel);
        set.constrainWidth(R.id.comments_panel, ConstraintSet.MATCH_CONSTRAINT);
        set.constrainHeight(R.id.comments_panel, ConstraintSet.MATCH_CONSTRAINT);
        set.connect(R.id.comments_panel, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP);
        set.connect(R.id.comments_panel, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM);
        set.connect(R.id.comments_panel, ConstraintSet.START, R.id.comments_guideline, ConstraintSet.END);
        set.connect(R.id.comments_panel, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END);
        set.setVisibility(R.id.comments_panel, commentsOpen ? View.VISIBLE : View.GONE);

        set.setVisibility(R.id.watch_details_list, View.GONE);
    }

    /**
     * En vertical el panel se desliza desde abajo; en horizontal el vídeo cambia de tamaño suavemente.
     */
    private TransitionSet buildTransition() {
        TransitionSet transition = new TransitionSet();
        transition.setDuration(TRANSITION_DURATION_MILLIS);
        if (landscape) {
            transition.addTransition(new ChangeBounds());
            transition.addTransition(new Fade().addTarget(R.id.comments_panel));
        } else {
            transition.addTransition(new Slide(Gravity.BOTTOM).addTarget(R.id.comments_panel));
        }
        return transition;
    }

    private void applySystemBars() {
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        if (landscape) {
            controller.hide(WindowInsetsCompat.Type.systemBars());
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars());
        }
    }
}
