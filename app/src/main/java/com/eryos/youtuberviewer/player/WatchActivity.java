package com.eryos.youtuberviewer.player;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.view.WindowCompat;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.browser.YoutubeUrls;
import com.eryos.youtuberviewer.download.VideoDownloadScheduler;
import com.eryos.youtuberviewer.extractor.BestBitrateFormatSelector;
import com.eryos.youtuberviewer.extractor.HardwareCodecSupport;
import com.eryos.youtuberviewer.extractor.SelectedStreams;
import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.extractor.YtDlpStreamExtractor;
import com.eryos.youtuberviewer.innertube.YoutubeRepository;
import com.eryos.youtuberviewer.innertube.model.FeedPage;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.innertube.model.WatchPage;
import com.eryos.youtuberviewer.ryd.ReturnYouTubeDislikeClient;
import com.eryos.youtuberviewer.ryd.VideoVotes;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.sponsorblock.SegmentSkipController;
import com.eryos.youtuberviewer.sponsorblock.SponsorBlockClient;
import com.eryos.youtuberviewer.sponsorblock.SponsorSegment;
import com.eryos.youtuberviewer.ui.BackgroundTask;
import com.eryos.youtuberviewer.ui.SystemBarsInsetsApplier;
import com.eryos.youtuberviewer.ui.VideoNavigator;
import com.eryos.youtuberviewer.ui.feed.FeedAdapter;
import com.eryos.youtuberviewer.ui.feed.VideoClickListener;
import com.eryos.youtuberviewer.ui.game.LoadingGameOverlay;
import com.eryos.youtuberviewer.ui.watch.CommentsPanelController;
import com.eryos.youtuberviewer.ui.watch.DoubleTapSeekHandler;
import com.eryos.youtuberviewer.ui.watch.OrientationLockReleaser;
import com.eryos.youtuberviewer.ui.watch.WatchHeaderAdapter;
import com.eryos.youtuberviewer.ui.watch.WatchLayoutController;

import java.util.ArrayList;
import java.util.List;

/**
 * Pantalla de un vídeo. Reproduce con Media3 el stream de mayor bitrate obtenido con yt-dlp y muestra,
 * en paralelo, los datos de Innertube (detalles, relacionados, comentarios), los votos de Return YouTube
 * Dislike y los segmentos de SponsorBlock.
 */
@OptIn(markerClass = UnstableApi.class)
public class WatchActivity extends AppCompatActivity {

    private static final String EXTRA_VIDEO_ID = "video_id";
    private static final String EXTRA_TITLE = "title";
    private static final String STATE_POSITION_MILLIS = "position_millis";
    private static final String TAG = "WatchActivity";
    private static final int RELATED_LOAD_MORE_THRESHOLD = 6;

    private String videoId;
    private AppPreferences preferences;
    private YtDlpStreamExtractor streamExtractor;
    private YoutubeRepository repository;

    private ExoPlayer player;
    private PlayerView playerView;
    private View topBar;
    private TextView playerTitle;
    private TextView debugOverlay;
    private LoadingGameOverlay loadingOverlay;
    private View errorPanel;
    private TextView errorMessage;
    private RecyclerView detailsList;

    private WatchLayoutController layoutController;
    private OrientationLockReleaser orientationLock;
    private CommentsPanelController commentsController;
    private SegmentSkipController segmentSkipController;
    private WatchHeaderAdapter headerAdapter;
    private FeedAdapter relatedAdapter;

    private StreamInfo currentStreamInfo;
    private String relatedContinuationToken;
    private boolean loadingMoreRelated;
    private boolean alreadyRetriedAfterExpiredUrl;
    private long resumePositionMillis;
    private final List<BackgroundTask<?>> runningTasks = new ArrayList<>();

    /**
     * @param context Contexto de origen
     * @param videoId Identificador del vídeo
     * @param title Título conocido para mostrarlo mientras carga (puede ser null)
     * @return Intent para abrir el vídeo
     */
    public static Intent createIntent(Context context, String videoId, String title) {
        Intent intent = new Intent(context, WatchActivity.class);
        intent.putExtra(EXTRA_VIDEO_ID, videoId);
        intent.putExtra(EXTRA_TITLE, title);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_watch);
        View watchRoot = findViewById(R.id.watch_root);
        new SystemBarsInsetsApplier(watchRoot, watchRoot, watchRoot).installOn(watchRoot);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        videoId = getIntent().getStringExtra(EXTRA_VIDEO_ID);
        String knownTitle = getIntent().getStringExtra(EXTRA_TITLE);
        if (savedInstanceState != null) resumePositionMillis = savedInstanceState.getLong(STATE_POSITION_MILLIS);
        preferences = new AppPreferences(this);
        streamExtractor = new YtDlpStreamExtractor(this);
        repository = YoutubeRepository.getInstance(this);

        bindViews(knownTitle);
        createPlayer();
        configureDetailsList(knownTitle);

        layoutController = new WatchLayoutController(this, (ConstraintLayout) findViewById(R.id.watch_root));
        layoutController.setLandscape(isLandscape(getResources().getConfiguration()));
        orientationLock = new OrientationLockReleaser(this);
        // El icono debe reflejar el estado real desde el principio (ver FullscreenButtonListener)
        playerView.setFullscreenButtonState(layoutController.isLandscape());
        commentsController = new CommentsPanelController(this, findViewById(R.id.comments_panel));
        getOnBackPressedDispatcher().addCallback(this, new WatchBackPressedCallback());

        startStreamExtraction();
        runningTasks.add(new WatchPageTask().start());
        runningTasks.add(new VotesTask().start());
        if (preferences.isSponsorBlockEnabled()) runningTasks.add(new SponsorBlockTask().start());
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        layoutController.setLandscape(isLandscape(newConfig));
        playerView.setFullscreenButtonState(layoutController.isLandscape());
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (player != null) outState.putLong(STATE_POSITION_MILLIS, player.getCurrentPosition());
    }

    @Override
    protected void onResume() {
        super.onResume();
        orientationLock.resumeListening();
    }

    @Override
    protected void onPause() {
        orientationLock.stopListening();
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        for (BackgroundTask<?> task : runningTasks) task.cancel();
        commentsController.cancel();
        segmentSkipController.stop();
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }

    private void bindViews(String knownTitle) {
        playerView = findViewById(R.id.player_view);
        topBar = findViewById(R.id.player_top_bar);
        playerTitle = findViewById(R.id.player_title);
        debugOverlay = findViewById(R.id.stream_debug_overlay);
        loadingOverlay = findViewById(R.id.player_loading_overlay);
        errorPanel = findViewById(R.id.player_error_panel);
        errorMessage = findViewById(R.id.player_error_message);
        detailsList = findViewById(R.id.watch_details_list);
        playerTitle.setText(knownTitle);

        findViewById(R.id.player_back_button).setOnClickListener(new ClickAction(ClickAction.BACK));
        findViewById(R.id.player_comments_button).setOnClickListener(new ClickAction(ClickAction.TOGGLE_COMMENTS));
        findViewById(R.id.player_info_button).setOnClickListener(new ClickAction(ClickAction.STREAM_INFO));
        findViewById(R.id.player_retry_button).setOnClickListener(new ClickAction(ClickAction.RETRY));
        findViewById(R.id.player_external_button).setOnClickListener(new ClickAction(ClickAction.OPEN_EXTERNAL));
        findViewById(R.id.comments_close_button).setOnClickListener(new ClickAction(ClickAction.CLOSE_COMMENTS));
    }

    private void createPlayer() {
        player = new ExoPlayer.Builder(this).build();
        player.addListener(new PlaybackErrorListener());
        playerView.setPlayer(player);
        playerView.setControllerVisibilityListener(new TopBarVisibilitySync());
        playerView.setFullscreenButtonClickListener(new FullscreenButtonListener());
        playerView.setOnTouchListener(new DoubleTapSeekHandler(this, playerView, player,
                (TextView) findViewById(R.id.seek_indicator_back), (TextView) findViewById(R.id.seek_indicator_forward)));
        segmentSkipController = new SegmentSkipController(this, player);
    }

    private void configureDetailsList(String knownTitle) {
        headerAdapter = new WatchHeaderAdapter(new HeaderActionsHandler(), knownTitle);
        relatedAdapter = new FeedAdapter(new RelatedVideoClickListener());
        detailsList.setLayoutManager(new LinearLayoutManager(this));
        detailsList.setAdapter(new ConcatAdapter(headerAdapter, relatedAdapter));
        detailsList.addOnScrollListener(new RelatedInfiniteScrollListener());
    }

    private static boolean isLandscape(Configuration configuration) {
        return configuration.orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    // ---------------------------------------------------------------- Reproducción

    private void startStreamExtraction() {
        loadingOverlay.showLoading(getString(R.string.player_extracting));
        errorPanel.setVisibility(View.GONE);
        runningTasks.add(new StreamExtractionTask().start());
    }

    private void playStreams(StreamInfo streamInfo) {
        currentStreamInfo = streamInfo;
        playerTitle.setText(streamInfo.title);
        headerAdapter.setTitle(streamInfo.title);

        BestBitrateFormatSelector selector = new BestBitrateFormatSelector(preferences.getMaxVideoHeight(),
                HardwareCodecSupport.getPlayableCodecs(), preferences.getPreferredCodec());
        SelectedStreams selectedStreams = selector.select(streamInfo);
        if (selectedStreams == null) {
            showPlaybackError(getString(R.string.player_no_playable_format));
            return;
        }
        debugOverlay.setText(selectedStreams.describe());
        player.setMediaSource(StreamMediaSourceFactory.create(selectedStreams));
        player.prepare();
        if (resumePositionMillis > 0) player.seekTo(resumePositionMillis);
        // Se prepara ya (buffering) pero no se reproduce hasta cerrar el minijuego
        player.setPlayWhenReady(false);
        loadingOverlay.markReady(new StartPlayback());
    }

    private class StartPlayback implements Runnable {
        @Override
        public void run() {
            if (player != null) player.play();
        }
    }

    private void showPlaybackError(String message) {
        loadingOverlay.hide();
        errorPanel.setVisibility(View.VISIBLE);
        errorMessage.setText(message);
    }

    /**
     * Las URLs de googlevideo caducan: ante un error HTTP se vuelve a extraer una vez sin caché.
     */
    private void handlePlaybackError(PlaybackException error) {
        boolean isHttpError = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS;
        if (isHttpError && !alreadyRetriedAfterExpiredUrl) {
            alreadyRetriedAfterExpiredUrl = true;
            resumePositionMillis = player.getCurrentPosition();
            streamExtractor.invalidateCache(videoId);
            startStreamExtraction();
            return;
        }
        showPlaybackError(getString(R.string.player_playback_error, error.getErrorCodeName()));
    }

    // ---------------------------------------------------------------- Detalles, relacionados y votos

    private void showWatchPage(WatchPage page) {
        headerAdapter.setWatchPage(page);
        if (page.title != null && currentStreamInfo == null) playerTitle.setText(page.title);
        relatedContinuationToken = page.related.continuationToken;
        relatedAdapter.replaceAll(page.related.items);
        commentsController.setCommentsSource(page.commentsContinuationToken);
        if (layoutController.isCommentsOpen()) commentsController.onPanelOpened();
    }

    private void loadMoreRelated() {
        if (loadingMoreRelated || relatedContinuationToken == null) return;
        loadingMoreRelated = true;
        relatedAdapter.setLoadingFooterVisible(true);
        runningTasks.add(new MoreRelatedTask(relatedContinuationToken).start());
    }

    private void applySponsorSegments(List<SponsorSegment> segments) {
        segmentSkipController.start(segments);
        long[] markerPositions = new long[segments.size()];
        boolean[] markerPlayed = new boolean[segments.size()];
        for (int index = 0; index < segments.size(); index++) {
            markerPositions[index] = segments.get(index).getStartMillis();
        }
        playerView.setExtraAdGroupMarkers(markerPositions, markerPlayed);
    }

    // ---------------------------------------------------------------- Acciones

    private void toggleComments() {
        boolean open = !layoutController.isCommentsOpen();
        layoutController.setCommentsOpen(open);
        if (open) commentsController.onPanelOpened();
    }

    /**
     * Fuerza la orientación pedida por el usuario; se libera sola al girar el móvil a esa posición.
     * @param landscape true para pantalla completa horizontal
     */
    private void requestOrientation(boolean landscape) {
        orientationLock.lockTo(landscape);
    }

    private void downloadVideo() {
        String title = currentStreamInfo == null ? playerTitle.getText().toString() : currentStreamInfo.title;
        VideoDownloadScheduler.enqueue(this, videoId, title);
        Toast.makeText(this, R.string.download_enqueued, Toast.LENGTH_SHORT).show();
    }

    private void shareVideo() {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, YoutubeUrls.buildWatchUrl(videoId));
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_chooser_title)));
    }

    private void openExternally() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(YoutubeUrls.buildWatchUrl(videoId))));
        } catch (ActivityNotFoundException noHandler) {
            Toast.makeText(this, R.string.player_no_external_app, Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- Tareas en segundo plano

    private class StreamExtractionTask extends BackgroundTask<StreamInfo> {
        @Override
        protected StreamInfo runInBackground() throws Exception {
            return streamExtractor.extract(videoId);
        }

        @Override
        protected void onSucceeded(StreamInfo streamInfo) {
            playStreams(streamInfo);
        }

        @Override
        protected void onFailed(Exception error) {
            showPlaybackError(String.valueOf(error.getMessage()));
        }
    }

    private class WatchPageTask extends BackgroundTask<WatchPage> {
        @Override
        protected WatchPage runInBackground() throws Exception {
            return repository.loadWatchPage(videoId);
        }

        @Override
        protected void onSucceeded(WatchPage page) {
            showWatchPage(page);
        }

        @Override
        protected void onFailed(Exception error) {
            Log.w(TAG, "No se ha podido cargar la página del vídeo", error);
            commentsController.setCommentsSource(null);
        }
    }

    private class MoreRelatedTask extends BackgroundTask<FeedPage> {
        private final String token;

        MoreRelatedTask(String token) {
            this.token = token;
        }

        @Override
        protected FeedPage runInBackground() throws Exception {
            return repository.loadMoreRelated(token);
        }

        @Override
        protected void onSucceeded(FeedPage page) {
            loadingMoreRelated = false;
            relatedContinuationToken = page.continuationToken;
            relatedAdapter.append(page.items);
        }

        @Override
        protected void onFailed(Exception error) {
            loadingMoreRelated = false;
            relatedAdapter.setLoadingFooterVisible(false);
        }
    }

    private class VotesTask extends BackgroundTask<VideoVotes> {
        @Override
        protected VideoVotes runInBackground() throws Exception {
            return new ReturnYouTubeDislikeClient().fetchVotes(videoId);
        }

        @Override
        protected void onSucceeded(VideoVotes votes) {
            headerAdapter.setVotes(votes);
        }

        @Override
        protected void onFailed(Exception error) {
            Log.w(TAG, "Return YouTube Dislike no disponible", error);
        }
    }

    private class SponsorBlockTask extends BackgroundTask<List<SponsorSegment>> {
        @Override
        protected List<SponsorSegment> runInBackground() throws Exception {
            return new SponsorBlockClient().fetchSkippableSegments(videoId, preferences.getSponsorBlockCategories());
        }

        @Override
        protected void onSucceeded(List<SponsorSegment> segments) {
            applySponsorSegments(segments);
        }

        @Override
        protected void onFailed(Exception error) {
            Log.w(TAG, "SponsorBlock no disponible", error);
        }
    }

    // ---------------------------------------------------------------- Listeners

    private class PlaybackErrorListener implements Player.Listener {
        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            handlePlaybackError(error);
        }
    }

    /**
     * La barra superior (título y acciones) aparece y desaparece junto con los controles.
     */
    private class TopBarVisibilitySync implements PlayerView.ControllerVisibilityListener {
        @Override
        public void onVisibilityChanged(int visibility) {
            topBar.animate().cancel();
            if (visibility == View.VISIBLE) {
                topBar.setAlpha(0f);
                topBar.setVisibility(View.VISIBLE);
                topBar.animate().alpha(1f).setDuration(200).start();
            } else {
                topBar.animate().alpha(0f).setDuration(200).withEndAction(new HideViewAction(topBar)).start();
            }
        }
    }

    private class FullscreenButtonListener implements PlayerView.FullscreenButtonClickListener {
        @Override
        public void onFullscreenButtonClick(boolean isFullScreen) {
            // Media3 también llama aquí cuando el código actualiza el icono con setFullscreenButtonState()
            // (por ejemplo al rotar). Si el estado ya coincide con la orientación actual no es una petición
            // del usuario: responder pidiendo la orientación contraria provocaba un bucle infinito de giros.
            if (isFullScreen == layoutController.isLandscape()) return;
            requestOrientation(isFullScreen);
        }
    }

    private class HeaderActionsHandler implements WatchHeaderAdapter.HeaderActions {
        @Override
        public void onCommentsClicked() {
            toggleComments();
        }

        @Override
        public void onDownloadClicked() {
            downloadVideo();
        }

        @Override
        public void onShareClicked() {
            shareVideo();
        }
    }

    private class RelatedVideoClickListener implements VideoClickListener {
        @Override
        public void onVideoClicked(VideoItem video) {
            VideoNavigator.openVideo(WatchActivity.this, video.videoId, video.title);
        }

        @Override
        public void onShortClicked(VideoItem shortItem, List<VideoItem> shelf) {
            VideoNavigator.openShorts(WatchActivity.this, shortItem, shelf);
        }
    }

    private class RelatedInfiniteScrollListener extends RecyclerView.OnScrollListener {
        @Override
        public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
            if (dy <= 0) return;
            LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
            if (layoutManager == null) return;
            int totalItems = recyclerView.getAdapter() == null ? 0 : recyclerView.getAdapter().getItemCount();
            if (layoutManager.findLastVisibleItemPosition() >= totalItems - RELATED_LOAD_MORE_THRESHOLD) loadMoreRelated();
        }
    }

    /**
     * Atrás: primero cierra comentarios, después sale de horizontal y, por último, cierra el vídeo.
     */
    private class WatchBackPressedCallback extends OnBackPressedCallback {
        WatchBackPressedCallback() {
            super(true);
        }

        @Override
        public void handleOnBackPressed() {
            if (layoutController.isCommentsOpen()) {
                layoutController.setCommentsOpen(false);
            } else if (layoutController.isLandscape()) {
                requestOrientation(false);
            } else {
                finish();
            }
        }
    }

    private static class HideViewAction implements Runnable {
        private final View view;

        HideViewAction(View view) {
            this.view = view;
        }

        @Override
        public void run() {
            view.setVisibility(View.GONE);
            view.setAlpha(1f);
        }
    }

    /**
     * Acciones de los botones fijos de la pantalla.
     */
    private class ClickAction implements View.OnClickListener {
        static final int BACK = 0;
        static final int TOGGLE_COMMENTS = 1;
        static final int STREAM_INFO = 2;
        static final int RETRY = 3;
        static final int OPEN_EXTERNAL = 4;
        static final int CLOSE_COMMENTS = 5;
        private final int action;

        ClickAction(int action) {
            this.action = action;
        }

        @Override
        public void onClick(View view) {
            if (action == BACK) {
                getOnBackPressedDispatcher().onBackPressed();
            } else if (action == TOGGLE_COMMENTS) {
                toggleComments();
            } else if (action == STREAM_INFO) {
                debugOverlay.setVisibility(debugOverlay.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            } else if (action == RETRY) {
                alreadyRetriedAfterExpiredUrl = false;
                streamExtractor.invalidateCache(videoId);
                startStreamExtraction();
            } else if (action == OPEN_EXTERNAL) {
                openExternally();
            } else if (action == CLOSE_COMMENTS) {
                layoutController.setCommentsOpen(false);
            }
        }
    }
}
