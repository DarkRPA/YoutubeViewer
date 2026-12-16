package com.eryos.youtuberviewer.ui.feed;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

/**
 * Animación de "pulso" para los esqueletos de carga: la opacidad oscila suavemente mientras se espera.
 */
public class SkeletonPulse {

    private final View skeletonView;
    private ObjectAnimator animator;

    public SkeletonPulse(View skeletonView) {
        this.skeletonView = skeletonView;
    }

    /** Muestra el esqueleto y empieza a pulsar. */
    public void start() {
        skeletonView.animate().cancel();
        skeletonView.setAlpha(1f);
        skeletonView.setVisibility(View.VISIBLE);
        if (animator != null) return;
        animator = ObjectAnimator.ofFloat(skeletonView, View.ALPHA, 1f, 0.45f);
        animator.setDuration(800);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.start();
    }

    /** Detiene la animación y oculta el esqueleto con un fundido. */
    public void stop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (skeletonView.getVisibility() != View.VISIBLE) return;
        skeletonView.animate().alpha(0f).setDuration(180).withEndAction(new HideSkeleton()).start();
    }

    private class HideSkeleton implements Runnable {
        @Override
        public void run() {
            skeletonView.setVisibility(View.GONE);
            skeletonView.setAlpha(1f);
        }
    }
}
