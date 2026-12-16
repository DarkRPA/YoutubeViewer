package com.eryos.youtuberviewer.ui.shorts;

import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.preload.DefaultPreloadManager;
import androidx.media3.exoplayer.source.preload.TargetPreloadStatusControl;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import androidx.viewpager2.widget.ViewPager2;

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
import com.eryos.youtuberviewer.innertube.FastPathHealth;
import com.eryos.youtuberviewer.player.NetworkQuality;
import com.eryos.youtuberviewer.player.PlaybackErrors;
import com.eryos.youtuberviewer.player.PlaybackSession;
import com.eryos.youtuberviewer.player.PlayerFactory;
import com.eryos.youtuberviewer.player.StreamMediaSourceFactory;
import com.eryos.youtuberviewer.ryd.ReturnYouTubeDislikeClient;
import com.eryos.youtuberviewer.ryd.VideoVotes;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.ui.BackgroundTask;
import com.eryos.youtuberviewer.ui.watch.CommentsPanelController;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lógica del reproductor vertical de Shorts, compartida por la pestaña Shorts y la pantalla que se abre
 * desde una estantería:
 * <ul>
 *     <li>Un único ExoPlayer y un único PlayerView que se mueven a la página visible.</li>
 *     <li>Se pre-extraen con yt-dlp los {@value #PREFETCH_AHEAD} Shorts siguientes para que al deslizar
 *     empiecen al instante.</li>
 *     <li>Al acercarse al final se pide la continuación de la secuencia.</li>
 * </ul>
 */
@OptIn(markerClass = UnstableApi.class)
public class ShortsPagerController {

    private static final String TAG = "ShortsPager";
    /** Cuánto de cada Short siguiente se descarga por adelantado. */
    private static final long PRELOAD_DURATION_MILLIS = 3000;
    /** Los Shorts a más de esta distancia por detrás liberan su precarga. */
    private static final int KEEP_BEHIND = 2;
    private static final int LOAD_MORE_THRESHOLD = 3;

    /** Avisos al contenedor (fragmento o actividad). */
    public interface Host {
        /** Se ha terminado de cargar la primera página (o ha fallado). */
        void onInitialLoadFinished(boolean success, String errorMessage);

        /** El primer Short ya muestra imagen (se llama una sola vez). */
        void onFirstVideoReady();
    }

    private final Context context;
    private final Host host;
    private final ViewPager2 pager;
    private final List<ShortItemState> items = new ArrayList<>();
    private final ShortsPageAdapter adapter;
    private final ExoPlayer player;
    private final DefaultPreloadManager preloadManager;
    private final int preloadAhead;
    private final PlayerView playerView;
    private final YtDlpStreamExtractor streamExtractor;
    private final YoutubeRepository repository;
    private final AppPreferences preferences;
    private final Set<String> knownVideoIds = new HashSet<>();
    private final List<BackgroundTask<?>> runningTasks = new ArrayList<>();
    /** Las extracciones se hacen de una en una: si hay que recurrir a yt-dlp, cada una arranca un proceso Python. */
    private final ExecutorService extractionExecutor = Executors.newSingleThreadExecutor();

    /** Lo lee también el hilo de precarga (en {@link ShortsPreloadControl}). */
    private volatile int currentPosition = -1;
    private String continuationToken;
    private boolean loadingMore;
    private boolean active = true;
    private boolean firstVideoReadyNotified;

    public ShortsPagerController(Context context, ViewPager2 pager, Host host) {
        this.context = context;
        this.pager = pager;
        this.host = host;
        this.streamExtractor = new YtDlpStreamExtractor(context);
        this.repository = YoutubeRepository.getInstance(context);
        this.preferences = new AppPreferences(context);

        boolean slowConnection = NetworkQuality.isSlowConnectionActive(context);
        this.preloadAhead = slowConnection ? 1 : preferences.getShortsPreloadCount();
        // El reproductor y el gestor de precarga comparten búfer, ancho de banda y selección de pistas
        DefaultPreloadManager.Builder preloadBuilder = new DefaultPreloadManager.Builder(context, new ShortsPreloadControl())
                .setLoadControl(PlayerFactory.createLoadControl(slowConnection));
        this.player = preloadBuilder.buildExoPlayer();
        this.preloadManager = preloadBuilder.build();
        player.setRepeatMode(Player.REPEAT_MODE_ONE);
        player.addListener(new FirstFrameListener());
        player.addListener(new ShortPlaybackErrorListener());

        this.playerView = (PlayerView) LayoutInflater.from(context).inflate(R.layout.view_shorts_player, null, false);
        playerView.setPlayer(player);
        playerView.setUseController(false);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);

        this.adapter = new ShortsPageAdapter(items, new PageActionsHandler());
        pager.setAdapter(adapter);
        pager.setOffscreenPageLimit(1);
        pager.registerOnPageChangeCallback(new PageChangeListener());
    }

    /**
     * Carga la secuencia de la pestaña Shorts (semilla del inicio o de una búsqueda).
     */
    public void loadInitialFeed() {
        runningTasks.add(new InitialFeedTask().start());
    }

    /**
     * Empieza por unos Shorts ya conocidos (los de una estantería) y continúa con la secuencia del pulsado.
     * @param initialItems Shorts a mostrar primero (el primero es el pulsado)
     */
    public void startWith(List<VideoItem> initialItems) {
        appendItems(initialItems);
        if (!initialItems.isEmpty()) continuationToken = initialItems.get(0).shortsSequenceParams;
        host.onInitialLoadFinished(!items.isEmpty(), null);
        if (!items.isEmpty()) onPageShown(0);
    }

    /** La pantalla deja de verse (pestaña oculta o actividad en segundo plano). */
    public void pause() {
        active = false;
        player.pause();
    }

    /** La pantalla vuelve a verse. */
    public void resume() {
        active = true;
        PlaybackSession.getInstance(context).pause();
        if (currentPosition >= 0 && items.get(currentPosition).streamInfo != null) player.play();
    }

    /** Libera el reproductor y cancela las tareas. */
    public void release() {
        for (BackgroundTask<?> task : runningTasks) task.cancel();
        extractionExecutor.shutdownNow();
        preloadManager.release();
        player.release();
    }

    private void appendItems(List<VideoItem> newItems) {
        int insertPosition = items.size();
        int added = 0;
        for (VideoItem item : newItems) {
            if (!knownVideoIds.add(item.videoId)) continue;
            items.add(new ShortItemState(item));
            added++;
        }
        if (added > 0) adapter.notifyItemRangeInserted(insertPosition, added);
    }

    /**
     * Se muestra una página: se mueve el reproductor a ella, se reproduce (o se extrae) y se precargan las siguientes.
     */
    private void onPageShown(int position) {
        if (position < 0 || position >= items.size()) return;
        currentPosition = position;
        if (active) PlaybackSession.getInstance(context).pause();
        preloadManager.setCurrentPlayingIndex(position);
        preloadManager.invalidate();
        attachPlayerViewTo(position);

        ShortItemState state = items.get(position);
        if (state.streamInfo != null) {
            play(state);
        } else {
            // Mientras se obtiene este Short no debe seguir sonando el anterior
            player.stop();
            player.clearMediaItems();
            extract(position);
        }
        if (state.votes == null) runningTasks.add(new VotesTask(position).start());
        for (int offset = 1; offset <= preloadAhead; offset++) extract(position + offset);
        releaseFarPreloads(position);
        if (position >= items.size() - LOAD_MORE_THRESHOLD) loadMore();
    }

    /**
     * Elige los streams del Short y registra su fuente en el gestor de precarga, que descargará sus primeros
     * segundos si está entre los siguientes.
     * @return true si se ha podido registrar
     */
    private boolean registerPreload(int position) {
        ShortItemState state = items.get(position);
        if (state.mediaSource != null) return true;
        BestBitrateFormatSelector selector = new BestBitrateFormatSelector(NetworkQuality.automaticMaxResolution(context),
                HardwareCodecSupport.getPlayableCodecs(), preferences.getPreferredCodec());
        SelectedStreams selectedStreams = selector.select(state.streamInfo);
        if (selectedStreams == null) {
            state.errorMessage = context.getString(R.string.player_no_playable_format);
            refreshPage(position);
            return false;
        }
        state.mediaSource = StreamMediaSourceFactory.create(selectedStreams);
        state.mediaKey = state.mediaSource.getMediaItem();
        preloadManager.add(state.mediaSource, position);
        preloadManager.invalidate();
        return true;
    }

    private void unregisterPreload(ShortItemState state) {
        if (state.mediaSource != null) preloadManager.remove(state.mediaSource);
        state.mediaSource = null;
        state.mediaKey = null;
    }

    /** Libera la precarga de los Shorts que han quedado muy atrás (se rehace si se vuelve a ellos). */
    private void releaseFarPreloads(int position) {
        for (int index = 0; index < position - KEEP_BEHIND; index++) {
            if (items.get(index).mediaSource != null) unregisterPreload(items.get(index));
        }
    }

    private void attachPlayerViewTo(int position) {
        ShortsPageAdapter.ShortPageViewHolder holder = adapter.getBoundHolder(position);
        if (holder == null) {
            // La página aún no está creada: se reintenta tras el siguiente pase de layout
            pager.post(new AttachPlayerLater(position));
            return;
        }
        ViewGroup currentParent = (ViewGroup) playerView.getParent();
        if (currentParent != null) currentParent.removeView(playerView);
        holder.playerContainer.addView(playerView);
    }

    /**
     * Reproduce el Short actual usando su fuente precargada (empieza al instante si ya tiene datos).
     */
    private void play(ShortItemState state) {
        if (!registerPreload(currentPosition)) return;
        MediaSource preloaded = preloadManager.getMediaSource(state.mediaKey);
        player.setMediaSource(preloaded != null ? preloaded : state.mediaSource);
        player.prepare();
        player.setPlayWhenReady(active);
    }

    private void extract(int position) {
        extract(position, false);
    }

    /**
     * @param forceYtDlp true para no intentar la vía rápida (tras un fallo de descarga de sus streams)
     */
    private void extract(int position, boolean forceYtDlp) {
        if (position < 0 || position >= items.size()) return;
        ShortItemState state = items.get(position);
        if (state.streamInfo != null || state.extracting) return;
        state.extracting = true;
        runningTasks.add(new ExtractionTask(position, forceYtDlp).startOn(extractionExecutor));
    }

    /**
     * Si el Short actual venía de la vía rápida y su descarga falla, se vuelve a obtener con yt-dlp.
     */
    private void handleShortPlaybackError(PlaybackException error) {
        if (currentPosition < 0 || currentPosition >= items.size()) return;
        ShortItemState state = items.get(currentPosition);
        boolean fromFastPath = state.streamInfo != null && state.streamInfo.resolvedByFastPath;
        Log.w(TAG, "Error reproduciendo Short " + state.item.videoId + " (" + (fromFastPath ? "vía rápida" : "yt-dlp")
                + "): " + PlaybackErrors.describe(error), error);
        if (PlaybackErrors.isHttpError(error) && fromFastPath) {
            FastPathHealth.recordStreamFailure();
            unregisterPreload(state);
            state.streamInfo = null;
            extract(currentPosition, true);
            return;
        }
        state.errorMessage = context.getString(R.string.player_playback_error, PlaybackErrors.describe(error));
        refreshPage(currentPosition);
    }

    private void loadMore() {
        if (loadingMore || continuationToken == null) return;
        loadingMore = true;
        runningTasks.add(new MoreShortsTask(continuationToken).start());
    }

    private void notifyFirstVideoReadyOnce() {
        if (firstVideoReadyNotified) return;
        firstVideoReadyNotified = true;
        host.onFirstVideoReady();
    }

    private void refreshPage(int position) {
        ShortsPageAdapter.ShortPageViewHolder holder = adapter.getBoundHolder(position);
        if (holder != null) holder.updateTexts(items.get(position));
    }

    private void togglePlayback(int position) {
        if (position != currentPosition) return;
        ShortsPageAdapter.ShortPageViewHolder holder = adapter.getBoundHolder(position);
        if (player.isPlaying()) {
            player.pause();
            if (holder != null) holder.showPausedIcon(true);
        } else {
            player.play();
            if (holder != null) holder.showPausedIcon(false);
        }
    }

    /**
     * Comentarios en una hoja inferior que deja ver el Short por encima.
     */
    private void showComments(int position) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View panel = LayoutInflater.from(context).inflate(R.layout.view_comments_panel, null, false);
        panel.setVisibility(View.VISIBLE);
        panel.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (context.getResources().getDisplayMetrics().heightPixels * 0.65f)));
        dialog.setContentView(panel);
        panel.findViewById(R.id.comments_close_button).setOnClickListener(new DismissDialog(dialog));

        CommentsPanelController commentsController = new CommentsPanelController(context, panel);
        runningTasks.add(new CommentsTokenTask(items.get(position).item.videoId, commentsController).start());
        dialog.show();
    }

    private void share(int position) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, "https://www.youtube.com/shorts/" + items.get(position).item.videoId);
        Intent chooser = Intent.createChooser(shareIntent, context.getString(R.string.share_chooser_title));
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(chooser);
    }

    private void download(int position) {
        ShortItemState state = items.get(position);
        VideoDownloadScheduler.enqueue(context, state.item.videoId, state.getTitle());
        Toast.makeText(context, R.string.download_enqueued, Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- Tareas

    private class InitialFeedTask extends BackgroundTask<FeedPage> {
        @Override
        protected FeedPage runInBackground() throws Exception {
            return repository.loadShortsFeed();
        }

        @Override
        protected void onSucceeded(FeedPage page) {
            continuationToken = page.continuationToken;
            appendItems(page.items);
            host.onInitialLoadFinished(!items.isEmpty(), null);
            if (!items.isEmpty()) onPageShown(0);
        }

        @Override
        protected void onFailed(Exception error) {
            host.onInitialLoadFinished(false, error.getMessage());
        }
    }

    private class MoreShortsTask extends BackgroundTask<FeedPage> {
        private final String token;

        MoreShortsTask(String token) {
            this.token = token;
        }

        @Override
        protected FeedPage runInBackground() throws Exception {
            return repository.loadMoreShorts(token);
        }

        @Override
        protected void onSucceeded(FeedPage page) {
            loadingMore = false;
            continuationToken = page.continuationToken;
            appendItems(page.items);
        }

        @Override
        protected void onFailed(Exception error) {
            loadingMore = false;
            Log.w(TAG, "No se han podido cargar más Shorts", error);
        }
    }

    private class ExtractionTask extends BackgroundTask<StreamInfo> {
        private final int position;
        private final boolean forceYtDlp;

        ExtractionTask(int position, boolean forceYtDlp) {
            this.position = position;
            this.forceYtDlp = forceYtDlp;
        }

        /**
         * Primero la vía rápida (Innertube directo, ~300 ms); si YouTube no la permite para este Short,
         * se recurre a yt-dlp.
         */
        @Override
        protected StreamInfo runInBackground() throws Exception {
            String videoId = items.get(position).item.videoId;
            if (forceYtDlp) return streamExtractor.extract(videoId);
            try {
                return repository.resolveStreamFast(videoId);
            } catch (IOException fastPathError) {
                Log.i(TAG, "Vía rápida no disponible para " + videoId + ", se usa yt-dlp: " + fastPathError.getMessage());
                return streamExtractor.extract(videoId);
            }
        }

        @Override
        protected void onSucceeded(StreamInfo streamInfo) {
            ShortItemState state = items.get(position);
            state.extracting = false;
            state.streamInfo = streamInfo;
            refreshPage(position);
            if (position == currentPosition) {
                play(state);
            } else {
                registerPreload(position);
            }
        }

        @Override
        protected void onFailed(Exception error) {
            ShortItemState state = items.get(position);
            state.extracting = false;
            state.errorMessage = error.getMessage();
            refreshPage(position);
            // Si falla el primero, se cierra la pantalla de carga para que se vea el error y se pueda deslizar
            if (position == currentPosition) notifyFirstVideoReadyOnce();
        }
    }

    private class VotesTask extends BackgroundTask<VideoVotes> {
        private final int position;

        VotesTask(int position) {
            this.position = position;
        }

        @Override
        protected VideoVotes runInBackground() throws Exception {
            return new ReturnYouTubeDislikeClient().fetchVotes(items.get(position).item.videoId);
        }

        @Override
        protected void onSucceeded(VideoVotes votes) {
            items.get(position).votes = votes;
            refreshPage(position);
        }

        @Override
        protected void onFailed(Exception error) {
            Log.w(TAG, "Return YouTube Dislike no disponible", error);
        }
    }

    /**
     * El token de comentarios de un Short se obtiene de su página {@code next}.
     */
    private class CommentsTokenTask extends BackgroundTask<WatchPage> {
        private final String videoId;
        private final CommentsPanelController commentsController;

        CommentsTokenTask(String videoId, CommentsPanelController commentsController) {
            this.videoId = videoId;
            this.commentsController = commentsController;
        }

        @Override
        protected WatchPage runInBackground() throws Exception {
            return repository.loadWatchPage(videoId);
        }

        @Override
        protected void onSucceeded(WatchPage page) {
            commentsController.setCommentsSource(page.commentsContinuationToken);
            commentsController.onPanelOpened();
        }

        @Override
        protected void onFailed(Exception error) {
            commentsController.setCommentsSource(null);
            commentsController.onPanelOpened();
        }
    }

    // ---------------------------------------------------------------- Listeners

    /**
     * Indica al gestor de precarga cuánto descargar de cada Short según su distancia al actual:
     * los {@code preloadAhead} siguientes, sus primeros segundos; el anterior, solo preparado (volver es inmediato).
     */
    private class ShortsPreloadControl
            implements TargetPreloadStatusControl<Integer, DefaultPreloadManager.PreloadStatus> {
        @Override
        public DefaultPreloadManager.PreloadStatus getTargetPreloadStatus(Integer index) {
            int distance = index - currentPosition;
            if (distance >= 1 && distance <= preloadAhead) {
                return DefaultPreloadManager.PreloadStatus.specifiedRangeLoaded(PRELOAD_DURATION_MILLIS);
            }
            if (distance == -1) return DefaultPreloadManager.PreloadStatus.SOURCE_PREPARED;
            return null;
        }
    }

    private class PageChangeListener extends ViewPager2.OnPageChangeCallback {
        @Override
        public void onPageSelected(int position) {
            if (position != currentPosition) onPageShown(position);
        }
    }

    private class ShortPlaybackErrorListener implements Player.Listener {
        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            handleShortPlaybackError(error);
        }
    }

    private class FirstFrameListener implements Player.Listener {
        @Override
        public void onRenderedFirstFrame() {
            ShortsPageAdapter.ShortPageViewHolder holder = adapter.getBoundHolder(currentPosition);
            if (holder != null) holder.showVideoReady();
            notifyFirstVideoReadyOnce();
        }
    }

    private class AttachPlayerLater implements Runnable {
        private final int position;

        AttachPlayerLater(int position) {
            this.position = position;
        }

        @Override
        public void run() {
            if (position == currentPosition && adapter.getBoundHolder(position) != null) attachPlayerViewTo(position);
        }
    }

    private class PageActionsHandler implements ShortsPageAdapter.PageActions {
        @Override
        public void onPageTapped(int position) {
            togglePlayback(position);
        }

        @Override
        public void onCommentsClicked(int position) {
            showComments(position);
        }

        @Override
        public void onShareClicked(int position) {
            share(position);
        }

        @Override
        public void onDownloadClicked(int position) {
            download(position);
        }
    }

    private static class DismissDialog implements View.OnClickListener {
        private final BottomSheetDialog dialog;

        DismissDialog(BottomSheetDialog dialog) {
            this.dialog = dialog;
        }

        @Override
        public void onClick(View view) {
            dialog.dismiss();
        }
    }
}
