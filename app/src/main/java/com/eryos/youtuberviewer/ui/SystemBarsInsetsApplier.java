package com.eryos.youtuberviewer.ui;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Aplica como relleno el espacio que ocupan las barras del sistema (estado, navegación y muescas).
 *
 * Desde Android 15 (targetSdk 35) la app siempre se dibuja de borde a borde, también bajo las barras del
 * sistema. Sin este ajuste la barra inferior de navegación de la app quedaba comprimida bajo la barra de
 * gestos y el vídeo bajo la barra de estado. Se consume el evento para que ningún componente vuelva a
 * aplicar el mismo margen por su cuenta.
 */
public class SystemBarsInsetsApplier implements OnApplyWindowInsetsListener {

    private final View topTarget;
    private final View bottomTarget;
    private final View sideTarget;

    /**
     * @param topTarget Vista que recibe el relleno superior (barra de estado) o null
     * @param bottomTarget Vista que recibe el relleno inferior (barra de navegación) o null
     * @param sideTarget Vista que recibe el relleno lateral (muescas, navegación lateral) o null
     */
    public SystemBarsInsetsApplier(View topTarget, View bottomTarget, View sideTarget) {
        this.topTarget = topTarget;
        this.bottomTarget = bottomTarget;
        this.sideTarget = sideTarget;
    }

    /**
     * Instala el aplicador en la vista raíz de la pantalla.
     */
    public void installOn(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, this);
        ViewCompat.requestApplyInsets(root);
    }

    @NonNull
    @Override
    public WindowInsetsCompat onApplyWindowInsets(@NonNull View view, @NonNull WindowInsetsCompat windowInsets) {
        Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
        if (topTarget != null) {
            topTarget.setPadding(topTarget.getPaddingLeft(), bars.top, topTarget.getPaddingRight(), topTarget.getPaddingBottom());
        }
        if (bottomTarget != null) {
            bottomTarget.setPadding(bottomTarget.getPaddingLeft(), bottomTarget.getPaddingTop(), bottomTarget.getPaddingRight(), bars.bottom);
        }
        if (sideTarget != null) {
            sideTarget.setPadding(bars.left, sideTarget.getPaddingTop(), bars.right, sideTarget.getPaddingBottom());
        }
        return WindowInsetsCompat.CONSUMED;
    }
}
