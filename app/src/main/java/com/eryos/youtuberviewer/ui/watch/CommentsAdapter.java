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
import java.util.List;

/**
 * Lista de comentarios con su número de "me gusta" y de respuestas, y pie de carga.
 */
public class CommentsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_COMMENT = 0;
    private static final int TYPE_LOADING_FOOTER = 1;

    private final List<CommentItem> comments = new ArrayList<>();
    private boolean showingFooter;

    public void clear() {
        comments.clear();
        showingFooter = false;
        notifyDataSetChanged();
    }

    public void append(List<CommentItem> newComments) {
        setLoadingFooterVisible(false);
        int start = comments.size();
        comments.addAll(newComments);
        notifyItemRangeInserted(start, newComments.size());
    }

    public void setLoadingFooterVisible(boolean visible) {
        if (visible == showingFooter) return;
        showingFooter = visible;
        if (visible) {
            notifyItemInserted(comments.size());
        } else {
            notifyItemRemoved(comments.size());
        }
    }

    public int getCommentCount() {
        return comments.size();
    }

    @Override
    public int getItemCount() {
        return comments.size() + (showingFooter ? 1 : 0);
    }

    @Override
    public int getItemViewType(int position) {
        return position < comments.size() ? TYPE_COMMENT : TYPE_LOADING_FOOTER;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_LOADING_FOOTER) {
            return new FooterViewHolder(inflater.inflate(R.layout.item_loading_footer, parent, false));
        }
        return new CommentViewHolder(inflater.inflate(R.layout.item_comment, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof CommentViewHolder) ((CommentViewHolder) holder).bind(comments.get(position));
    }

    static class CommentViewHolder extends RecyclerView.ViewHolder {
        private final ImageView avatar;
        private final TextView header;
        private final TextView text;
        private final TextView likes;
        private final TextView replies;

        CommentViewHolder(View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.comment_avatar);
            header = itemView.findViewById(R.id.comment_header);
            text = itemView.findViewById(R.id.comment_text);
            likes = itemView.findViewById(R.id.comment_likes);
            replies = itemView.findViewById(R.id.comment_replies);
        }

        void bind(CommentItem comment) {
            String headerText = comment.authorName == null ? "" : comment.authorName;
            if (comment.isCreator) headerText += " · " + itemView.getContext().getString(R.string.comments_creator_badge);
            if (comment.publishedText != null) headerText += " · " + comment.publishedText;
            header.setText(headerText);
            text.setText(comment.text);
            likes.setText(comment.likeCountText == null ? "0" : comment.likeCountText);

            if (comment.replyCountText != null && !"0".equals(comment.replyCountText)) {
                replies.setVisibility(View.VISIBLE);
                replies.setText(itemView.getContext().getString(R.string.comments_replies, comment.replyCountText));
            } else {
                replies.setVisibility(View.GONE);
            }
            Glide.with(avatar).load(comment.authorAvatarUrl).circleCrop().into(avatar);
        }
    }

    static class FooterViewHolder extends RecyclerView.ViewHolder {
        FooterViewHolder(View itemView) {
            super(itemView);
        }
    }
}
