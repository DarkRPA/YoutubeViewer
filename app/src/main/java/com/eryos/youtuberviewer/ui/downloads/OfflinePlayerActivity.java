package com.eryos.youtuberviewer.ui.downloads;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.player.PlaybackSession;
import com.eryos.youtuberviewer.ui.watch.DoubleTapSeekHandler;

/**
 * Reproductor de vídeos descargados (sin conexión), con la misma barra morada y el doble toque ±10 s.
 */
@OptIn(markerClass = UnstableApi.class)
public class OfflinePlayerActivity extends AppCompatActivity {

    private static final String EXTRA_TITLE = "title";

    private ExoPlayer player;

    /**
     * @param context Contexto de origen
     * @param videoUri URI del fichero descargado
     * @param title Título del vídeo
     * @return Intent para abrir el reproductor
     */
    public static Intent createIntent(Context context, Uri videoUri, String title) {
        Intent intent = new Intent(context, OfflinePlayerActivity.class);
        intent.setData(videoUri);
        intent.putExtra(EXTRA_TITLE, title);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_offline_player);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemBars();

        PlayerView playerView = findViewById(R.id.offline_player_view);
        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        playerView.setOnTouchListener(new DoubleTapSeekHandler(this, playerView, player,
                (TextView) findViewById(R.id.seek_indicator_back), (TextView) findViewById(R.id.seek_indicator_forward)));

        PlaybackSession.getInstance(this).pause();
        player.setMediaItem(MediaItem.fromUri(getIntent().getData()));
        player.prepare();
        player.play();
    }

    @Override
    protected void onStop() {
        super.onStop();
        player.pause();
    }

    @Override
    protected void onDestroy() {
        player.release();
        super.onDestroy();
    }

    private void hideSystemBars() {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }
}
