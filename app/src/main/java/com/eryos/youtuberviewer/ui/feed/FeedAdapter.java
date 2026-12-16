package com.eryos.youtuberviewer.ui.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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
        if (viewType == FeedRow.TYPE_VIDEO_SHELF) {
            return new VideoShelfViewHolder(inflater.inflate(R.layout.item_video_shelf, parent, false));
        }
        if (viewType == FeedRow.TYPE_LOADING_FOOTER) {
            return new LoadingFooterViewHolder(inflater.inflate(R.layout.item_loading_footer, parent, false));
        }
        return new VideoCardViewHolder(inflater.inflate(R.layout.item_video_card, parent, false), clickListener);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        FeedRow row = rows.get(position);
        if (holder instanceof VideoCardViewHolder) {
            ((VideoCardViewHolder) holder).bind(row.video);
        } else if (holder instanceof ShortsShelfViewHolder) {
            ((ShortsShelfViewHolder) holder).bind(row.shelfItems);
        } else if (holder instanceof VideoShelfViewHolder) {
            ((VideoShelfViewHolder) holder).bind(row.shelfTitle, row.shelfItems);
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

    /**
     * Carrusel horizontal de una estantería con título ("Últimas noticias", "Para ti"...).
     */
    class VideoShelfViewHolder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final RecyclerView shelfList;
        private final VideoShelfAdapter shelfAdapter = new VideoShelfAdapter(clickListener);

        VideoShelfViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.video_shelf_title);
            shelfList = itemView.findViewById(R.id.video_shelf_list);
            shelfList.setAdapter(shelfAdapter);
        }

        void bind(String shelfTitle, List<VideoItem> videos) {
            title.setText(shelfTitle);
            title.setVisibility(shelfTitle == null ? View.GONE : View.VISIBLE);
            shelfAdapter.setVideos(videos);
            shelfList.scrollToPosition(0);
        }
    }

    static class LoadingFooterViewHolder extends RecyclerView.ViewHolder {
        LoadingFooterViewHolder(View itemView) {
            super(itemView);
        }
    }
}
