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
    }

    /** Estado del hilo de respuestas de un comentario. */
    private static class ThreadState {
        boolean expanded;
        boolean loading;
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
        thread.expanded = !thread.expanded;
        if (thread.expanded && thread.replies.isEmpty()) {
            thread.loading = true;
            repliesActions.onLoadReplies(parent, parent.repliesContinuationToken);
        }
        rebuildRows();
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
        if (thread.replies.isEmpty()) thread.expanded = false;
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
        if (holder instanceof CommentViewHolder) ((CommentViewHolder) holder).bind(row.comment, row.parent != null);
        if (holder instanceof MoreRepliesViewHolder) ((MoreRepliesViewHolder) holder).bind(row.parent);
    }

    class CommentViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        private final ImageView avatar;
        private final TextView header;
        private final TextView text;
        private final TextView likes;
        private final TextView replies;
        private final int basePaddingStart;
        private CommentItem bound;

        CommentViewHolder(View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.comment_avatar);
            header = itemView.findViewById(R.id.comment_header);
            text = itemView.findViewById(R.id.comment_text);
            likes = itemView.findViewById(R.id.comment_likes);
            replies = itemView.findViewById(R.id.comment_replies);
            basePaddingStart = itemView.getPaddingStart();
            replies.setOnClickListener(this);
        }

        void bind(CommentItem comment, boolean shownAsReply) {
            bound = comment;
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
            boolean hasReplies = !shownAsReply && comment.repliesContinuationToken != null
                    && comment.replyCountText != null && !"0".equals(comment.replyCountText);
            if (!hasReplies) {
                replies.setVisibility(View.GONE);
                return;
            }
            replies.setVisibility(View.VISIBLE);
            ThreadState thread = threads.get(comment);
            if (thread != null && thread.loading) {
                replies.setText(R.string.comments_loading_replies);
            } else if (thread != null && thread.expanded) {
                replies.setText(R.string.comments_hide_replies);
            } else {
                replies.setText(itemView.getContext().getString(R.string.comments_show_replies, comment.replyCountText));
            }
        }

        @Override
        public void onClick(View view) {
            if (bound != null) toggleReplies(bound);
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
