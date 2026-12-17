package com.eryos.youtuberviewer.ui.game;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.eryos.youtuberviewer.R;

/**
 * Pantalla de carga con el minijuego: se muestra mientras yt-dlp obtiene el stream.
 * Cuando el contenido está listo:
 * <ul>
 *     <li>Si el usuario no está jugando, el overlay desaparece y continúa la reproducción.</li>
 *     <li>Si está en mitad de una partida, no se le interrumpe: aparece el botón "Ver vídeo".</li>
 * </ul>
 */
public class LoadingGameOverlay extends FrameLayout {

    /** Cambios relevantes para quien contiene el overlay. */
    public interface Listener {
        /** El usuario ha empezado una partida. */
        void onGameStarted();

        /** El overlay se ha cerrado (contenido listo, error o cambio de vídeo). */
        void onOverlayClosed();
    }

    private final MiniGameHostView gameView;
    private Listener listener;
    private final TextView statusText;
    private final View statusProgress;
    private final View continueButton;
    private Runnable pendingContinueAction;

    public LoadingGameOverlay(Context context) {
        this(context, null);
    }

    public LoadingGameOverlay(Context context, AttributeSet attributes) {
        super(context, attributes);
        LayoutInflater.from(context).inflate(R.layout.view_loading_game_overlay, this, true);
        gameView = findViewById(R.id.loading_game_view);
        statusText = findViewById(R.id.loading_game_status);
        statusProgress = findViewById(R.id.loading_game_progress);
        continueButton = findViewById(R.id.loading_game_continue);
        continueButton.setOnClickListener(new ContinueClickListener());
        gameView.setGameStartListener(new ForwardGameStart());
        // El juego no debe quedar debajo de la píldora de estado inferior
        gameView.setBottomInset(64 * getResources().getDisplayMetrics().density);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Vuelve a mostrar el overlay en estado de carga.
     * @param status Texto de estado (por ejemplo "Obteniendo el stream…")
     */
    public void showLoading(CharSequence status) {
        animate().cancel();
        setAlpha(1f);
        setVisibility(VISIBLE);
        statusText.setText(status);
        statusProgress.setVisibility(VISIBLE);
        continueButton.setVisibility(GONE);
        pendingContinueAction = null;
    }

    /**
     * El contenido está listo.
     * @param continueAction Qué hacer al cerrar el overlay (por ejemplo, empezar a reproducir)
     */
    public void markReady(Runnable continueAction) {
        if (!gameView.isGameInProgress()) {
            dismiss(continueAction);
            return;
        }
        pendingContinueAction = continueAction;
        statusProgress.setVisibility(GONE);
        statusText.setText(R.string.game_content_ready);
        continueButton.setAlpha(0f);
        continueButton.setVisibility(VISIBLE);
        continueButton.animate().alpha(1f).setDuration(200).start();
    }

    /** Oculta el overlay sin acción (por ejemplo, si se muestra un error encima). */
    public void hide() {
        animate().cancel();
        setVisibility(GONE);
        setAlpha(1f);
        if (listener != null) listener.onOverlayClosed();
    }

    private void dismiss(Runnable continueAction) {
        animate().alpha(0f).setDuration(250).withEndAction(new HideAndContinue(continueAction)).start();
    }

    private class HideAndContinue implements Runnable {
        private final Runnable continueAction;

        HideAndContinue(Runnable continueAction) {
            this.continueAction = continueAction;
        }

        @Override
        public void run() {
            setVisibility(GONE);
            setAlpha(1f);
            if (listener != null) listener.onOverlayClosed();
            if (continueAction != null) continueAction.run();
        }
    }

    private class ForwardGameStart implements MiniGameHostView.GameStartListener {
        @Override
        public void onGameStarted() {
            if (listener != null) listener.onGameStarted();
        }
    }

    private class ContinueClickListener implements OnClickListener {
        @Override
        public void onClick(View view) {
            Runnable action = pendingContinueAction;
            pendingContinueAction = null;
            dismiss(action);
        }
    }
}
