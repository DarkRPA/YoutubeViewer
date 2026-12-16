package com.eryos.youtuberviewer.ui.shorts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.ui.watch.CountFormatter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Páginas a pantalla completa del reproductor vertical de Shorts.
 * El vídeo no vive en la página: el controlador mueve un único reproductor al contenedor de la página activa.
 */
public class ShortsPageAdapter extends RecyclerView.Adapter<ShortsPageAdapter.ShortPageViewHolder> {

    /** Acciones del usuario sobre una página. */
    public interface PageActions {
        void onPageTapped(int position);

        void onCommentsClicked(int position);

        void onShareClicked(int position);

        void onDownloadClicked(int position);
    }

    private final List<ShortItemState> items;
    private final PageActions actions;
    private final Map<Integer, ShortPageViewHolder> boundHolders = new HashMap<>();

    public ShortsPageAdapter(List<ShortItemState> items, PageActions actions) {
        this.items = items;
        this.actions = actions;
    }

    /**
     * @param position Posición de la página
     * @return La vista de la página si está creada (visible o precargada) o null
     */
    public ShortPageViewHolder getBoundHolder(int position) {
        return boundHolders.get(position);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @NonNull
    @Override
    public ShortPageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View page = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_short_page, parent, false);
        return new ShortPageViewHolder(page);
    }

    @Override
    public void onBindViewHolder(@NonNull ShortPageViewHolder holder, int position) {
        // Una misma vista puede reutilizarse para otra posición sin pasar por onViewRecycled
        if (holder.boundPosition != RecyclerView.NO_POSITION && boundHolders.get(holder.boundPosition) == holder) {
            boundHolders.remove(holder.boundPosition);
        }
        boundHolders.put(position, holder);
        holder.bind(items.get(position), position);
    }

    @Override
    public void onViewRecycled(@NonNull ShortPageViewHolder holder) {
        super.onViewRecycled(holder);
        boundHolders.remove(holder.boundPosition);
        holder.boundPosition = RecyclerView.NO_POSITION;
    }

    public class ShortPageViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        final FrameLayout playerContainer;
        private final ImageView thumbnail;
        private final View loadingContainer;
        private final ImageView pausedIcon;
        private final TextView channel;
        private final TextView title;
        private final TextView likeCount;
        private final TextView dislikeCount;
        int boundPosition = RecyclerView.NO_POSITION;

        ShortPageViewHolder(View itemView) {
            super(itemView);
            playerContainer = itemView.findViewById(R.id.short_page_player_container);
            thumbnail = itemView.findViewById(R.id.short_page_thumbnail);
            loadingContainer = itemView.findViewById(R.id.short_page_loading_container);
            pausedIcon = itemView.findViewById(R.id.short_page_paused_icon);
            channel = itemView.findViewById(R.id.short_page_channel);
            title = itemView.findViewById(R.id.short_page_title);
            likeCount = itemView.findViewById(R.id.short_page_like_count);
            dislikeCount = itemView.findViewById(R.id.short_page_dislike_count);

            itemView.setOnClickListener(this);
            itemView.findViewById(R.id.short_page_comments).setOnClickListener(this);
            itemView.findViewById(R.id.short_page_share).setOnClickListener(this);
            itemView.findViewById(R.id.short_page_download).setOnClickListener(this);
        }

        void bind(ShortItemState state, int position) {
            boundPosition = position;
            Glide.with(thumbnail).load(state.item.thumbnailUrl).into(thumbnail);
            thumbnail.setVisibility(View.VISIBLE);
            loadingContainer.setVisibility(View.VISIBLE);
            pausedIcon.setAlpha(0f);
            updateTexts(state);
        }

        /**
         * Refresca título, canal y votos (llegan después de la extracción y de RYD).
         */
        public void updateTexts(ShortItemState state) {
            title.setText(state.errorMessage != null ? state.errorMessage : state.getTitle());
            channel.setText(state.getChannelLabel());
            likeCount.setText(state.votes == null ? "—" : CountFormatter.formatCompact(state.votes.likes));
            dislikeCount.setText(state.votes == null ? "—" : CountFormatter.formatCompact(state.votes.dislikes));
        }

        /** Oculta la miniatura y el indicador cuando el vídeo ya pinta su primer fotograma. */
        public void showVideoReady() {
            loadingContainer.setVisibility(View.GONE);
            thumbnail.animate().alpha(0f).setDuration(150).withEndAction(new HideThumbnail()).start();
        }

        /** Muestra brevemente el icono de pausa/reproducción en el centro. */
        public void showPausedIcon(boolean paused) {
            pausedIcon.animate().cancel();
            pausedIcon.animate().alpha(paused ? 1f : 0f).setDuration(150).start();
        }

        @Override
        public void onClick(View view) {
            if (boundPosition == RecyclerView.NO_POSITION) return;
            int viewId = view.getId();
            if (viewId == R.id.short_page_comments) {
                actions.onCommentsClicked(boundPosition);
            } else if (viewId == R.id.short_page_share) {
                actions.onShareClicked(boundPosition);
            } else if (viewId == R.id.short_page_download) {
                actions.onDownloadClicked(boundPosition);
            } else {
                actions.onPageTapped(boundPosition);
            }
        }

        private class HideThumbnail implements Runnable {
            @Override
            public void run() {
                thumbnail.setVisibility(View.GONE);
                thumbnail.setAlpha(1f);
            }
        }
    }
}
