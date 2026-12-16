package com.eryos.youtuberviewer.ui.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Tarjetas verticales 9:16 de la estantería de Shorts.
 */
public class ShortsShelfAdapter extends RecyclerView.Adapter<ShortsShelfAdapter.ShortCardViewHolder> {

    private final List<VideoItem> shorts = new ArrayList<>();
    private final VideoClickListener clickListener;

    public ShortsShelfAdapter(VideoClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void setShorts(List<VideoItem> newShorts) {
        shorts.clear();
        shorts.addAll(newShorts);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ShortCardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View card = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_short_card, parent, false);
        return new ShortCardViewHolder(card);
    }

    @Override
    public void onBindViewHolder(@NonNull ShortCardViewHolder holder, int position) {
        holder.bind(shorts.get(position));
    }

    @Override
    public int getItemCount() {
        return shorts.size();
    }

    class ShortCardViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        private final ImageView thumbnail;
        private final TextView title;
        private final TextView views;
        private VideoItem boundShort;

        ShortCardViewHolder(View itemView) {
            super(itemView);
            thumbnail = itemView.findViewById(R.id.short_thumbnail);
            title = itemView.findViewById(R.id.short_title);
            views = itemView.findViewById(R.id.short_views);
            itemView.setOnClickListener(this);
        }

        void bind(VideoItem shortItem) {
            boundShort = shortItem;
            title.setText(shortItem.title);
            views.setText(shortItem.viewCountText);
            Glide.with(thumbnail).load(shortItem.thumbnailUrl)
                    .transition(DrawableTransitionOptions.withCrossFade())
                    .into(thumbnail);
        }

        @Override
        public void onClick(View view) {
            if (boundShort != null) clickListener.onShortClicked(boundShort, shorts);
        }
    }
}
