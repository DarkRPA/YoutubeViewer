package com.eryos.youtuberviewer.player;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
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
import com.eryos.youtuberviewer.extractor.SelectedStreams;
import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.extractor.SubtitleOption;
import com.eryos.youtuberviewer.extractor.SubtitleOptionsBuilder;
import com.eryos.youtuberviewer.extractor.YtDlpStreamExtractor;
import com.eryos.youtuberviewer.innertube.FastPathHealth;
import com.eryos.youtuberviewer.innertube.YoutubeRepository;
import com.eryos.youtuberviewer.innertube.model.FeedPage;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.innertube.model.WatchPage;
import com.eryos.youtuberviewer.ryd.ReturnYouTubeDislikeClient;
import com.eryos.youtuberviewer.ryd.VideoVotes;
import com.eryos.youtuberviewer.session.YoutubeSession;
import com.eryos.youtuberviewer.settings.AppPreferences;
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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

    private PlaybackSession session;
    private ExoPlayer player;
    private final PlaybackErrorListener playbackErrorListener = new PlaybackErrorListener();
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
    /** Página del vídeo actual (canal, suscripción…) o null mientras se carga. */
    private WatchPage currentWatchPage;
    private CommentsPanelController commentsController;
    private WatchHeaderAdapter headerAdapter;
    private FeedAdapter relatedAdapter;

    private StreamInfo currentStreamInfo;
    private String relatedContinuationToken;
    private boolean loadingMoreRelated;
    private boolean alreadyRetriedAfterExpiredUrl;
    private boolean playbackFailed;
    /** true si ya se ha cambiado de la vía rápida a yt-dlp para este vídeo por un fallo de descarga. */
    private boolean fellBackToYtDlp;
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
        session = PlaybackSession.getInstance(this);

        bindViews(knownTitle);
        configurePlayerView();

        layoutController = new WatchLayoutController(this, (ConstraintLayout) findViewById(R.id.watch_root));
        layoutController.setLandscape(isLandscape(getResources().getConfiguration()));
        orientationLock = new OrientationLockReleaser(this);
        // El icono debe reflejar el estado real desde el principio (ver FullscreenButtonListener)
        playerView.setFullscreenButtonState(layoutController.isLandscape());
        commentsController = new CommentsPanelController(this, findViewById(R.id.comments_panel));
        loadingOverlay.setListener(new GameAreaResizer());
        getOnBackPressedDispatcher().addCallback(this, new WatchBackPressedCallback());

        openVideo(videoId, knownTitle);
    }

    /**
     * Los vídeos relacionados se abren en esta misma pantalla ({@code singleTop}) en lugar de apilarse.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String newVideoId = intent.getStringExtra(EXTRA_VIDEO_ID);
        if (newVideoId == null || newVideoId.equals(videoId)) return;
        resumePositionMillis = 0;
        openVideo(newVideoId, intent.getStringExtra(EXTRA_TITLE));
    }

    /**
     * Muestra un vídeo. Si la sesión ya lo tiene cargado (se vuelve desde el mini-reproductor) se reutiliza
     * tal cual, sin volver a extraer el stream; si no, se empieza de cero.
     */
    private void openVideo(String newVideoId, String knownTitle) {
        for (BackgroundTask<?> task : runningTasks) task.cancel();
        runningTasks.clear();
        videoId = newVideoId;
        currentStreamInfo = null;
        currentWatchPage = null;
        relatedContinuationToken = null;
        loadingMoreRelated = false;
        alreadyRetriedAfterExpiredUrl = false;
        playbackFailed = false;
        fellBackToYtDlp = false;
        errorPanel.setVisibility(View.GONE);
        debugOverlay.setText(null);
        layoutController.setCommentsOpen(false);
        commentsController.setCommentsSource(null);
        configureDetailsList(knownTitle);

        if (session.hasStreamFor(newVideoId)) {
            attachToSessionPlayer();
            loadingOverlay.hide();
            currentStreamInfo = session.getQualityController().getStreamInfo();
            playerTitle.setText(session.getTitle());
            headerAdapter.setTitle(session.getTitle());
            debugOverlay.setText(session.getQualityController().getCurrentStreams().describe());
            showSponsorMarkers(session.getSponsorSegments());
        } else {
            playerTitle.setText(knownTitle);
            session.startNewVideo(newVideoId, knownTitle);
            attachToSessionPlayer();
            startStreamExtraction();
            if (preferences.isSponsorBlockEnabled()) runningTasks.add(new SponsorBlockTask().start());
        }
        runningTasks.add(new WatchPageTask().start());
        runningTasks.add(new VotesTask().start());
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
    protected void onDestroy() {
        for (BackgroundTask<?> task : runningTasks) task.cancel();
        commentsController.cancel();
        if (player != null) player.removeListener(playbackErrorListener);
        playerView.setPlayer(null);
        // Al salir el vídeo sigue en el mini-reproductor, salvo que no haya llegado a cargarse o haya fallado
        boolean nothingToMinimize = !session.hasStreamFor(videoId) || playbackFailed;
        if (isFinishing() && nothingToMinimize) session.close();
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
        detailsList.setLayoutManager(new LinearLayoutManager(this));
        detailsList.addOnScrollListener(new RelatedInfiniteScrollListener());
        playerTitle.setText(knownTitle);

        findViewById(R.id.player_back_button).setOnClickListener(new ClickAction(ClickAction.BACK));
        findViewById(R.id.player_comments_button).setOnClickListener(new ClickAction(ClickAction.TOGGLE_COMMENTS));
        findViewById(R.id.player_info_button).setOnClickListener(new ClickAction(ClickAction.STREAM_INFO));
        findViewById(R.id.player_quality_button).setOnClickListener(new ClickAction(ClickAction.QUALITY));
        findViewById(R.id.player_subtitles_button).setOnClickListener(new ClickAction(ClickAction.SUBTITLES));
        findViewById(R.id.player_retry_button).setOnClickListener(new ClickAction(ClickAction.RETRY));
        findViewById(R.id.player_external_button).setOnClickListener(new ClickAction(ClickAction.OPEN_EXTERNAL));
        findViewById(R.id.comments_close_button).setOnClickListener(new ClickAction(ClickAction.CLOSE_COMMENTS));
    }

    private void configurePlayerView() {
        playerView.setControllerVisibilityListener(new TopBarVisibilitySync());
        playerView.setFullscreenButtonClickListener(new FullscreenButtonListener());
    }

    /**
     * Conecta la vista al reproductor de la sesión compartida. Se repite al cambiar de vídeo porque la
     * sesión puede recrear el reproductor (por ejemplo, al pasar a conexión lenta).
     */
    private void attachToSessionPlayer() {
        ExoPlayer sessionPlayer = session.getPlayer();
        if (player != sessionPlayer) {
            if (player != null) player.removeListener(playbackErrorListener);
            player = sessionPlayer;
            player.addListener(playbackErrorListener);
            playerView.setOnTouchListener(new DoubleTapSeekHandler(this, playerView, player,
                    (TextView) findViewById(R.id.seek_indicator_back), (TextView) findViewById(R.id.seek_indicator_forward)));
        }
        playerView.setPlayer(player);
    }

    /**
     * Crea la cabecera y la lista de relacionados del vídeo actual (se rehace al cambiar de vídeo).
     */
    private void configureDetailsList(String knownTitle) {
        headerAdapter = new WatchHeaderAdapter(new HeaderActionsHandler(), knownTitle);
        relatedAdapter = new FeedAdapter(new RelatedVideoClickListener());
        detailsList.setAdapter(new ConcatAdapter(headerAdapter, relatedAdapter));
        detailsList.scrollToPosition(0);
    }

    private static boolean isLandscape(Configuration configuration) {
        return configuration.orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    // ---------------------------------------------------------------- Reproducción

    private void startStreamExtraction() {
        startStreamExtraction(false);
    }

    /**
     * @param forceYtDlp true para no intentar la vía rápida (tras un fallo de descarga de sus streams)
     */
    private void startStreamExtraction(boolean forceYtDlp) {
        boolean useFastPath = preferences.isFastPlaybackEnabled() && !forceYtDlp;
        loadingOverlay.showLoading(getString(useFastPath ? R.string.player_loading_fast : R.string.player_extracting));
        errorPanel.setVisibility(View.GONE);
        runningTasks.add(new StreamExtractionTask(useFastPath).start());
    }

    private void playStreams(StreamInfo streamInfo) {
        currentStreamInfo = streamInfo;
        playerTitle.setText(streamInfo.title);
        headerAdapter.setTitle(streamInfo.title);

        // Se prepara ya (buffering) pero no se reproduce hasta cerrar el minijuego
        SelectedStreams selectedStreams = session.playStreams(streamInfo, resumePositionMillis, false);
        if (selectedStreams == null) {
            showPlaybackError(getString(R.string.player_no_playable_format));
            return;
        }
        debugOverlay.setText(selectedStreams.describe());
        loadingOverlay.markReady(new StartPlayback());
        enablePreferredSubtitleIfAvailable();
    }

    // ---------------------------------------------------------------- Subtítulos

    private List<SubtitleOption> listSubtitleOptions() {
        if (currentStreamInfo == null) return new ArrayList<>();
        return SubtitleOptionsBuilder.build(currentStreamInfo, Locale.getDefault().getLanguage());
    }

    /**
     * Si el usuario eligió un idioma de subtítulos en un vídeo anterior, se activa en este si existe
     * (se prefieren los manuales a los automáticos).
     */
    private void enablePreferredSubtitleIfAvailable() {
        String preferredLanguage = session.getPreferredSubtitleLanguage();
        if (preferredLanguage == null) return;
        for (SubtitleOption option : listSubtitleOptions()) {
            if (option.getBaseLanguage().equalsIgnoreCase(preferredLanguage)) {
                runningTasks.add(new SubtitleDownloadTask(option, false).start());
                return;
            }
        }
    }

    private void showSubtitlesDialog() {
        List<SubtitleOption> options = listSubtitleOptions();
        if (options.isEmpty()) {
            Toast.makeText(this, currentStreamInfo == null ? R.string.quality_not_ready : R.string.subtitles_none,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[options.size() + 1];
        labels[0] = getString(R.string.subtitles_off);
        int checkedIndex = 0;
        SubtitleOption current = session.getCurrentSubtitle();
        for (int index = 0; index < options.size(); index++) {
            SubtitleOption option = options.get(index);
            labels[index + 1] = option.automatic ? getString(R.string.subtitles_automatic_suffix, option.label) : option.label;
            if (current != null && current.vttUrl.equals(option.vttUrl)) checkedIndex = index + 1;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.subtitles_title)
                .setSingleChoiceItems(labels, checkedIndex, new SubtitleChosenListener(options))
                .show();
    }

    private class SubtitleChosenListener implements DialogInterface.OnClickListener {
        private final List<SubtitleOption> options;

        SubtitleChosenListener(List<SubtitleOption> options) {
            this.options = options;
        }

        @Override
        public void onClick(DialogInterface dialog, int which) {
            dialog.dismiss();
            if (which == 0) {
                session.setSubtitle(null, null);
                return;
            }
            runningTasks.add(new SubtitleDownloadTask(options.get(which - 1), true).start());
        }
    }

    /**
     * Descarga el subtítulo y, si todo va bien, lo activa. Un fallo solo muestra un aviso.
     */
    private class SubtitleDownloadTask extends BackgroundTask<Uri> {
        private final SubtitleOption option;
        private final boolean chosenByUser;
        private final String taskVideoId = videoId;

        SubtitleDownloadTask(SubtitleOption option, boolean chosenByUser) {
            this.option = option;
            this.chosenByUser = chosenByUser;
        }

        @Override
        protected Uri runInBackground() throws Exception {
            return new SubtitleDownloader(WatchActivity.this).download(taskVideoId, option);
        }

        @Override
        protected void onSucceeded(Uri subtitleFile) {
            if (!taskVideoId.equals(videoId)) return;
            session.setSubtitle(option, subtitleFile);
            if (chosenByUser) {
                Toast.makeText(WatchActivity.this, getString(R.string.subtitles_enabled, option.label), Toast.LENGTH_SHORT).show();
            }
        }

        @Override
        protected void onFailed(Exception error) {
            Log.w(TAG, "No se han podido descargar los subtítulos " + option.languageCode, error);
            if (chosenByUser) {
                Toast.makeText(WatchActivity.this, getString(R.string.subtitles_failed, error.getMessage()),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    /**
     * Menú de calidad: automática (según Ajustes y la conexión) o una resolución concreta.
     */
    private void showQualityDialog() {
        StreamQualityController quality = session.getQualityController();
        if (quality == null || quality.getStreamInfo() == null) {
            Toast.makeText(this, R.string.quality_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }
        List<Integer> resolutions = quality.getSelectableResolutions();
        String[] labels = new String[resolutions.size() + 1];
        int[] values = new int[resolutions.size() + 1];
        labels[0] = getString(R.string.quality_automatic, NetworkQuality.automaticMaxResolution(this));
        values[0] = StreamQualityController.AUTOMATIC;
        int checkedIndex = 0;
        for (int index = 0; index < resolutions.size(); index++) {
            int resolution = resolutions.get(index);
            labels[index + 1] = getString(R.string.quality_resolution, resolution);
            values[index + 1] = resolution;
            if (quality.getManualResolution() == resolution) checkedIndex = index + 1;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.quality_title, quality.getCurrentResolution()))
                .setSingleChoiceItems(labels, checkedIndex, new QualityChosenListener(values))
                .show();
    }

    private void applyQuality(int resolution) {
        SelectedStreams selected = session.chooseResolution(resolution);
        if (selected != null) debugOverlay.setText(selected.describe());
    }

    private class QualityChosenListener implements DialogInterface.OnClickListener {
        private final int[] values;

        QualityChosenListener(int[] values) {
            this.values = values;
        }

        @Override
        public void onClick(DialogInterface dialog, int which) {
            applyQuality(values[which]);
            dialog.dismiss();
        }
    }

    private class StartPlayback implements Runnable {
        @Override
        public void run() {
            if (player != null) player.play();
        }
    }

    private void showPlaybackError(String message) {
        playbackFailed = true;
        loadingOverlay.hide();
        errorPanel.setVisibility(View.VISIBLE);
        errorMessage.setText(message);
    }

    /**
     * Las URLs de googlevideo caducan: ante un error HTTP se vuelve a extraer una vez sin caché.
     */
    private void handlePlaybackError(PlaybackException error) {
        boolean isHttpError = PlaybackErrors.isHttpError(error);
        boolean streamFromFastPath = currentStreamInfo != null && currentStreamInfo.resolvedByFastPath;
        String boundIp = currentStreamInfo == null || session.getQualityController() == null
                || session.getQualityController().getCurrentStreams() == null ? "desconocida"
                : session.getQualityController().getCurrentStreams().getVideoFormat().describeBoundIpFamily();
        Log.w(TAG, "Error de reproducción en " + videoId + " (" + (streamFromFastPath ? "vía rápida" : "yt-dlp")
                + ", URL ligada a " + boundIp + "): " + PlaybackErrors.describe(error), error);

        // Si los formatos directos de la vía rápida dan error, se prueba su lista HLS (no exige token anti-bots)
        if (isHttpError && streamFromFastPath && currentStreamInfo.hasHlsFallback() && !currentStreamInfo.isHlsOnly()) {
            Log.i(TAG, "Reintentando " + videoId + " por HLS de la vía rápida");
            currentStreamInfo = currentStreamInfo.copyWithOnlyHls();
            session.playStreams(currentStreamInfo, player.getCurrentPosition(), true);
            return;
        }

        // Si la descarga de un stream de la vía rápida falla, se pasa a yt-dlp sin que el usuario lo note
        if (isHttpError && streamFromFastPath && !fellBackToYtDlp) {
            fellBackToYtDlp = true;
            FastPathHealth.recordStreamFailure();
            resumePositionMillis = player.getCurrentPosition();
            startStreamExtraction(true);
            return;
        }
        if (isHttpError && !alreadyRetriedAfterExpiredUrl) {
            alreadyRetriedAfterExpiredUrl = true;
            resumePositionMillis = player.getCurrentPosition();
            streamExtractor.invalidateCache(videoId);
            startStreamExtraction();
            return;
        }
        showPlaybackError(getString(R.string.player_playback_error, PlaybackErrors.describe(error)));
    }

    // ---------------------------------------------------------------- Detalles, relacionados y votos

    private void showWatchPage(WatchPage page) {
        currentWatchPage = page;
        headerAdapter.setWatchPage(page);
        session.updateMetadata(page.title, page.channelName);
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
        session.setSponsorSegments(segments);
        showSponsorMarkers(segments);
    }

    /**
     * Marca en la barra de progreso dónde empieza cada segmento de SponsorBlock.
     */
    private void showSponsorMarkers(List<SponsorSegment> segments) {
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
    /**
     * Cierra la pantalla del vídeo y vuelve a la anterior (el feed). Si el vídeo estaba cargado sigue en el
     * mini-reproductor (ver {@link #onDestroy()}).
     */
    private void closeVideo() {
        finish();
    }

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

    /**
     * Botón de suscripción: sin sesión avisa de que hay que iniciarla; para anular pide confirmación;
     * para suscribirse lo hace directamente.
     */
    private void onSubscribeButtonClicked() {
        if (currentWatchPage == null) return;
        if (!YoutubeSession.isLoggedIn()) {
            Toast.makeText(this, R.string.watch_subscribe_login_required, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!currentWatchPage.isSubscribed) {
            changeSubscription(true);
            return;
        }
        String channelName = currentWatchPage.channelName == null ? "" : currentWatchPage.channelName;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.watch_unsubscribe_title, channelName))
                .setPositiveButton(R.string.watch_unsubscribe_confirm, new UnsubscribeConfirmedListener())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Cambia el botón al momento y envía la petición; si YouTube falla se deshace (ver {@link SubscriptionTask}).
     */
    private void changeSubscription(boolean subscribe) {
        headerAdapter.setSubscribed(subscribe);
        runningTasks.add(new SubscriptionTask(currentWatchPage, subscribe).start());
    }

    private void openExternally() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(YoutubeUrls.buildWatchUrl(videoId))));
        } catch (ActivityNotFoundException noHandler) {
            Toast.makeText(this, R.string.player_no_external_app, Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- Tareas en segundo plano

    /**
     * Obtiene el stream con el método elegido en Ajustes. Con el método rápido, si YouTube no permite este
     * vídeo por esa vía (restricción de edad, miembros...), se recurre a yt-dlp automáticamente.
     */
    private class StreamExtractionTask extends BackgroundTask<StreamInfo> {
        private final boolean useFastPath;

        StreamExtractionTask(boolean useFastPath) {
            this.useFastPath = useFastPath;
        }

        @Override
        protected StreamInfo runInBackground() throws Exception {
            if (useFastPath) {
                try {
                    return repository.resolveStreamFast(videoId);
                } catch (IOException fastPathError) {
                    Log.i(TAG, "Vía rápida no disponible para " + videoId + ", se usa yt-dlp: " + fastPathError.getMessage());
                }
            }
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

    private class SubscriptionTask extends BackgroundTask<Void> {
        private final WatchPage page;
        private final boolean subscribe;

        SubscriptionTask(WatchPage page, boolean subscribe) {
            this.page = page;
            this.subscribe = subscribe;
        }

        @Override
        protected Void runInBackground() throws Exception {
            repository.setSubscribed(page, subscribe);
            return null;
        }

        @Override
        protected void onSucceeded(Void result) {
            if (subscribe && page.channelName != null) {
                Toast.makeText(WatchActivity.this, getString(R.string.watch_subscribed_toast, page.channelName),
                        Toast.LENGTH_SHORT).show();
            }
        }

        @Override
        protected void onFailed(Exception error) {
            Log.w(TAG, "No se ha podido cambiar la suscripción", error);
            if (page == currentWatchPage) headerAdapter.setSubscribed(!subscribe);
            Toast.makeText(WatchActivity.this, getString(R.string.watch_subscribe_failed, error.getMessage()),
                    Toast.LENGTH_LONG).show();
        }
    }

    private class UnsubscribeConfirmedListener implements DialogInterface.OnClickListener {
        @Override
        public void onClick(DialogInterface dialog, int which) {
            if (currentWatchPage != null) changeSubscription(false);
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
            // El mensaje incluye el código HTTP (p. ej. "Return YouTube Dislike HTTP 403")
            Log.w(TAG, "Return YouTube Dislike no disponible para " + videoId + ": " + error.getMessage(), error);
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

    /**
     * Agranda el área del vídeo mientras se juega y la devuelve a 16:9 al cerrarse la pantalla de carga.
     */
    private class GameAreaResizer implements LoadingGameOverlay.Listener {
        @Override
        public void onGameStarted() {
            layoutController.setGameExpanded(true);
        }

        @Override
        public void onOverlayClosed() {
            layoutController.setGameExpanded(false);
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

        @Override
        public void onSubscribeClicked() {
            onSubscribeButtonClicked();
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
     * Gesto o botón atrás del sistema: si los comentarios están abiertos los cierra; si no, vuelve al feed
     * directamente (aunque se esté en pantalla completa).
     */
    private class WatchBackPressedCallback extends OnBackPressedCallback {
        WatchBackPressedCallback() {
            super(true);
        }

        @Override
        public void handleOnBackPressed() {
            if (layoutController.isCommentsOpen()) {
                layoutController.setCommentsOpen(false);
            } else {
                closeVideo();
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
        static final int QUALITY = 6;
        static final int SUBTITLES = 7;
        private final int action;

        ClickAction(int action) {
            this.action = action;
        }

        @Override
        public void onClick(View view) {
            if (action == BACK) {
                closeVideo();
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
            } else if (action == QUALITY) {
                showQualityDialog();
            } else if (action == SUBTITLES) {
                showSubtitlesDialog();
            }
        }
    }
}
