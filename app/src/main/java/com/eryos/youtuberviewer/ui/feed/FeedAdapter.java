package com.eryos.youtuberviewer.ui.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador del feed: tarjetas de vídeo al estilo YouTube, estanterías de Shorts y pie de carga.
 */
public class FeedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private final List<FeedRow> rows = new ArrayList<>();
    private final VideoClickListener clickListener;
    private final RecyclerView.RecycledViewPool shortsViewPool = new RecyclerView.RecycledViewPool();
    private boolean showingLoadingFooter;

    public FeedAdapter(VideoClickListener clickListener) {
        this.clickListener = clickListener;
    }

    /**
     * Sustituye todo el contenido (primera página o recarga).
     */
    public void replaceAll(List<VideoItem> items) {
        rows.clear();
        showingLoadingFooter = false;
        rows.addAll(FeedRow.groupIntoRows(items));
        notifyDataSetChanged();
    }

    /**
     * Añade una página al final con animación de inserción.
     */
    public void append(List<VideoItem> items) {
        setLoadingFooterVisible(false);
        List<FeedRow> newRows = FeedRow.groupIntoRows(items);
        int insertPosition = rows.size();
        rows.addAll(newRows);
        notifyItemRangeInserted(insertPosition, newRows.size());
    }

    /**
     * Muestra u oculta el indicador de "cargando más" al final de la lista.
     */
    public void setLoadingFooterVisible(boolean visible) {
        if (visible == showingLoadingFooter) return;
        showingLoadingFooter = visible;
        if (visible) {
            rows.add(FeedRow.loadingFooter());
            notifyItemInserted(rows.size() - 1);
        } else {
            int footerIndex = rows.size() - 1;
            if (footerIndex >= 0 && rows.get(footerIndex).type == FeedRow.TYPE_LOADING_FOOTER) {
                rows.remove(footerIndex);
                notifyItemRemoved(footerIndex);
            }
        }
    }

    /**
     * @return true si la fila ocupa el ancho completo en una cuadrícula (estanterías y pie)
     */
    public boolean isFullWidthRow(int position) {
        return position >= 0 && position < rows.size() && rows.get(position).type != FeedRow.TYPE_VIDEO;
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == FeedRow.TYPE_SHORTS_SHELF) {
            return new ShortsShelfViewHolder(inflater.inflate(R.layout.item_shorts_shelf, parent, false));
        }
        if (viewType == FeedRow.TYPE_LOADING_FOOTER) {
            return new LoadingFooterViewHolder(inflater.inflate(R.layout.item_loading_footer, parent, false));
        }
        return new VideoCardViewHolder(inflater.inflate(R.layout.item_video_card, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        FeedRow row = rows.get(position);
        if (holder instanceof VideoCardViewHolder) {
            ((VideoCardViewHolder) holder).bind(row.video);
        } else if (holder instanceof ShortsShelfViewHolder) {
            ((ShortsShelfViewHolder) holder).bind(row.shorts);
        }
    }

    /**
     * Tarjeta de vídeo: miniatura 16:9 con duración, avatar del canal, título y metadatos.
     */
    class VideoCardViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        private final ImageView thumbnail;
        private final TextView duration;
        private final ImageView avatar;
        private final TextView title;
        private final TextView metadata;
        private VideoItem boundVideo;

        VideoCardViewHolder(View itemView) {
            super(itemView);
            thumbnail = itemView.findViewById(R.id.video_thumbnail);
            duration = itemView.findViewById(R.id.video_duration);
            avatar = itemView.findViewById(R.id.channel_avatar);
            title = itemView.findViewById(R.id.video_title);
            metadata = itemView.findViewById(R.id.video_metadata);
            itemView.setOnClickListener(this);
        }

        void bind(VideoItem video) {
            boundVideo = video;
            title.setText(video.title);
            metadata.setText(video.buildMetadataLine());
            bindDurationBadge(video);

            Glide.with(thumbnail).load(video.thumbnailUrl)
                    .transition(DrawableTransitionOptions.withCrossFade())
                    .into(thumbnail);
            if (video.channelAvatarUrl != null) {
                avatar.setVisibility(View.VISIBLE);
                Glide.with(avatar).load(video.channelAvatarUrl).circleCrop().into(avatar);
            } else {
                avatar.setVisibility(View.GONE);
            }
        }

        private void bindDurationBadge(VideoItem video) {
            if (video.isLive) {
                duration.setVisibility(View.VISIBLE);
                duration.setText(R.string.feed_live);
                duration.setBackgroundResource(R.drawable.bg_live_badge);
            } else if (video.durationText != null) {
                duration.setVisibility(View.VISIBLE);
                duration.setText(video.durationText);
                duration.setBackgroundResource(R.drawable.bg_duration_badge);
            } else {
                duration.setVisibility(View.GONE);
            }
        }

        @Override
        public void onClick(View view) {
            if (boundVideo != null) clickListener.onVideoClicked(boundVideo);
        }
    }

    /**
     * Estantería horizontal de Shorts.
     */
    class ShortsShelfViewHolder extends RecyclerView.ViewHolder {
        private final RecyclerView shelfList;
        private final ShortsShelfAdapter shelfAdapter = new ShortsShelfAdapter(clickListener);

        ShortsShelfViewHolder(View itemView) {
            super(itemView);
            shelfList = itemView.findViewById(R.id.shorts_shelf_list);
            shelfList.setLayoutManager(new LinearLayoutManager(itemView.getContext(), LinearLayoutManager.HORIZONTAL, false));
            shelfList.setRecycledViewPool(shortsViewPool);
            shelfList.setAdapter(shelfAdapter);
        }

        void bind(List<VideoItem> shorts) {
            shelfAdapter.setShorts(shorts);
            shelfList.scrollToPosition(0);
        }
    }

    static class LoadingFooterViewHolder extends RecyclerView.ViewHolder {
        LoadingFooterViewHolder(View itemView) {
            super(itemView);
        }
    }
}
