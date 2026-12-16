package com.eryos.youtuberviewer.ui.watch;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.YoutubeRepository;
import com.eryos.youtuberviewer.innertube.model.CommentsPage;
import com.eryos.youtuberviewer.ui.BackgroundTask;

/**
 * Carga y muestra los comentarios dentro de un panel {@code view_comments_panel}:
 * la primera página al abrirlo por primera vez y las siguientes al llegar al final.
 * Se usa tanto en la pantalla de vídeo como en los Shorts.
 */
public class CommentsPanelController {

    private static final int LOAD_MORE_THRESHOLD = 5;

    private final Context context;
    private final YoutubeRepository repository;
    private final CommentsAdapter adapter = new CommentsAdapter();
    private final RecyclerView commentsList;
    private final View loadingIndicator;
    private final TextView messageView;
    private final TextView countView;

    private String firstPageToken;
    private String nextPageToken;
    private boolean firstPageRequested;
    private BackgroundTask<CommentsPage> runningTask;

    /**
     * @param context Contexto
     * @param panel Vista raíz inflada de {@code view_comments_panel}
     */
    public CommentsPanelController(Context context, View panel) {
        this.context = context;
        this.repository = YoutubeRepository.getInstance(context);
        this.commentsList = panel.findViewById(R.id.comments_list);
        this.loadingIndicator = panel.findViewById(R.id.comments_loading);
        this.messageView = panel.findViewById(R.id.comments_message);
        this.countView = panel.findViewById(R.id.comments_count);

        commentsList.setLayoutManager(new LinearLayoutManager(context));
        commentsList.setAdapter(adapter);
        commentsList.addOnScrollListener(new LoadMoreScrollListener());
    }

    /**
     * Indica de dónde salen los comentarios del vídeo actual (se descarta lo cargado anteriormente).
     * @param commentsToken Token de la página de vídeo o null si los comentarios están desactivados
     */
    public void setCommentsSource(String commentsToken) {
        cancel();
        firstPageToken = commentsToken;
        nextPageToken = null;
        firstPageRequested = false;
        adapter.clear();
        countView.setText(null);
        messageView.setVisibility(View.GONE);
        loadingIndicator.setVisibility(View.VISIBLE);
    }

    /**
     * Se llama al abrir el panel: carga la primera página si aún no se ha pedido.
     */
    public void onPanelOpened() {
        if (firstPageRequested) return;
        firstPageRequested = true;
        if (firstPageToken == null) {
            showMessage(context.getString(R.string.comments_disabled));
            return;
        }
        loadingIndicator.setVisibility(View.VISIBLE);
        runningTask = new CommentsPageTask(firstPageToken, true).start();
    }

    /** Cancela cualquier carga en curso (al destruir la pantalla). */
    public void cancel() {
        if (runningTask != null) runningTask.cancel();
        runningTask = null;
    }

    private void loadNextPage() {
        if (runningTask != null || nextPageToken == null) return;
        adapter.setLoadingFooterVisible(true);
        runningTask = new CommentsPageTask(nextPageToken, false).start();
    }

    private void showMessage(String message) {
        loadingIndicator.setVisibility(View.GONE);
        messageView.setVisibility(View.VISIBLE);
        messageView.setText(message);
    }

    private class CommentsPageTask extends BackgroundTask<CommentsPage> {
        private final String token;
        private final boolean firstPage;

        CommentsPageTask(String token, boolean firstPage) {
            this.token = token;
            this.firstPage = firstPage;
        }

        @Override
        protected CommentsPage runInBackground() throws Exception {
            return repository.loadComments(token);
        }

        @Override
        protected void onSucceeded(CommentsPage page) {
            runningTask = null;
            loadingIndicator.setVisibility(View.GONE);
            nextPageToken = page.continuationToken;
            if (page.totalCountText != null) countView.setText(page.totalCountText);
            adapter.append(page.comments);
            if (firstPage && page.comments.isEmpty()) showMessage(context.getString(R.string.comments_disabled));
        }

        @Override
        protected void onFailed(Exception error) {
            runningTask = null;
            adapter.setLoadingFooterVisible(false);
            if (firstPage) {
                firstPageRequested = false;
                showMessage(context.getString(R.string.comments_error));
            }
        }
    }

    private class LoadMoreScrollListener extends RecyclerView.OnScrollListener {
        @Override
        public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
            if (dy <= 0) return;
            LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
            if (layoutManager == null) return;
            if (layoutManager.findLastVisibleItemPosition() >= adapter.getCommentCount() - LOAD_MORE_THRESHOLD) {
                loadNextPage();
            }
        }
    }
}
