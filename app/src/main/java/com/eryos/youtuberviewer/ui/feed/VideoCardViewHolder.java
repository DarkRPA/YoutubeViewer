package com.eryos.youtuberviewer.ui.feed;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.model.VideoItem;

/**
 * Tarjeta de vídeo al estilo YouTube (miniatura 16:9 con duración, avatar, título y metadatos).
 * Se usa en el feed vertical y en los carruseles horizontales de las estanterías.
 */
public class VideoCardViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {

    private final ImageView thumbnail;
    private final TextView duration;
    private final ImageView avatar;
    private final TextView title;
    private final TextView metadata;
    private final VideoClickListener clickListener;
    private VideoItem boundVideo;

    public VideoCardViewHolder(View itemView, VideoClickListener clickListener) {
        super(itemView);
        this.clickListener = clickListener;
        thumbnail = itemView.findViewById(R.id.video_thumbnail);
        duration = itemView.findViewById(R.id.video_duration);
        avatar = itemView.findViewById(R.id.channel_avatar);
        title = itemView.findViewById(R.id.video_title);
        metadata = itemView.findViewById(R.id.video_metadata);
        itemView.setOnClickListener(this);
    }

    public void bind(VideoItem video) {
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
