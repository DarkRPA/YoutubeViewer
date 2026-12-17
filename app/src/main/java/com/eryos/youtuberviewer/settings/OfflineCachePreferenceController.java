package com.eryos.youtuberviewer.settings;

import android.content.Context;
import android.content.DialogInterface;
import android.text.format.Formatter;

import androidx.annotation.NonNull;
import androidx.preference.Preference;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.offline.OfflineCachePolicy;
import com.eryos.youtuberviewer.offline.OfflineCacheStore;
import com.eryos.youtuberviewer.ui.BackgroundTask;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Preferencia "Vídeos guardados" del modo sin conexión: muestra cuántos vídeos hay y cuánto ocupan, y al tocarla
 * ofrece borrarlos (con confirmación). Los accesos a disco se hacen fuera del hilo principal.
 */
class OfflineCachePreferenceController {

    private final Context context;
    private final Preference preference;
    private CacheSummary lastSummary;

    /** Número de vídeos y bytes que ocupan. */
    private static class CacheSummary {
        int videoCount;
        long totalBytes;
    }

    OfflineCachePreferenceController(Context context, Preference preference) {
        this.context = context.getApplicationContext();
        this.preference = preference;
        preference.setOnPreferenceClickListener(new ClearClickListener());
    }

    /** Vuelve a leer la caché y actualiza el resumen. */
    void refresh() {
        new SummaryTask().start();
    }

    private void showSummary(CacheSummary summary) {
        lastSummary = summary;
        if (summary.videoCount == 0) {
            preference.setSummary(R.string.offline_cache_empty);
            return;
        }
        preference.setSummary(context.getString(R.string.offline_cache_summary, summary.videoCount,
                OfflineCachePolicy.MAX_VIDEOS, Formatter.formatShortFileSize(context, summary.totalBytes)));
    }

    private void askToClear(Context dialogContext) {
        if (lastSummary == null || lastSummary.videoCount == 0) return;
        new MaterialAlertDialogBuilder(dialogContext)
                .setTitle(R.string.offline_clear_title)
                .setMessage(context.getString(R.string.offline_clear_message, lastSummary.videoCount,
                        Formatter.formatShortFileSize(context, lastSummary.totalBytes)))
                .setNegativeButton(R.string.offline_clear_cancel, null)
                .setPositiveButton(R.string.offline_clear_confirm, new ClearConfirmedListener())
                .show();
    }

    private class ClearClickListener implements Preference.OnPreferenceClickListener {
        @Override
        public boolean onPreferenceClick(@NonNull Preference clickedPreference) {
            askToClear(clickedPreference.getContext());
            return true;
        }
    }

    private class ClearConfirmedListener implements DialogInterface.OnClickListener {
        @Override
        public void onClick(DialogInterface dialog, int which) {
            new ClearTask().start();
        }
    }

    private class SummaryTask extends BackgroundTask<CacheSummary> {
        @Override
        protected CacheSummary runInBackground() {
            OfflineCacheStore store = OfflineCacheStore.getInstance(context);
            CacheSummary summary = new CacheSummary();
            summary.videoCount = store.getVideoCount();
            summary.totalBytes = store.getTotalBytes();
            return summary;
        }

        @Override
        protected void onSucceeded(CacheSummary summary) {
            showSummary(summary);
        }

        @Override
        protected void onFailed(Exception error) {
            preference.setSummary(R.string.offline_cache_empty);
        }
    }

    private class ClearTask extends BackgroundTask<CacheSummary> {
        @Override
        protected CacheSummary runInBackground() {
            OfflineCacheStore.getInstance(context).clear();
            return new CacheSummary();
        }

        @Override
        protected void onSucceeded(CacheSummary emptySummary) {
            showSummary(emptySummary);
        }

        @Override
        protected void onFailed(Exception error) {
            refresh();
        }
    }
}
