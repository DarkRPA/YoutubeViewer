package com.eryos.youtuberviewer.ui.downloads;

import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.eryos.youtuberviewer.R;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lista de la pestaña Descargas con dos secciones: descargas en curso y vídeos ya descargados.
 */
public class DownloadsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ACTIVE = 1;
    private static final int TYPE_FILE = 2;

    /** Acciones del usuario sobre la lista. */
    public interface Actions {
        void onPlayDownloaded(DownloadedVideo video);

        void onDeleteDownloaded(DownloadedVideo video);

        void onCancelActive(ActiveDownload download);

        void onPlayGame();
    }

    /** Fila de la lista: cabecera de sección, descarga activa o fichero. */
    private static class Row {
        final int type;
        final int headerText;
        final ActiveDownload active;
        final DownloadedVideo file;

        Row(int type, int headerText, ActiveDownload active, DownloadedVideo file) {
            this.type = type;
            this.headerText = headerText;
            this.active = active;
            this.file = file;
        }
    }

    private final Actions actions;
    private final List<Row> rows = new ArrayList<>();
    private List<ActiveDownload> activeDownloads = new ArrayList<>();
    private List<DownloadedVideo> downloadedVideos = new ArrayList<>();

    public DownloadsAdapter(Actions actions) {
        this.actions = actions;
    }

    public void setActiveDownloads(List<ActiveDownload> downloads) {
        activeDownloads = downloads;
        rebuildRows();
    }

    public void setDownloadedVideos(List<DownloadedVideo> videos) {
        downloadedVideos = videos;
        rebuildRows();
    }

    public boolean isEmpty() {
        return activeDownloads.isEmpty() && downloadedVideos.isEmpty();
    }

    private void rebuildRows() {
        rows.clear();
        if (!activeDownloads.isEmpty()) {
            rows.add(new Row(TYPE_HEADER, R.string.downloads_in_progress, null, null));
            for (ActiveDownload download : activeDownloads) rows.add(new Row(TYPE_ACTIVE, 0, download, null));
        }
        if (!downloadedVideos.isEmpty()) {
            rows.add(new Row(TYPE_HEADER, R.string.downloads_completed, null, null));
            for (DownloadedVideo video : downloadedVideos) rows.add(new Row(TYPE_FILE, 0, null, video));
        }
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
        if (viewType == TYPE_HEADER) return new HeaderViewHolder(inflater.inflate(R.layout.item_section_header, parent, false));
        if (viewType == TYPE_ACTIVE) return new ActiveViewHolder(inflater.inflate(R.layout.item_download_active, parent, false));
        return new FileViewHolder(inflater.inflate(R.layout.item_download_file, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (holder instanceof HeaderViewHolder) ((HeaderViewHolder) holder).title.setText(row.headerText);
        if (holder instanceof ActiveViewHolder) ((ActiveViewHolder) holder).bind(row.active);
        if (holder instanceof FileViewHolder) ((FileViewHolder) holder).bind(row.file);
    }

    static class HeaderViewHolder extends RecyclerView.ViewHolder {
        final TextView title;

        HeaderViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.section_title);
        }
    }

    class ActiveViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        private final TextView title;
        private final LinearProgressIndicator progress;
        private final TextView status;
        private ActiveDownload bound;

        ActiveViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.active_download_title);
            progress = itemView.findViewById(R.id.active_download_progress);
            status = itemView.findViewById(R.id.active_download_status);
            itemView.findViewById(R.id.active_download_cancel).setOnClickListener(this);
            itemView.findViewById(R.id.active_download_play_game).setOnClickListener(this);
        }

        void bind(ActiveDownload download) {
            bound = download;
            title.setText(download.title);
            if (download.progressPercent < 0) {
                progress.setIndeterminate(true);
                status.setText(R.string.downloads_waiting);
            } else {
                progress.setIndeterminate(false);
                progress.setProgressCompat(download.progressPercent, true);
                status.setText(String.format(Locale.getDefault(), "%d %%", download.progressPercent));
            }
        }

        @Override
        public void onClick(View view) {
            if (view.getId() == R.id.active_download_cancel) {
                actions.onCancelActive(bound);
            } else {
                actions.onPlayGame();
            }
        }
    }

    class FileViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener, View.OnLongClickListener {
        private final ImageView thumbnail;
        private final TextView duration;
        private final TextView title;
        private final TextView metadata;
        private DownloadedVideo bound;

        FileViewHolder(View itemView) {
            super(itemView);
            thumbnail = itemView.findViewById(R.id.download_thumbnail);
            duration = itemView.findViewById(R.id.download_duration);
            title = itemView.findViewById(R.id.download_title);
            metadata = itemView.findViewById(R.id.download_metadata);
            itemView.setOnClickListener(this);
            itemView.setOnLongClickListener(this);
        }

        void bind(DownloadedVideo video) {
            bound = video;
            title.setText(video.title);
            String size = Formatter.formatShortFileSize(itemView.getContext(), video.sizeBytes);
            CharSequence age = DateUtils.getRelativeTimeSpanString(video.addedAtMillis);
            metadata.setText(size + " · " + age);
            if (video.durationMillis > 0) {
                duration.setVisibility(View.VISIBLE);
                duration.setText(DateUtils.formatElapsedTime(video.durationMillis / 1000));
            } else {
                duration.setVisibility(View.GONE);
            }
            // Glide extrae un fotograma del propio vídeo como miniatura
            Glide.with(thumbnail).load(video.uri).centerCrop().into(thumbnail);
        }

        @Override
        public void onClick(View view) {
            actions.onPlayDownloaded(bound);
        }

        @Override
        public boolean onLongClick(View view) {
            actions.onDeleteDownloaded(bound);
            return true;
        }
    }
}
