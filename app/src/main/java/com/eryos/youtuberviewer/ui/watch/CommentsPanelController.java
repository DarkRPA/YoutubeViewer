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
 *     <li>Con la sesión iniciada, un campo para publicar comentarios o responder a uno concreto.</li>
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
    private final View replyBanner;
    private final TextView replyTargetView;
    private final List<BackgroundTask<?>> runningTasks = new ArrayList<>();

    private String firstPageToken;
    private String nextPageToken;
    private String createCommentParams;
    private boolean firstPageRequested;
    private BackgroundTask<CommentsPage> pageTask;
    /** Hilo donde se mostrará la respuesta que se está escribiendo, o null si se escribe un comentario. */
    private CommentItem replyThreadParent;
    /** Comentario al que se responde, o null si se escribe un comentario. */
    private CommentItem replyTarget;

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
        this.replyBanner = panel.findViewById(R.id.comment_reply_banner);
        this.replyTargetView = panel.findViewById(R.id.comment_reply_target);

        commentsList.setLayoutManager(new LinearLayoutManager(context));
        commentsList.setAdapter(adapter);
        commentsList.addOnScrollListener(new LoadMoreScrollListener());
        sendButton.setOnClickListener(new SendClickListener());
        panel.findViewById(R.id.comment_reply_cancel).setOnClickListener(new CancelReplyClickListener());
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
        exitReplyMode();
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
        boolean loggedIn = YoutubeSession.isLoggedIn();
        boolean canComment = createCommentParams != null && loggedIn;
        composer.setVisibility(canComment || replyTarget != null ? View.VISIBLE : View.GONE);
        adapter.setRepliesAllowed(loggedIn);
    }

    /**
     * Envía lo escrito: como respuesta si hay un comentario seleccionado o como comentario nuevo si no.
     */
    private void sendInput() {
        String text = commentInput.getText().toString().trim();
        if (text.isEmpty()) return;
        if (replyTarget != null) {
            sendButton.setEnabled(false);
            runningTasks.add(new PostReplyTask(replyThreadParent, replyTarget.createReplyParams, text).start());
        } else if (createCommentParams != null) {
            sendButton.setEnabled(false);
            runningTasks.add(new PostCommentTask(createCommentParams, text).start());
        }
    }

    /**
     * Prepara el campo de texto para responder a un comentario: muestra a quién se responde y abre el teclado.
     */
    private void enterReplyMode(CommentItem threadParent, CommentItem target) {
        replyThreadParent = threadParent;
        replyTarget = target;
        String author = target.authorName == null ? "" : target.authorName;
        replyTargetView.setText(context.getString(R.string.comments_replying_to, author));
        replyBanner.setVisibility(View.VISIBLE);
        composer.setVisibility(View.VISIBLE);
        commentInput.setHint(R.string.comments_reply_hint);
        commentInput.requestFocus();
        InputMethodManager inputMethodManager = context.getSystemService(InputMethodManager.class);
        if (inputMethodManager != null) inputMethodManager.showSoftInput(commentInput, InputMethodManager.SHOW_IMPLICIT);
    }

    /** Vuelve a escribir comentarios nuevos (oculta la barra "Respondiendo a…"). */
    private void exitReplyMode() {
        replyThreadParent = null;
        replyTarget = null;
        replyBanner.setVisibility(View.GONE);
        commentInput.setHint(R.string.comments_add_hint);
    }

    /** Comentario de "Tú" que se muestra al publicar, sin esperar a recargar la lista. */
    private CommentItem createOwnComment(String text, boolean isReply) {
        CommentItem posted = new CommentItem();
        posted.authorName = context.getString(R.string.comments_you);
        posted.publishedText = context.getString(R.string.comments_now);
        posted.text = text;
        posted.isReply = isReply;
        return posted;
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
            adapter.prepend(createOwnComment(text, false));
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

    private class PostReplyTask extends BackgroundTask<Void> {
        private final CommentItem threadParent;
        private final String params;
        private final String text;

        PostReplyTask(CommentItem threadParent, String params, String text) {
            this.threadParent = threadParent;
            this.params = params;
            this.text = text;
        }

        @Override
        protected Void runInBackground() throws Exception {
            repository.postReply(params, text);
            return null;
        }

        @Override
        protected void onSucceeded(Void result) {
            sendButton.setEnabled(true);
            commentInput.setText(null);
            hideKeyboard();
            exitReplyMode();
            updateComposerVisibility();
            CommentItem posted = createOwnComment(text, true);
            adapter.insertReply(threadParent, posted);
            int position = adapter.positionOf(posted);
            if (position >= 0) commentsList.scrollToPosition(position);
            Toast.makeText(context, R.string.comments_reply_posted, Toast.LENGTH_SHORT).show();
        }

        @Override
        protected void onFailed(Exception error) {
            // El texto se conserva para poder reintentar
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

        @Override
        public void onReplyRequested(CommentItem threadParent, CommentItem target) {
            enterReplyMode(threadParent, target);
        }
    }

    private class SendClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            sendInput();
        }
    }

    private class CancelReplyClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            exitReplyMode();
            updateComposerVisibility();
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
