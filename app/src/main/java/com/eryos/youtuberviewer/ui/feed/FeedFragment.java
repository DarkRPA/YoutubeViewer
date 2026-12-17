package com.eryos.youtuberviewer.ui.feed;

import android.content.Context;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.YoutubeRepository;
import com.eryos.youtuberviewer.innertube.model.FeedPage;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.eryos.youtuberviewer.offline.ConnectivityStatus;
import com.eryos.youtuberviewer.offline.NetworkReturnWatcher;
import com.eryos.youtuberviewer.offline.OfflineFeedItems;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.ui.downloads.OfflinePlayerActivity;
import com.eryos.youtuberviewer.session.YoutubeSession;
import com.eryos.youtuberviewer.ui.BackgroundTask;
import com.eryos.youtuberviewer.ui.MainActivity;
import com.eryos.youtuberviewer.ui.ReloadableContent;
import com.eryos.youtuberviewer.ui.VideoNavigator;

import java.io.File;
import java.util.Collections;
import java.util.List;

/**
 * Lista de vídeos reutilizable para Inicio, Suscripciones y resultados de búsqueda.
 * <ul>
 *     <li>Deslizar hacia abajo estando arriba recarga (pull-to-refresh).</li>
 *     <li>Al acercarse al final se pide la página siguiente (scroll infinito).</li>
 *     <li>En pantallas anchas se muestra en cuadrícula de 2 o 3 columnas.</li>
 * </ul>
 */
public class FeedFragment extends Fragment implements ReloadableContent {

    private static final String ARGUMENT_FEED_TYPE = "feed_type";
    private static final String ARGUMENT_QUERY = "query";
    private static final int LOAD_MORE_THRESHOLD = 6;

    private FeedType feedType;
    private String query;
    private YoutubeRepository repository;

    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView feedList;
    private FeedAdapter adapter;
    private SkeletonPulse skeletonPulse;
    private View messagePanel;
    private ImageView messageIcon;
    private TextView messageTitle;
    private TextView messageBody;
    private Button messageAction;
    private View offlineBanner;
    private TextView offlineBannerText;
    private NetworkReturnWatcher networkReturnWatcher;
    private BackgroundTask<List<VideoItem>> offlineTask;

    private BackgroundTask<FeedPage> runningTask;
    private String continuationToken;
    private boolean loadingMore;
    private boolean contentLoaded;

    /**
     * @param feedType Origen del contenido
     * @param query Texto de búsqueda (solo para {@link FeedType#SEARCH})
     * @return Fragmento configurado
     */
    public static FeedFragment newInstance(FeedType feedType, String query) {
        Bundle arguments = new Bundle();
        arguments.putString(ARGUMENT_FEED_TYPE, feedType.name());
        arguments.putString(ARGUMENT_QUERY, query);
        FeedFragment fragment = new FeedFragment();
        fragment.setArguments(arguments);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        feedType = FeedType.valueOf(requireArguments().getString(ARGUMENT_FEED_TYPE));
        query = requireArguments().getString(ARGUMENT_QUERY);
        repository = YoutubeRepository.getInstance(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_feed, container, false);
        swipeRefresh = root.findViewById(R.id.feed_swipe_refresh);
        feedList = root.findViewById(R.id.feed_list);
        skeletonPulse = new SkeletonPulse(root.findViewById(R.id.feed_skeleton));
        messagePanel = root.findViewById(R.id.feed_message_panel);
        messageIcon = root.findViewById(R.id.feed_message_icon);
        messageTitle = root.findViewById(R.id.feed_message_title);
        messageBody = root.findViewById(R.id.feed_message_body);
        messageAction = root.findViewById(R.id.feed_message_action);
        offlineBanner = root.findViewById(R.id.feed_offline_banner);
        offlineBannerText = root.findViewById(R.id.feed_offline_banner_text);
        networkReturnWatcher = new NetworkReturnWatcher(requireContext(), new ConnectionRestoredListener());

        configureSwipeRefresh();
        configureList();
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadFirstPage(false);
    }

    @Override
    public void onDestroyView() {
        cancelRunningTask();
        networkReturnWatcher.stop();
        if (offlineTask != null) offlineTask.cancel();
        super.onDestroyView();
    }

    @Override
    public void reloadContent() {
        if (getView() == null) return;
        loadFirstPage(false);
    }

    @Override
    public void scrollToTop() {
        if (feedList != null) feedList.smoothScrollToPosition(0);
    }

    private void configureSwipeRefresh() {
        swipeRefresh.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.purple_primary),
                ContextCompat.getColor(requireContext(), R.color.purple_secondary),
                ContextCompat.getColor(requireContext(), R.color.pink_accent));
        swipeRefresh.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(requireContext(), R.color.app_surface_variant));
        swipeRefresh.setOnRefreshListener(new PullToRefreshListener());
    }

    private void configureList() {
        adapter = new FeedAdapter(new FeedVideoClickListener());
        GridLayoutManager layoutManager = new GridLayoutManager(requireContext(), calculateColumnCount());
        layoutManager.setSpanSizeLookup(new FullWidthSpanLookup(layoutManager));
        feedList.setLayoutManager(layoutManager);
        feedList.setAdapter(adapter);
        feedList.addOnScrollListener(new InfiniteScrollListener());
    }

    /**
     * Una columna en móvil vertical, dos en horizontal/tablet pequeña y tres en tablets grandes.
     */
    private int calculateColumnCount() {
        Configuration configuration = getResources().getConfiguration();
        if (configuration.screenWidthDp >= 1000) return 3;
        if (configuration.screenWidthDp >= 600) return 2;
        return 1;
    }

    /**
     * Carga (o recarga) la primera página.
     * @param fromPullToRefresh true si la ha iniciado el gesto de deslizar: no se muestra el esqueleto
     */
    private void loadFirstPage(boolean fromPullToRefresh) {
        cancelRunningTask();
        loadingMore = false;
        continuationToken = null;
        messagePanel.setVisibility(View.GONE);

        // Sin conexión no se intenta cargar de YouTube: se muestran los vídeos guardados (o se explica por qué no)
        if (!ConnectivityStatus.isOnline(requireContext())) {
            showOfflineContent();
            return;
        }
        hideOfflineBanner();
        networkReturnWatcher.stop();

        if (requiresLogin() && !YoutubeSession.isLoggedIn()) {
            swipeRefresh.setRefreshing(false);
            skeletonPulse.stop();
            adapter.replaceAll(Collections.<VideoItem>emptyList());
            showLoginMessage();
            return;
        }

        if (!fromPullToRefresh && !contentLoaded) skeletonPulse.start();
        runningTask = new FirstPageTask(fromPullToRefresh || contentLoaded).start();
    }

    private void loadNextPage() {
        if (loadingMore || continuationToken == null || runningTask != null) return;
        loadingMore = true;
        adapter.setLoadingFooterVisible(true);
        runningTask = new NextPageTask(continuationToken).start();
    }

    private void recordShownIfHome(List<VideoItem> items) {
        if (feedType == FeedType.HOME) repository.recordHomeItemsShown(items);
    }

    private boolean requiresLogin() {
        return feedType == FeedType.HOME || feedType == FeedType.SUBSCRIPTIONS;
    }

    private void showFirstPage(FeedPage page) {
        swipeRefresh.setRefreshing(false);
        skeletonPulse.stop();
        contentLoaded = true;
        continuationToken = page.continuationToken;
        adapter.replaceAll(page.items);
        recordShownIfHome(page.items);
        feedList.scheduleLayoutAnimation();
        feedList.scrollToPosition(0);

        if (page.items.isEmpty()) {
            int bodyText = feedType == FeedType.SEARCH ? R.string.feed_empty_search_body : R.string.feed_empty_home_body;
            showMessage(R.drawable.ic_search, getString(R.string.feed_empty_title), getString(bodyText),
                    getString(R.string.feed_retry), new RetryClickListener());
        }
    }

    private void showLoadError(Exception error) {
        // La conexión puede caerse durante la carga
        if (!ConnectivityStatus.isOnline(requireContext())) {
            showOfflineContent();
            return;
        }
        swipeRefresh.setRefreshing(false);
        skeletonPulse.stop();
        if (contentLoaded && adapter.getItemCount() > 0) return;
        showMessage(R.drawable.ic_info, getString(R.string.feed_error_title), String.valueOf(error.getMessage()),
                getString(R.string.feed_retry), new RetryClickListener());
    }

    // ---------------------------------------------------------------- Modo sin conexión

    /**
     * Sin conexión: con el modo sin conexión activado y en Inicio o Suscripciones se muestran los vídeos guardados;
     * en otro caso, un aviso. En ambos casos se vuelve a cargar solo en cuanto regrese la conexión.
     */
    private void showOfflineContent() {
        networkReturnWatcher.start();
        boolean offlineFeedAvailable = feedType != FeedType.SEARCH && new AppPreferences(requireContext()).isOfflineModeEnabled();
        if (!offlineFeedAvailable) {
            showOfflineMessage(getString(R.string.offline_disabled_body));
            return;
        }
        if (offlineTask != null) offlineTask.cancel();
        offlineTask = new OfflineFeedTask().start();
    }

    private void showOfflineVideos(List<VideoItem> items) {
        if (items.isEmpty()) {
            showOfflineMessage(getString(R.string.offline_empty_body));
            return;
        }
        swipeRefresh.setRefreshing(false);
        skeletonPulse.stop();
        messagePanel.setVisibility(View.GONE);
        contentLoaded = true;
        continuationToken = null;
        adapter.setLoadingFooterVisible(false);
        adapter.replaceAll(items);
        feedList.scheduleLayoutAnimation();
        feedList.scrollToPosition(0);
        offlineBannerText.setText(getString(R.string.offline_banner, items.size()));
        offlineBanner.setVisibility(View.VISIBLE);
    }

    private void showOfflineMessage(String body) {
        swipeRefresh.setRefreshing(false);
        skeletonPulse.stop();
        hideOfflineBanner();
        adapter.replaceAll(Collections.<VideoItem>emptyList());
        contentLoaded = false;
        showMessage(R.drawable.ic_info, getString(R.string.offline_empty_title), body,
                getString(R.string.feed_retry), new RetryClickListener());
    }

    private void hideOfflineBanner() {
        offlineBanner.setVisibility(View.GONE);
    }

    private void openOfflineVideo(VideoItem video) {
        Uri videoUri = Uri.fromFile(new File(video.localVideoPath));
        startActivity(OfflinePlayerActivity.createIntent(requireContext(), videoUri, video.title));
    }

    private void showLoginMessage() {
        showMessage(R.drawable.ic_account, getString(R.string.feed_login_title), getString(R.string.feed_login_body),
                getString(R.string.feed_login_action), new LoginClickListener());
    }

    private void showMessage(int iconResource, String title, String body, String actionText, View.OnClickListener action) {
        messageIcon.setImageResource(iconResource);
        messageIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.purple_primary));
        messageTitle.setText(title);
        messageBody.setText(body);
        messageAction.setText(actionText);
        messageAction.setOnClickListener(action);
        messagePanel.setAlpha(0f);
        messagePanel.setVisibility(View.VISIBLE);
        messagePanel.animate().alpha(1f).setDuration(250).start();
    }

    private void cancelRunningTask() {
        if (runningTask != null) runningTask.cancel();
        runningTask = null;
    }

    private class FirstPageTask extends BackgroundTask<FeedPage> {
        private final boolean wantsFreshRecommendations;

        FirstPageTask(boolean wantsFreshRecommendations) {
            this.wantsFreshRecommendations = wantsFreshRecommendations;
        }

        @Override
        protected FeedPage runInBackground() throws Exception {
            // Al recargar el Inicio se piden recomendaciones distintas de las ya mostradas
            if (wantsFreshRecommendations && feedType == FeedType.HOME) return repository.loadFreshHomeFeed();
            return repository.loadFeed(feedType, query);
        }

        @Override
        protected void onSucceeded(FeedPage page) {
            runningTask = null;
            showFirstPage(page);
        }

        @Override
        protected void onFailed(Exception error) {
            runningTask = null;
            showLoadError(error);
        }
    }

    /** Lee los vídeos guardados (acceso a disco) fuera del hilo principal. */
    private class OfflineFeedTask extends BackgroundTask<List<VideoItem>> {
        private final Context applicationContext = requireContext().getApplicationContext();

        @Override
        protected List<VideoItem> runInBackground() {
            return OfflineFeedItems.load(applicationContext);
        }

        @Override
        protected void onSucceeded(List<VideoItem> items) {
            offlineTask = null;
            if (getView() == null) return;
            showOfflineVideos(items);
        }

        @Override
        protected void onFailed(Exception error) {
            offlineTask = null;
            if (getView() == null) return;
            showOfflineMessage(getString(R.string.offline_empty_body));
        }
    }

    /** Ha vuelto la conexión: se sale del modo sin conexión cargando el feed normal. */
    private class ConnectionRestoredListener implements NetworkReturnWatcher.Listener {
        @Override
        public void onConnectionRestored() {
            if (getView() == null) return;
            hideOfflineBanner();
            loadFirstPage(false);
        }
    }

    private class NextPageTask extends BackgroundTask<FeedPage> {
        private final String token;

        NextPageTask(String token) {
            this.token = token;
        }

        @Override
        protected FeedPage runInBackground() throws Exception {
            return repository.loadMoreFeed(feedType, token);
        }

        @Override
        protected void onSucceeded(FeedPage page) {
            runningTask = null;
            loadingMore = false;
            continuationToken = page.continuationToken;
            adapter.append(page.items);
            recordShownIfHome(page.items);
        }

        @Override
        protected void onFailed(Exception error) {
            runningTask = null;
            loadingMore = false;
            adapter.setLoadingFooterVisible(false);
        }
    }

    private class PullToRefreshListener implements SwipeRefreshLayout.OnRefreshListener {
        @Override
        public void onRefresh() {
            loadFirstPage(true);
        }
    }

    /**
     * Pide la página siguiente cuando quedan pocas filas por ver.
     */
    private class InfiniteScrollListener extends RecyclerView.OnScrollListener {
        @Override
        public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
            if (dy <= 0) return;
            GridLayoutManager layoutManager = (GridLayoutManager) recyclerView.getLayoutManager();
            if (layoutManager == null) return;
            int lastVisible = layoutManager.findLastVisibleItemPosition();
            if (lastVisible >= adapter.getItemCount() - LOAD_MORE_THRESHOLD) loadNextPage();
        }
    }

    /**
     * Las estanterías de Shorts y el pie de carga ocupan todas las columnas.
     */
    private class FullWidthSpanLookup extends GridLayoutManager.SpanSizeLookup {
        private final GridLayoutManager layoutManager;

        FullWidthSpanLookup(GridLayoutManager layoutManager) {
            this.layoutManager = layoutManager;
        }

        @Override
        public int getSpanSize(int position) {
            return adapter.isFullWidthRow(position) ? layoutManager.getSpanCount() : 1;
        }
    }

    private class FeedVideoClickListener implements VideoClickListener {
        @Override
        public void onVideoClicked(VideoItem video) {
            if (video.localVideoPath != null) {
                openOfflineVideo(video);
                return;
            }
            VideoNavigator.openVideo(requireContext(), video.videoId, video.title);
        }

        @Override
        public void onShortClicked(VideoItem shortItem, List<VideoItem> shelf) {
            VideoNavigator.openShorts(requireContext(), shortItem, shelf);
        }
    }

    private class RetryClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            loadFirstPage(false);
        }
    }

    private class LoginClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).startLogin();
        }
    }
}
