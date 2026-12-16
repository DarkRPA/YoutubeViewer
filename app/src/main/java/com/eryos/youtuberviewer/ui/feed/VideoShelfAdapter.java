package com.eryos.youtuberviewer.ui.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.model.VideoItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Tarjetas de vídeo de un carrusel horizontal (estanterías como "Últimas noticias").
 */
public class VideoShelfAdapter extends RecyclerView.Adapter<VideoCardViewHolder> {

    private static final int CARD_WIDTH_DP = 280;

    private final List<VideoItem> videos = new ArrayList<>();
    private final VideoClickListener clickListener;

    public VideoShelfAdapter(VideoClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void setVideos(List<VideoItem> newVideos) {
        videos.clear();
        videos.addAll(newVideos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VideoCardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View card = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_video_card, parent, false);
        float density = parent.getResources().getDisplayMetrics().density;
        card.getLayoutParams().width = Math.round(CARD_WIDTH_DP * density);
        return new VideoCardViewHolder(card, clickListener);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoCardViewHolder holder, int position) {
        holder.bind(videos.get(position));
    }

    @Override
    public int getItemCount() {
        return videos.size();
    }
}
