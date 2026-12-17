package com.eryos.youtuberviewer.ui.watch;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.model.CommentItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lista de comentarios con sus hilos de respuestas desplegables:
 * cada comentario con respuestas muestra "▾ N respuestas"; al tocarlo se cargan y se muestran sangradas
 * debajo, con "Mostrar más respuestas" si hay más páginas.
 */
public class CommentsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_COMMENT = 0;
    private static final int TYPE_MORE_REPLIES = 1;
    private static final int TYPE_LOADING_FOOTER = 2;

    /** Peticiones de respuestas que gestiona el controlador del panel. */
    public interface RepliesActions {
        /** Cargar (primera vez) o continuar las respuestas de un comentario. */
        void onLoadReplies(CommentItem parent, String continuationToken);

        /**
         * El usuario quiere responder a un comentario.
         * @param threadParent Comentario de primer nivel del hilo (donde se mostrará la respuesta)
         * @param target Comentario al que se responde (el propio hilo o una de sus respuestas)
         */
        void onReplyRequested(CommentItem threadParent, CommentItem target);
    }

    /** Estado del hilo de respuestas de un comentario. */
    private static class ThreadState {
        boolean expanded;
        boolean loading;
        /** true cuando ya se han pedido a YouTube las respuestas del hilo. */
        boolean repliesRequested;
        /** Respuestas publicadas por el usuario en esta sesión (se muestran las primeras). */
        final List<CommentItem> postedReplies = new ArrayList<>();
        final List<CommentItem> replies = new ArrayList<>();
        String nextToken;
    }

    /** Fila visible. */
    private static class Row {
        final int type;
        final CommentItem comment;
        final CommentItem parent;

        Row(int type, CommentItem comment, CommentItem parent) {
            this.type = type;
            this.comment = comment;
            this.parent = parent;
        }
    }

    private final RepliesActions repliesActions;
    private final List<CommentItem> comments = new ArrayList<>();
    private final Map<CommentItem, ThreadState> threads = new HashMap<>();
    private final List<Row> rows = new ArrayList<>();
    private boolean showingFooter;
    private boolean repliesAllowed;

    public CommentsAdapter(RepliesActions repliesActions) {
        this.repliesActions = repliesActions;
    }

    public void clear() {
        comments.clear();
        threads.clear();
        showingFooter = false;
        rebuildRows();
    }

    public void append(List<CommentItem> newComments) {
        showingFooter = false;
        comments.addAll(newComments);
        rebuildRows();
    }

    /** Añade arriba un comentario recién publicado por el usuario. */
    public void prepend(CommentItem comment) {
        comments.add(0, comment);
        rebuildRows();
    }

    /**
     * Activa el botón "Responder" en los comentarios que lo permiten (solo con la sesión iniciada).
     */
    public void setRepliesAllowed(boolean allowed) {
        if (allowed == repliesAllowed) return;
        repliesAllowed = allowed;
        rebuildRows();
    }

    /**
     * Muestra una respuesta recién publicada por el usuario al principio del hilo, desplegándolo.
     * @param threadParent Comentario de primer nivel del hilo
     * @param reply Respuesta publicada
     */
    public void insertReply(CommentItem threadParent, CommentItem reply) {
        ThreadState thread = threadOf(threadParent);
        thread.postedReplies.add(reply);
        expandThread(threadParent, thread);
        rebuildRows();
    }

    /** @return Posición en la lista de la fila de ese comentario o -1 si no está visible */
    public int positionOf(CommentItem comment) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).comment == comment) return i;
        }
        return -1;
    }

    public void setLoadingFooterVisible(boolean visible) {
        if (visible == showingFooter) return;
        showingFooter = visible;
        rebuildRows();
    }

    public int getCommentCount() {
        return comments.size();
    }

    /**
     * Despliega o pliega las respuestas de un comentario (las pide la primera vez).
     */
    void toggleReplies(CommentItem parent) {
        ThreadState thread = threadOf(parent);
        if (thread.loading) return;
        if (thread.expanded) {
            thread.expanded = false;
        } else {
            expandThread(parent, thread);
        }
        rebuildRows();
    }

    /**
     * Despliega un hilo y, si aún no se han pedido, solicita sus respuestas a YouTube.
     */
    private void expandThread(CommentItem parent, ThreadState thread) {
        thread.expanded = true;
        if (!thread.repliesRequested && parent.repliesContinuationToken != null) {
            thread.repliesRequested = true;
            thread.loading = true;
            repliesActions.onLoadReplies(parent, parent.repliesContinuationToken);
        }
    }

    /** Añade una página de respuestas al hilo de un comentario. */
    public void appendReplies(CommentItem parent, List<CommentItem> replies, String nextToken) {
        ThreadState thread = threadOf(parent);
        thread.loading = false;
        thread.replies.addAll(replies);
        thread.nextToken = nextToken;
        rebuildRows();
    }

    /** La carga de respuestas ha fallado: se pliega el hilo para poder reintentar. */
    public void onRepliesFailed(CommentItem parent) {
        ThreadState thread = threadOf(parent);
        thread.loading = false;
        if (thread.replies.isEmpty()) {
            // Se permite reintentar al volver a desplegarlo
            thread.repliesRequested = false;
            if (thread.postedReplies.isEmpty()) thread.expanded = false;
        }
        rebuildRows();
    }

    private ThreadState threadOf(CommentItem parent) {
        ThreadState thread = threads.get(parent);
        if (thread == null) {
            thread = new ThreadState();
            threads.put(parent, thread);
        }
        return thread;
    }

    private void rebuildRows() {
        rows.clear();
        for (CommentItem comment : comments) {
            rows.add(new Row(TYPE_COMMENT, comment, null));
            ThreadState thread = threads.get(comment);
            if (thread == null || !thread.expanded) continue;
            for (CommentItem reply : thread.postedReplies) rows.add(new Row(TYPE_COMMENT, reply, comment));
            for (CommentItem reply : thread.replies) rows.add(new Row(TYPE_COMMENT, reply, comment));
            if (thread.nextToken != null && !thread.loading) rows.add(new Row(TYPE_MORE_REPLIES, null, comment));
        }
        if (showingFooter) rows.add(new Row(TYPE_LOADING_FOOTER, null, null));
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_LOADING_FOOTER) {
            return new FooterViewHolder(inflater.inflate(R.layout.item_loading_footer, parent, false));
        }
        if (viewType == TYPE_MORE_REPLIES) {
            return new MoreRepliesViewHolder(inflater.inflate(R.layout.item_comment_more_replies, parent, false));
        }
        return new CommentViewHolder(inflater.inflate(R.layout.item_comment, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (holder instanceof CommentViewHolder) ((CommentViewHolder) holder).bind(row.comment, row.parent);
        if (holder instanceof MoreRepliesViewHolder) ((MoreRepliesViewHolder) holder).bind(row.parent);
    }

    class CommentViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        private final ImageView avatar;
        private final TextView header;
        private final TextView text;
        private final TextView likes;
        private final TextView replies;
        private final TextView replyButton;
        private final int basePaddingStart;
        private CommentItem bound;
        /** Comentario de primer nivel del hilo (el propio comentario si no es una respuesta). */
        private CommentItem boundThreadParent;

        CommentViewHolder(View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.comment_avatar);
            header = itemView.findViewById(R.id.comment_header);
            text = itemView.findViewById(R.id.comment_text);
            likes = itemView.findViewById(R.id.comment_likes);
            replies = itemView.findViewById(R.id.comment_replies);
            basePaddingStart = itemView.getPaddingStart();
            replyButton = itemView.findViewById(R.id.comment_reply_button);
            replies.setOnClickListener(this);
            replyButton.setOnClickListener(this);
        }

        /**
         * @param comment Comentario a mostrar
         * @param threadParent Comentario del hilo si se muestra como respuesta, o null si es de primer nivel
         */
        void bind(CommentItem comment, CommentItem threadParent) {
            bound = comment;
            boolean shownAsReply = threadParent != null;
            boundThreadParent = shownAsReply ? threadParent : comment;
            boolean canReply = repliesAllowed && comment.createReplyParams != null;
            replyButton.setVisibility(canReply ? View.VISIBLE : View.GONE);
            // Las respuestas se sangran para que se vea a qué comentario pertenecen
            int indent = shownAsReply ? Math.round(44 * itemView.getResources().getDisplayMetrics().density) : 0;
            itemView.setPaddingRelative(basePaddingStart + indent, itemView.getPaddingTop(),
                    itemView.getPaddingEnd(), itemView.getPaddingBottom());

            String headerText = comment.authorName == null ? "" : comment.authorName;
            if (comment.isCreator) headerText += " · " + itemView.getContext().getString(R.string.comments_creator_badge);
            if (comment.publishedText != null) headerText += " · " + comment.publishedText;
            header.setText(headerText);
            text.setText(comment.text);
            likes.setText(comment.likeCountText == null ? "0" : comment.likeCountText);
            bindRepliesToggle(comment, shownAsReply);
            if (comment.authorAvatarUrl != null) {
                Glide.with(avatar).load(comment.authorAvatarUrl).circleCrop().into(avatar);
            } else {
                avatar.setImageResource(R.drawable.ic_account);
            }
        }

        private void bindRepliesToggle(CommentItem comment, boolean shownAsReply) {
            ThreadState thread = threads.get(comment);
            boolean hasServerReplies = comment.repliesContinuationToken != null
                    && comment.replyCountText != null && !"0".equals(comment.replyCountText);
            boolean hasPostedReplies = thread != null && !thread.postedReplies.isEmpty();
            if (shownAsReply || (!hasServerReplies && !hasPostedReplies)) {
                replies.setVisibility(View.GONE);
                return;
            }
            replies.setVisibility(View.VISIBLE);
            if (thread != null && thread.loading) {
                replies.setText(R.string.comments_loading_replies);
            } else if (thread != null && thread.expanded) {
                replies.setText(R.string.comments_hide_replies);
            } else {
                String count = hasServerReplies ? comment.replyCountText : String.valueOf(thread.postedReplies.size());
                replies.setText(itemView.getContext().getString(R.string.comments_show_replies, count));
            }
        }

        @Override
        public void onClick(View view) {
            if (bound == null) return;
            if (view == replyButton) {
                repliesActions.onReplyRequested(boundThreadParent, bound);
            } else {
                toggleReplies(bound);
            }
        }
    }

    class MoreRepliesViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        private CommentItem parent;

        MoreRepliesViewHolder(View itemView) {
            super(itemView);
            itemView.setOnClickListener(this);
        }

        void bind(CommentItem threadParent) {
            parent = threadParent;
        }

        @Override
        public void onClick(View view) {
            ThreadState thread = threads.get(parent);
            if (thread == null || thread.loading || thread.nextToken == null) return;
            thread.loading = true;
            String token = thread.nextToken;
            rebuildRows();
            repliesActions.onLoadReplies(parent, token);
        }
    }

    static class FooterViewHolder extends RecyclerView.ViewHolder {
        FooterViewHolder(View itemView) {
            super(itemView);
        }
    }
}
