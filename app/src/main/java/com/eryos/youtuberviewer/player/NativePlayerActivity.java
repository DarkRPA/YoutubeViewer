package com.eryos.youtuberviewer.player;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.browser.YoutubeUrls;
import com.eryos.youtuberviewer.download.VideoDownloadScheduler;
import com.eryos.youtuberviewer.extractor.BestBitrateFormatSelector;
import com.eryos.youtuberviewer.extractor.HardwareCodecSupport;
import com.eryos.youtuberviewer.extractor.SelectedStreams;
import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.extractor.YtDlpStreamExtractor;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.sponsorblock.SegmentSkipController;
import com.eryos.youtuberviewer.sponsorblock.SponsorBlockClient;
import com.eryos.youtuberviewer.sponsorblock.SponsorSegment;

import java.io.IOException;
import java.util.List;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Reproductor nativo (Media3/ExoPlayer) alimentado por yt-dlp. Reproduce el formato de mayor bitrate
 * hasta 1080p sin anuncios, ya que los streams se obtienen directamente de googlevideo.
 */
@OptIn(markerClass = UnstableApi.class)
public class NativePlayerActivity extends AppCompatActivity {

    private static final String EXTRA_VIDEO_ID = "video_id";
    private static final String STATE_POSITION_MILLIS = "position_millis";
    private static final String TAG = "NativePlayer";

    private final ExecutorService extractionExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService sponsorBlockExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainThreadHandler = new Handler(Looper.getMainLooper());

    private String videoId;
    private YtDlpStreamExtractor streamExtractor;
    private AppPreferences preferences;
    private ExoPlayer player;
    private SegmentSkipController segmentSkipController;
    private PlayerView playerView;
    private View topBar;
    private View loadingPanel;
    private View errorPanel;
    private TextView errorMessage;
    private TextView titleView;
    private TextView debugOverlay;
    private StreamInfo currentStreamInfo;
    private boolean alreadyRetriedAfterExpiredUrl;
    private long resumePositionMillis;

    /**
     * @param context Contexto desde el que se abre el reproductor
     * @param videoId Identificador del vídeo de YouTube
     * @return Intent para abrir el reproductor
     */
    public static Intent createIntent(Context context, String videoId) {
        Intent intent = new Intent(context, NativePlayerActivity.class);
        intent.putExtra(EXTRA_VIDEO_ID, videoId);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_native_player);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemBars();

        videoId = getIntent().getStringExtra(EXTRA_VIDEO_ID);
        if (savedInstanceState != null) resumePositionMillis = savedInstanceState.getLong(STATE_POSITION_MILLIS);
        streamExtractor = new YtDlpStreamExtractor(this);
        preferences = new AppPreferences(this);

        bindViews();
        createPlayer();
        startExtraction();
        startSponsorBlockFetchIfEnabled();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (player != null) outState.putLong(STATE_POSITION_MILLIS, player.getCurrentPosition());
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        extractionExecutor.shutdownNow();
        sponsorBlockExecutor.shutdownNow();
        mainThreadHandler.removeCallbacksAndMessages(null);
        segmentSkipController.stop();
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }

    private void bindViews() {
        playerView = findViewById(R.id.player_view);
        topBar = findViewById(R.id.player_top_bar);
        loadingPanel = findViewById(R.id.loading_panel);
        errorPanel = findViewById(R.id.error_panel);
        errorMessage = findViewById(R.id.error_message);
        titleView = findViewById(R.id.video_title);
        debugOverlay = findViewById(R.id.stream_debug_overlay);

        playerView.setControllerVisibilityListener(new TopBarVisibilitySync());
        findViewById(R.id.retry_button).setOnClickListener(new RetryClickListener());
        findViewById(R.id.open_in_webview_button).setOnClickListener(new OpenInWebViewClickListener());
        findViewById(R.id.stream_info_button).setOnClickListener(new StreamInfoClickListener());
        findViewById(R.id.download_button).setOnClickListener(new DownloadClickListener());
    }

    private void createPlayer() {
        player = new ExoPlayer.Builder(this).build();
        player.addListener(new PlaybackErrorListener());
        playerView.setPlayer(player);
        segmentSkipController = new SegmentSkipController(this, player);
    }

    /**
     * Consulta SponsorBlock en paralelo a la extracción, si el usuario lo tiene activado.
     */
    private void startSponsorBlockFetchIfEnabled() {
        if (!preferences.isSponsorBlockEnabled()) return;
        sponsorBlockExecutor.execute(new SponsorBlockFetchTask());
    }

    /**
     * Activa el salto automático y marca los segmentos en la barra de progreso.
     * @param segments Segmentos saltables del vídeo
     */
    private void applySponsorSegments(List<SponsorSegment> segments) {
        segmentSkipController.start(segments);
        long[] markerPositions = new long[segments.size()];
        boolean[] markerPlayed = new boolean[segments.size()];
        for (int index = 0; index < segments.size(); index++) {
            markerPositions[index] = segments.get(index).getStartMillis();
        }
        playerView.setExtraAdGroupMarkers(markerPositions, markerPlayed);
    }

    /**
     * Lanza la extracción con yt-dlp en segundo plano y muestra el indicador de carga.
     */
    private void startExtraction() {
        showLoading();
        extractionExecutor.execute(new ExtractionTask());
    }

    /**
     * Selecciona los streams y comienza la reproducción. Se ejecuta en el hilo principal.
     * @param streamInfo Información devuelta por yt-dlp
     */
    private void playStreams(StreamInfo streamInfo) {
        currentStreamInfo = streamInfo;
        titleView.setText(streamInfo.title);

        BestBitrateFormatSelector selector = new BestBitrateFormatSelector(preferences.getMaxVideoHeight(),
                HardwareCodecSupport.getPlayableCodecs(), preferences.getPreferredCodec());
        SelectedStreams selectedStreams = selector.select(streamInfo);
        if (selectedStreams == null) {
            showError(getString(R.string.player_no_playable_format));
            return;
        }

        debugOverlay.setText(selectedStreams.describe());
        player.setMediaSource(StreamMediaSourceFactory.create(selectedStreams));
        player.prepare();
        if (resumePositionMillis > 0) player.seekTo(resumePositionMillis);
        player.setPlayWhenReady(true);
        showPlayer();
    }

    private void showLoading() {
        loadingPanel.setVisibility(View.VISIBLE);
        errorPanel.setVisibility(View.GONE);
    }

    private void showPlayer() {
        loadingPanel.setVisibility(View.GONE);
        errorPanel.setVisibility(View.GONE);
    }

    private void showError(String message) {
        loadingPanel.setVisibility(View.GONE);
        errorPanel.setVisibility(View.VISIBLE);
        errorMessage.setText(message);
    }

    private void hideSystemBars() {
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }

    /**
     * Alternativa si el reproductor nativo falla: abre el vídeo en la app oficial o en el navegador.
     */
    private void openInWebView() {
        Intent externalIntent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(YoutubeUrls.buildWatchUrl(videoId)));
        try {
            startActivity(externalIntent);
        } catch (android.content.ActivityNotFoundException noHandler) {
            Toast.makeText(this, R.string.player_no_external_app, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Las URLs de googlevideo caducan; si la reproducción falla con un error HTTP se vuelve a
     * extraer una vez descartando la caché antes de mostrar el error.
     */
    private void handlePlaybackError(PlaybackException error) {
        boolean isHttpError = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS;
        if (isHttpError && !alreadyRetriedAfterExpiredUrl) {
            alreadyRetriedAfterExpiredUrl = true;
            resumePositionMillis = player.getCurrentPosition();
            streamExtractor.invalidateCache(videoId);
            startExtraction();
            return;
        }
        showError(getString(R.string.player_playback_error, error.getErrorCodeName()));
    }

    /**
     * Tarea de fondo que ejecuta yt-dlp y entrega el resultado al hilo principal.
     */
    private class ExtractionTask implements Runnable {
        @Override
        public void run() {
            try {
                StreamInfo streamInfo = streamExtractor.extract(videoId);
                mainThreadHandler.post(new ExtractionSucceeded(streamInfo));
            } catch (YtDlpStreamExtractor.ExtractionException extractionError) {
                mainThreadHandler.post(new ExtractionFailed(extractionError.getMessage()));
            }
        }
    }

    private class ExtractionSucceeded implements Runnable {
        private final StreamInfo streamInfo;

        ExtractionSucceeded(StreamInfo streamInfo) {
            this.streamInfo = streamInfo;
        }

        @Override
        public void run() {
            if (isDestroyed()) return;
            playStreams(streamInfo);
        }
    }

    private class ExtractionFailed implements Runnable {
        private final String message;

        ExtractionFailed(String message) {
            this.message = message;
        }

        @Override
        public void run() {
            if (isDestroyed()) return;
            showError(message);
        }
    }

    private class SponsorBlockFetchTask implements Runnable {
        @Override
        public void run() {
            try {
                List<SponsorSegment> segments = new SponsorBlockClient()
                        .fetchSkippableSegments(videoId, preferences.getSponsorBlockCategories());
                mainThreadHandler.post(new SponsorSegmentsLoaded(segments));
            } catch (IOException sponsorBlockError) {
                // SponsorBlock es opcional: si falla, el vídeo se reproduce igualmente
                Log.w(TAG, "No se han podido obtener los segmentos de SponsorBlock", sponsorBlockError);
            }
        }
    }

    private class SponsorSegmentsLoaded implements Runnable {
        private final List<SponsorSegment> segments;

        SponsorSegmentsLoaded(List<SponsorSegment> segments) {
            this.segments = segments;
        }

        @Override
        public void run() {
            if (isDestroyed()) return;
            applySponsorSegments(segments);
        }
    }

    private class PlaybackErrorListener implements Player.Listener {
        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            handlePlaybackError(error);
        }
    }

    /**
     * Muestra la barra superior (título y acciones) a la vez que los controles del reproductor.
     */
    private class TopBarVisibilitySync implements PlayerView.ControllerVisibilityListener {
        @Override
        public void onVisibilityChanged(int visibility) {
            topBar.setVisibility(visibility);
        }
    }

    private class RetryClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            alreadyRetriedAfterExpiredUrl = false;
            streamExtractor.invalidateCache(videoId);
            startExtraction();
        }
    }

    private class OpenInWebViewClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            openInWebView();
        }
    }

    private class DownloadClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            String title = currentStreamInfo == null ? null : currentStreamInfo.title;
            VideoDownloadScheduler.enqueue(NativePlayerActivity.this, videoId, title);
            Toast.makeText(NativePlayerActivity.this, R.string.download_enqueued, Toast.LENGTH_SHORT).show();
        }
    }

    private class StreamInfoClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            boolean visible = debugOverlay.getVisibility() == View.VISIBLE;
            debugOverlay.setVisibility(visible ? View.GONE : View.VISIBLE);
        }
    }
}
