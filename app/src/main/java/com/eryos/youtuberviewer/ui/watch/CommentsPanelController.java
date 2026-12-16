package com.eryos.youtuberviewer.ui.watch;

import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.YoutubeRepository;
import com.eryos.youtuberviewer.innertube.model.CommentItem;
import com.eryos.youtuberviewer.innertube.model.CommentsPage;
import com.eryos.youtuberviewer.session.YoutubeSession;
import com.eryos.youtuberviewer.ui.BackgroundTask;

import java.util.ArrayList;
import java.util.List;

/**
 * Carga y muestra los comentarios dentro de un panel {@code view_comments_panel}:
 * <ul>
 *     <li>La primera página al abrirlo por primera vez y las siguientes al llegar al final.</li>
 *     <li>Las respuestas de cada comentario al desplegarlo.</li>
 *     <li>Con la sesión iniciada, un campo para publicar comentarios.</li>
 * </ul>
 * Se usa tanto en la pantalla de vídeo como en los Shorts.
 */
public class CommentsPanelController {

    private static final int LOAD_MORE_THRESHOLD = 5;

    private final Context context;
    private final YoutubeRepository repository;
    private final CommentsAdapter adapter = new CommentsAdapter(new RepliesLoader());
    private final RecyclerView commentsList;
    private final View loadingIndicator;
    private final TextView messageView;
    private final TextView countView;
    private final View composer;
    private final EditText commentInput;
    private final View sendButton;
    private final List<BackgroundTask<?>> runningTasks = new ArrayList<>();

    private String firstPageToken;
    private String nextPageToken;
    private String createCommentParams;
    private boolean firstPageRequested;
    private BackgroundTask<CommentsPage> pageTask;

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
        this.composer = panel.findViewById(R.id.comment_composer);
        this.commentInput = panel.findViewById(R.id.comment_input);
        this.sendButton = panel.findViewById(R.id.comment_send_button);

        commentsList.setLayoutManager(new LinearLayoutManager(context));
        commentsList.setAdapter(adapter);
        commentsList.addOnScrollListener(new LoadMoreScrollListener());
        sendButton.setOnClickListener(new SendClickListener());
    }

    /**
     * Indica de dónde salen los comentarios del vídeo actual (se descarta lo cargado anteriormente).
     * @param commentsToken Token de la página de vídeo o null si los comentarios están desactivados
     */
    public void setCommentsSource(String commentsToken) {
        cancel();
        firstPageToken = commentsToken;
        nextPageToken = null;
        createCommentParams = null;
        firstPageRequested = false;
        adapter.clear();
        countView.setText(null);
        composer.setVisibility(View.GONE);
        commentInput.setText(null);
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
        pageTask = new CommentsPageTask(firstPageToken, true).start();
    }

    /** Cancela cualquier carga en curso (al destruir la pantalla). */
    public void cancel() {
        if (pageTask != null) pageTask.cancel();
        pageTask = null;
        for (BackgroundTask<?> task : runningTasks) task.cancel();
        runningTasks.clear();
    }

    private void loadNextPage() {
        if (pageTask != null || nextPageToken == null) return;
        adapter.setLoadingFooterVisible(true);
        pageTask = new CommentsPageTask(nextPageToken, false).start();
    }

    private void showMessage(String message) {
        loadingIndicator.setVisibility(View.GONE);
        messageView.setVisibility(View.VISIBLE);
        messageView.setText(message);
    }

    /**
     * El campo para comentar solo aparece si hay sesión y YouTube ha enviado el parámetro para publicar.
     */
    private void updateComposerVisibility() {
        boolean canComment = createCommentParams != null && YoutubeSession.isLoggedIn();
        composer.setVisibility(canComment ? View.VISIBLE : View.GONE);
    }

    private void postComment() {
        String text = commentInput.getText().toString().trim();
        if (text.isEmpty() || createCommentParams == null) return;
        sendButton.setEnabled(false);
        runningTasks.add(new PostCommentTask(createCommentParams, text).start());
    }

    private void hideKeyboard() {
        InputMethodManager inputMethodManager = context.getSystemService(InputMethodManager.class);
        if (inputMethodManager != null) inputMethodManager.hideSoftInputFromWindow(commentInput.getWindowToken(), 0);
        commentInput.clearFocus();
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
            pageTask = null;
            loadingIndicator.setVisibility(View.GONE);
            nextPageToken = page.continuationToken;
            if (page.totalCountText != null) countView.setText(page.totalCountText);
            if (page.createCommentParams != null) createCommentParams = page.createCommentParams;
            updateComposerVisibility();
            adapter.append(page.comments);
            if (firstPage && page.comments.isEmpty()) showMessage(context.getString(R.string.comments_disabled));
        }

        @Override
        protected void onFailed(Exception error) {
            pageTask = null;
            adapter.setLoadingFooterVisible(false);
            if (firstPage) {
                firstPageRequested = false;
                showMessage(context.getString(R.string.comments_error));
            }
        }
    }

    private class RepliesTask extends BackgroundTask<CommentsPage> {
        private final CommentItem parent;
        private final String token;

        RepliesTask(CommentItem parent, String token) {
            this.parent = parent;
            this.token = token;
        }

        @Override
        protected CommentsPage runInBackground() throws Exception {
            return repository.loadComments(token);
        }

        @Override
        protected void onSucceeded(CommentsPage page) {
            adapter.appendReplies(parent, page.comments, page.continuationToken);
        }

        @Override
        protected void onFailed(Exception error) {
            adapter.onRepliesFailed(parent);
            Toast.makeText(context, R.string.comments_error, Toast.LENGTH_SHORT).show();
        }
    }

    private class PostCommentTask extends BackgroundTask<Void> {
        private final String params;
        private final String text;

        PostCommentTask(String params, String text) {
            this.params = params;
            this.text = text;
        }

        @Override
        protected Void runInBackground() throws Exception {
            repository.postComment(params, text);
            return null;
        }

        @Override
        protected void onSucceeded(Void result) {
            sendButton.setEnabled(true);
            commentInput.setText(null);
            hideKeyboard();
            CommentItem posted = new CommentItem();
            posted.authorName = context.getString(R.string.comments_you);
            posted.publishedText = context.getString(R.string.comments_now);
            posted.text = text;
            adapter.prepend(posted);
            commentsList.scrollToPosition(0);
            messageView.setVisibility(View.GONE);
            Toast.makeText(context, R.string.comments_posted, Toast.LENGTH_SHORT).show();
        }

        @Override
        protected void onFailed(Exception error) {
            sendButton.setEnabled(true);
            Toast.makeText(context, context.getString(R.string.comments_post_failed, error.getMessage()),
                    Toast.LENGTH_LONG).show();
        }
    }

    private class RepliesLoader implements CommentsAdapter.RepliesActions {
        @Override
        public void onLoadReplies(CommentItem parent, String continuationToken) {
            runningTasks.add(new RepliesTask(parent, continuationToken).start());
        }
    }

    private class SendClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            postComment();
        }
    }

    private class LoadMoreScrollListener extends RecyclerView.OnScrollListener {
        @Override
        public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
            if (dy <= 0) return;
            LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
            if (layoutManager == null) return;
            if (layoutManager.findLastVisibleItemPosition() >= adapter.getItemCount() - LOAD_MORE_THRESHOLD) {
                loadNextPage();
            }
        }
    }
}
