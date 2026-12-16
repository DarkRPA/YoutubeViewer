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
import com.eryos.youtuberviewer.innertube.model.WatchPage;
import com.eryos.youtuberviewer.ryd.VideoVotes;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Cabecera de la página del vídeo (una sola fila encima de los relacionados): título, estadísticas,
 * barra de "me gusta"/"no me gusta", canal, acciones y descripción desplegable.
 */
public class WatchHeaderAdapter extends RecyclerView.Adapter<WatchHeaderAdapter.HeaderViewHolder> {

    private static final int COLLAPSED_DESCRIPTION_LINES = 3;

    /** Acciones de los botones de la cabecera. */
    public interface HeaderActions {
        void onCommentsClicked();

        void onDownloadClicked();

        void onShareClicked();
    }

    private final HeaderActions actions;
    private String knownTitle;
    private WatchPage watchPage;
    private VideoVotes votes;
    private boolean descriptionExpanded;

    public WatchHeaderAdapter(HeaderActions actions, String knownTitle) {
        this.actions = actions;
        this.knownTitle = knownTitle;
    }

    public void setWatchPage(WatchPage page) {
        this.watchPage = page;
        if (page.title != null) knownTitle = page.title;
        notifyItemChanged(0);
    }

    public void setTitle(String title) {
        if (watchPage != null || title == null) return;
        knownTitle = title;
        notifyItemChanged(0);
    }

    public void setVotes(VideoVotes newVotes) {
        this.votes = newVotes;
        notifyItemChanged(0);
    }

    @Override
    public int getItemCount() {
        return 1;
    }

    @NonNull
    @Override
    public HeaderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View header = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_watch_header, parent, false);
        return new HeaderViewHolder(header);
    }

    @Override
    public void onBindViewHolder(@NonNull HeaderViewHolder holder, int position) {
        holder.bind();
    }

    class HeaderViewHolder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final TextView stats;
        private final TextView likes;
        private final TextView dislikes;
        private final LinearProgressIndicator ratio;
        private final ImageView channelAvatar;
        private final TextView channelName;
        private final TextView channelSubscribers;
        private final TextView description;

        HeaderViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.watch_title);
            stats = itemView.findViewById(R.id.watch_stats);
            likes = itemView.findViewById(R.id.vote_likes);
            dislikes = itemView.findViewById(R.id.vote_dislikes);
            ratio = itemView.findViewById(R.id.vote_ratio);
            channelAvatar = itemView.findViewById(R.id.watch_channel_avatar);
            channelName = itemView.findViewById(R.id.watch_channel_name);
            channelSubscribers = itemView.findViewById(R.id.watch_channel_subscribers);
            description = itemView.findViewById(R.id.watch_description);

            itemView.findViewById(R.id.action_comments).setOnClickListener(new ActionClickListener(ActionClickListener.COMMENTS));
            itemView.findViewById(R.id.action_download).setOnClickListener(new ActionClickListener(ActionClickListener.DOWNLOAD));
            itemView.findViewById(R.id.action_share).setOnClickListener(new ActionClickListener(ActionClickListener.SHARE));
            description.setOnClickListener(new DescriptionToggleListener());
        }

        void bind() {
            title.setText(knownTitle);
            bindVotes();
            if (watchPage == null) {
                stats.setText(null);
                description.setVisibility(View.GONE);
                return;
            }
            stats.setText(joinWithDot(watchPage.viewCountText, watchPage.publishedText));
            channelName.setText(watchPage.channelName);
            channelSubscribers.setText(watchPage.subscriberCountText);
            if (watchPage.channelAvatarUrl != null) {
                Glide.with(channelAvatar).load(watchPage.channelAvatarUrl).circleCrop().into(channelAvatar);
            }
            boolean hasDescription = watchPage.description != null && !watchPage.description.trim().isEmpty();
            description.setVisibility(hasDescription ? View.VISIBLE : View.GONE);
            description.setText(watchPage.description);
            description.setMaxLines(descriptionExpanded ? Integer.MAX_VALUE : COLLAPSED_DESCRIPTION_LINES);
        }

        /**
         * Me gusta y no me gusta de Return YouTube Dislike; la barra se anima hasta la proporción.
         * Si RYD no responde, se muestran al menos los "me gusta" que da YouTube (sin barra ni dislikes).
         */
        private void bindVotes() {
            if (votes == null) {
                String youtubeLikes = watchPage == null ? null : watchPage.likeCountText;
                likes.setText(youtubeLikes == null ? "—" : youtubeLikes);
                dislikes.setText("—");
                ratio.setVisibility(View.INVISIBLE);
                return;
            }
            likes.setText(CountFormatter.formatCompact(votes.likes));
            dislikes.setText(CountFormatter.formatCompact(votes.dislikes));
            ratio.setVisibility(View.VISIBLE);
            ratio.setProgressCompat((int) Math.round(votes.getLikeRatio() * 1000), true);
        }

        private String joinWithDot(String first, String second) {
            if (first == null) return second;
            if (second == null) return first;
            return first + " · " + second;
        }
    }

    private class ActionClickListener implements View.OnClickListener {
        static final int COMMENTS = 0;
        static final int DOWNLOAD = 1;
        static final int SHARE = 2;
        private final int action;

        ActionClickListener(int action) {
            this.action = action;
        }

        @Override
        public void onClick(View view) {
            if (action == COMMENTS) actions.onCommentsClicked();
            if (action == DOWNLOAD) actions.onDownloadClicked();
            if (action == SHARE) actions.onShareClicked();
        }
    }

    private class DescriptionToggleListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            descriptionExpanded = !descriptionExpanded;
            notifyItemChanged(0);
        }
    }
}
