package com.eryos.youtuberviewer.ui.watch;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.model.WatchPage;
import com.eryos.youtuberviewer.ryd.VideoVotes;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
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

        /** Botón de suscripción pulsado (el estado actual está en la {@link WatchPage}). */
        void onSubscribeClicked();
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

    /**
     * Cambia el estado del botón de suscripción (al pulsarlo o al deshacerlo si YouTube falla).
     */
    public void setSubscribed(boolean subscribed) {
        if (watchPage == null) return;
        watchPage.isSubscribed = subscribed;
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
        private final MaterialButton subscribeButton;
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
            subscribeButton = itemView.findViewById(R.id.watch_subscribe_button);
            subscribeButton.setOnClickListener(new ActionClickListener(ActionClickListener.SUBSCRIBE));

            itemView.findViewById(R.id.action_comments).setOnClickListener(new ActionClickListener(ActionClickListener.COMMENTS));
            itemView.findViewById(R.id.action_download).setOnClickListener(new ActionClickListener(ActionClickListener.DOWNLOAD));
            itemView.findViewById(R.id.action_share).setOnClickListener(new ActionClickListener(ActionClickListener.SHARE));
            description.setOnClickListener(new DescriptionToggleListener());
        }

        void bind() {
            title.setText(knownTitle);
            bindVotes();
            bindSubscribeButton();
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

        /**
         * "Suscribirse" relleno en morado si no se está suscrito; "Suscrito" tonal (gris) si ya se está.
         * Solo aparece cuando se conoce el canal.
         */
        private void bindSubscribeButton() {
            if (watchPage == null || watchPage.channelId == null) {
                subscribeButton.setVisibility(View.GONE);
                return;
            }
            Context context = itemView.getContext();
            subscribeButton.setVisibility(View.VISIBLE);
            if (watchPage.isSubscribed) {
                subscribeButton.setText(R.string.watch_subscribed);
                subscribeButton.setBackgroundTintList(ColorStateList.valueOf(
                        MaterialColors.getColor(subscribeButton, com.google.android.material.R.attr.colorSurfaceVariant)));
                subscribeButton.setTextColor(
                        MaterialColors.getColor(subscribeButton, com.google.android.material.R.attr.colorOnSurfaceVariant));
            } else {
                subscribeButton.setText(R.string.watch_subscribe);
                subscribeButton.setBackgroundTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(context, R.color.purple_primary)));
                subscribeButton.setTextColor(Color.WHITE);
            }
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
        static final int SUBSCRIBE = 3;
        private final int action;

        ActionClickListener(int action) {
            this.action = action;
        }

        @Override
        public void onClick(View view) {
            if (action == COMMENTS) actions.onCommentsClicked();
            if (action == DOWNLOAD) actions.onDownloadClicked();
            if (action == SHARE) actions.onShareClicked();
            if (action == SUBSCRIBE) actions.onSubscribeClicked();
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
