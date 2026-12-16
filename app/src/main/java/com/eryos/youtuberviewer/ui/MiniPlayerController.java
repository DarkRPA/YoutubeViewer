package com.eryos.youtuberviewer.ui;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.media3.common.Player;
import androidx.media3.ui.PlayerView;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.player.PlaybackSession;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Mini-reproductor de la pantalla principal: muestra el vídeo de la {@link PlaybackSession} cuando se ha
 * salido de la pantalla del vídeo sin cerrarlo. Tocarlo vuelve al vídeo sin recargarlo; la X lo cierra.
 */
public class MiniPlayerController implements PlaybackSession.Listener {

    private static final long PROGRESS_UPDATE_INTERVAL_MILLIS = 500;

    private final Activity activity;
    private final PlaybackSession session;
    private final View container;
    private final PlayerView videoView;
    private final TextView title;
    private final TextView channel;
    private final ImageButton playPauseButton;
    private final LinearProgressIndicator progress;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ProgressUpdater progressUpdater = new ProgressUpdater();
    private final PlayingStateListener playingStateListener = new PlayingStateListener();
    private Player attachedPlayer;

    public MiniPlayerController(Activity activity, View container) {
        this.activity = activity;
        this.session = PlaybackSession.getInstance(activity);
        this.container = container;
        this.videoView = container.findViewById(R.id.mini_player_video);
        this.title = container.findViewById(R.id.mini_player_title);
        this.channel = container.findViewById(R.id.mini_player_channel);
        this.playPauseButton = container.findViewById(R.id.mini_player_play_pause);
        this.progress = container.findViewById(R.id.mini_player_progress);

        container.setOnClickListener(new OpenVideoClickListener());
        playPauseButton.setOnClickListener(new PlayPauseClickListener());
        container.findViewById(R.id.mini_player_close).setOnClickListener(new CloseClickListener());
    }

    /** La pantalla principal vuelve a verse: se conecta al reproductor de la sesión. */
    public void onResume() {
        session.addListener(this);
        refresh();
    }

    /** La pantalla principal deja de verse: se suelta el reproductor (lo usará la pantalla del vídeo). */
    public void onPause() {
        session.removeListener(this);
        detachPlayer();
        handler.removeCallbacks(progressUpdater);
    }

    @Override
    public void onSessionChanged() {
        refresh();
    }

    private void refresh() {
        if (!session.isActive()) {
            hide();
            return;
        }
        title.setText(session.getTitle());
        channel.setText(session.getChannelName());
        attachPlayer();
        updatePlayPauseIcon();
        if (container.getVisibility() != View.VISIBLE) {
            container.setVisibility(View.VISIBLE);
            container.setTranslationY(container.getHeight() > 0 ? container.getHeight() : 200f);
            container.animate().translationY(0f).setDuration(220).start();
        }
        handler.removeCallbacks(progressUpdater);
        handler.post(progressUpdater);
    }

    private void hide() {
        detachPlayer();
        handler.removeCallbacks(progressUpdater);
        container.setVisibility(View.GONE);
    }

    private void attachPlayer() {
        Player sessionPlayer = session.getPlayer();
        if (attachedPlayer == sessionPlayer) return;
        detachPlayer();
        attachedPlayer = sessionPlayer;
        attachedPlayer.addListener(playingStateListener);
        videoView.setPlayer(attachedPlayer);
    }

    private void detachPlayer() {
        if (attachedPlayer == null) return;
        attachedPlayer.removeListener(playingStateListener);
        videoView.setPlayer(null);
        attachedPlayer = null;
    }

    private void updatePlayPauseIcon() {
        boolean playing = attachedPlayer != null && attachedPlayer.getPlayWhenReady();
        playPauseButton.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private class ProgressUpdater implements Runnable {
        @Override
        public void run() {
            if (attachedPlayer == null) return;
            long duration = attachedPlayer.getDuration();
            if (duration > 0) progress.setProgressCompat((int) (attachedPlayer.getCurrentPosition() * 1000 / duration), false);
            handler.postDelayed(this, PROGRESS_UPDATE_INTERVAL_MILLIS);
        }
    }

    private class PlayingStateListener implements Player.Listener {
        @Override
        public void onPlayWhenReadyChanged(boolean playWhenReady, int reason) {
            updatePlayPauseIcon();
        }
    }

    private class OpenVideoClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            VideoNavigator.openVideo(activity, session.getVideoId(), session.getTitle());
        }
    }

    private class PlayPauseClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            if (attachedPlayer == null) return;
            if (attachedPlayer.getPlayWhenReady()) {
                attachedPlayer.pause();
            } else {
                attachedPlayer.play();
            }
        }
    }

    private class CloseClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            container.animate().translationY(container.getHeight()).alpha(0f).setDuration(180)
                    .withEndAction(new CloseSession()).start();
        }
    }

    private class CloseSession implements Runnable {
        @Override
        public void run() {
            container.setAlpha(1f);
            container.setTranslationY(0f);
            session.close();
        }
    }
}
