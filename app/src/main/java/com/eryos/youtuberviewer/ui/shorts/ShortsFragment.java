package com.eryos.youtuberviewer.ui.shorts;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.ui.ReloadableContent;
import com.eryos.youtuberviewer.ui.game.LoadingGameOverlay;

/**
 * Pestaña Shorts: secuencia vertical infinita recomendada por YouTube.
 * Como la pestaña se oculta (no se destruye) al cambiar de pestaña, la reproducción se pausa en
 * {@link #onHiddenChanged(boolean)}.
 */
public class ShortsFragment extends Fragment implements ReloadableContent {

    private ShortsPagerController pagerController;
    private LoadingGameOverlay initialLoading;
    private TextView messageView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.view_shorts_pager, container, false);
        initialLoading = root.findViewById(R.id.shorts_initial_loading);
        messageView = root.findViewById(R.id.shorts_message);
        initialLoading.showLoading(getString(R.string.shorts_loading));
        pagerController = new ShortsPagerController(requireContext(), root.findViewById(R.id.shorts_pager), new LoadResultHost());
        pagerController.loadInitialFeed();
        return root;
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (pagerController == null) return;
        if (hidden) {
            pagerController.pause();
        } else {
            pagerController.resume();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (pagerController != null) pagerController.pause();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (pagerController != null && !isHidden()) pagerController.resume();
    }

    @Override
    public void onDestroyView() {
        if (pagerController != null) pagerController.release();
        pagerController = null;
        super.onDestroyView();
    }

    @Override
    public void reloadContent() {
        // La secuencia de Shorts se regenera sola al deslizar; no es necesario recargar al iniciar sesión
    }

    @Override
    public void scrollToTop() {
        // En Shorts no existe "volver arriba"
    }

    private class LoadResultHost implements ShortsPagerController.Host {
        @Override
        public void onInitialLoadFinished(boolean success, String errorMessage) {
            if (success) return;
            initialLoading.hide();
            messageView.setVisibility(View.VISIBLE);
            messageView.setText(errorMessage == null
                    ? getString(R.string.shorts_empty)
                    : getString(R.string.shorts_error, errorMessage));
        }

        /**
         * El primer Short ya tiene imagen: se pausa hasta que el jugador cierre el minijuego (si estaba jugando).
         */
        @Override
        public void onFirstVideoReady() {
            pagerController.pause();
            initialLoading.markReady(new ResumeShorts());
        }
    }

    private class ResumeShorts implements Runnable {
        @Override
        public void run() {
            if (pagerController != null && !isHidden() && isResumed()) pagerController.resume();
        }
    }
}
