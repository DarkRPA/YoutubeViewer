package com.eryos.youtuberviewer.ui.downloads;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.work.Data;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.download.VideoDownloadScheduler;
import com.eryos.youtuberviewer.download.VideoDownloadWorker;
import com.eryos.youtuberviewer.ui.BackgroundTask;
import com.eryos.youtuberviewer.ui.ReloadableContent;
import com.eryos.youtuberviewer.ui.game.GameDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Pestaña Descargas: descargas en curso (con progreso, cancelar y el minijuego para la espera) y vídeos
 * descargados reproducibles sin conexión. Mantener pulsado un vídeo permite borrarlo.
 */
public class DownloadsFragment extends Fragment implements ReloadableContent {

    private DownloadsAdapter adapter;
    private DownloadsStore store;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView list;
    private View emptyView;
    private BackgroundTask<List<DownloadedVideo>> listTask;
    private int lastFinishedDownloadCount = -1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_downloads, container, false);
        store = new DownloadsStore(requireContext());
        swipeRefresh = root.findViewById(R.id.downloads_swipe_refresh);
        list = root.findViewById(R.id.downloads_list);
        emptyView = root.findViewById(R.id.downloads_empty);

        adapter = new DownloadsAdapter(new DownloadActions());
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        swipeRefresh.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.purple_primary));
        swipeRefresh.setOnRefreshListener(new RefreshListener());
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        WorkManager.getInstance(requireContext())
                .getWorkInfosByTagLiveData(VideoDownloadScheduler.ALL_DOWNLOADS_TAG)
                .observe(getViewLifecycleOwner(), new DownloadWorkObserver());
        reloadDownloadedVideos();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) reloadDownloadedVideos();
    }

    @Override
    public void onDestroyView() {
        if (listTask != null) listTask.cancel();
        super.onDestroyView();
    }

    @Override
    public void reloadContent() {
        reloadDownloadedVideos();
    }

    @Override
    public void scrollToTop() {
        if (list != null) list.smoothScrollToPosition(0);
    }

    private void reloadDownloadedVideos() {
        if (listTask != null) listTask.cancel();
        listTask = new ListDownloadsTask().start();
    }

    private void updateEmptyState() {
        emptyView.setVisibility(adapter.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmDelete(DownloadedVideo video) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.downloads_delete_title)
                .setMessage(getString(R.string.downloads_delete_message, video.title))
                .setPositiveButton(R.string.downloads_delete, new DeleteConfirmedListener(video))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private class ListDownloadsTask extends BackgroundTask<List<DownloadedVideo>> {
        @Override
        protected List<DownloadedVideo> runInBackground() {
            return store.listDownloads();
        }

        @Override
        protected void onSucceeded(List<DownloadedVideo> videos) {
            swipeRefresh.setRefreshing(false);
            adapter.setDownloadedVideos(videos);
            updateEmptyState();
        }

        @Override
        protected void onFailed(Exception error) {
            swipeRefresh.setRefreshing(false);
            updateEmptyState();
        }
    }

    /**
     * Convierte los trabajos de WorkManager en descargas activas y recarga la lista cuando alguna termina.
     */
    private class DownloadWorkObserver implements Observer<List<WorkInfo>> {
        @Override
        public void onChanged(List<WorkInfo> workInfos) {
            List<ActiveDownload> active = new ArrayList<>();
            int finishedCount = 0;
            for (WorkInfo workInfo : workInfos) {
                if (workInfo.getState().isFinished()) {
                    finishedCount++;
                    continue;
                }
                Data progress = workInfo.getProgress();
                ActiveDownload download = new ActiveDownload();
                download.workId = workInfo.getId();
                download.title = progress.getString(VideoDownloadWorker.KEY_TITLE);
                if (download.title == null) download.title = getString(R.string.download_preparing);
                boolean started = workInfo.getState() == WorkInfo.State.RUNNING
                        && progress.getString(VideoDownloadWorker.KEY_VIDEO_ID) != null;
                download.progressPercent = started ? progress.getInt(VideoDownloadWorker.KEY_PROGRESS, 0) : -1;
                active.add(download);
            }
            adapter.setActiveDownloads(active);
            updateEmptyState();
            if (lastFinishedDownloadCount >= 0 && finishedCount != lastFinishedDownloadCount) reloadDownloadedVideos();
            lastFinishedDownloadCount = finishedCount;
        }
    }

    private class DownloadActions implements DownloadsAdapter.Actions {
        @Override
        public void onPlayDownloaded(DownloadedVideo video) {
            startActivity(OfflinePlayerActivity.createIntent(requireContext(), video.uri, video.title));
        }

        @Override
        public void onDeleteDownloaded(DownloadedVideo video) {
            confirmDelete(video);
        }

        @Override
        public void onCancelActive(ActiveDownload download) {
            WorkManager.getInstance(requireContext()).cancelWorkById(download.workId);
        }

        @Override
        public void onPlayGame() {
            new GameDialog(requireContext()).show();
        }
    }

    private class DeleteConfirmedListener implements DialogInterface.OnClickListener {
        private final DownloadedVideo video;

        DeleteConfirmedListener(DownloadedVideo video) {
            this.video = video;
        }

        @Override
        public void onClick(DialogInterface dialog, int which) {
            if (!store.delete(video)) {
                Toast.makeText(requireContext(), R.string.downloads_delete_failed, Toast.LENGTH_SHORT).show();
            }
            reloadDownloadedVideos();
        }
    }

    private class RefreshListener implements SwipeRefreshLayout.OnRefreshListener {
        @Override
        public void onRefresh() {
            reloadDownloadedVideos();
        }
    }
}
