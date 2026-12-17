package com.eryos.youtuberviewer.settings;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Observer;
import androidx.preference.EditTextPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.rules.RuleSet;
import com.eryos.youtuberviewer.rules.RemoteRulesRepository;
import com.eryos.youtuberviewer.extractor.YtDlpRuntime;
import com.eryos.youtuberviewer.innertube.InnertubeRules;
import com.eryos.youtuberviewer.updates.UpdateScheduler;
import com.eryos.youtuberviewer.updates.UpdateStatusStore;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.List;

/**
 * Pantalla de ajustes: reproducción, SponsorBlock y estado/actualización de yt-dlp y del AdBlock.
 */
public class SettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        MaterialToolbar toolbar = findViewById(R.id.settings_toolbar);
        toolbar.setNavigationOnClickListener(new BackClickListener());
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.settings_container, new SettingsFragment())
                    .commit();
        }
    }

    private class BackClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            finish();
        }
    }

    /**
     * Fragmento con las preferencias definidas en {@code res/xml/preferences.xml}.
     */
    public static class SettingsFragment extends PreferenceFragmentCompat {

        private static final String KEY_ADBLOCK_STATUS = "adblock_status";
        private static final String KEY_YTDLP_STATUS = "ytdlp_status";
        private static final String KEY_UPDATE_NOW = "update_now";
        private static final String KEY_OFFLINE_CACHE_STATUS = "offline_cache_status";

        private OfflineCachePreferenceController offlineCacheController;

        @Override
        public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
            setPreferencesFromResource(R.xml.preferences, rootKey);

            EditTextPreference manifestUrlPreference = findPreference(AppPreferences.KEY_ADBLOCK_MANIFEST_URL);
            if (manifestUrlPreference != null && manifestUrlPreference.getText() == null) {
                manifestUrlPreference.setText(AppPreferences.DEFAULT_ADBLOCK_MANIFEST_URL);
            }

            Preference updateNowPreference = findPreference(KEY_UPDATE_NOW);
            if (updateNowPreference != null) updateNowPreference.setOnPreferenceClickListener(new UpdateNowClickListener());

            Preference offlineCachePreference = findPreference(KEY_OFFLINE_CACHE_STATUS);
            if (offlineCachePreference != null) {
                offlineCacheController = new OfflineCachePreferenceController(requireContext(), offlineCachePreference);
            }

            WorkManager.getInstance(requireContext())
                    .getWorkInfosByTagLiveData(UpdateScheduler.MANUAL_UPDATE_TAG)
                    .observe(this, new ManualUpdateObserver());
        }

        @Override
        public void onResume() {
            super.onResume();
            refreshUpdateStatus();
            if (offlineCacheController != null) offlineCacheController.refresh();
        }

        /**
         * Muestra la versión instalada y el resultado de la última comprobación de cada componente.
         */
        private void refreshUpdateStatus() {
            UpdateStatusStore statusStore = new UpdateStatusStore(requireContext());

            Preference adBlockStatus = findPreference(KEY_ADBLOCK_STATUS);
            if (adBlockStatus != null) {
                RuleSet ruleSet = RemoteRulesRepository.getInstance(requireContext()).getActiveRuleSet();
                int filteredAdTypes = InnertubeRules.fromJson(ruleSet.getInnertubeRulesJson()).adKeys.size();
                adBlockStatus.setSummary("Versión " + ruleSet.getVersion() + " · "
                        + filteredAdTypes + " tipos de anuncio filtrados\n"
                        + describeLastCheck(statusStore.getAdBlockResult(), statusStore.getAdBlockCheckedAt()));
            }

            Preference ytDlpStatus = findPreference(KEY_YTDLP_STATUS);
            if (ytDlpStatus != null) {
                String version = statusStore.getYtDlpVersion();
                if (version == null) version = YtDlpRuntime.getInstalledVersion(requireContext());
                ytDlpStatus.setSummary("Versión " + version + "\n"
                        + describeLastCheck(statusStore.getYtDlpResult(), statusStore.getYtDlpCheckedAt()));
            }
        }

        private String describeLastCheck(String result, long checkedAtMillis) {
            if (checkedAtMillis == 0 || result == null) return "Aún no se ha comprobado";
            CharSequence relativeTime = DateUtils.getRelativeTimeSpanString(checkedAtMillis);
            return "Última comprobación: " + relativeTime + " (" + result + ")";
        }

        private class UpdateNowClickListener implements Preference.OnPreferenceClickListener {
            @Override
            public boolean onPreferenceClick(@NonNull Preference preference) {
                preference.setSummary("Comprobando…");
                UpdateScheduler.runUpdatesNow(requireContext());
                return true;
            }
        }

        /**
         * Refresca el estado cuando terminan las actualizaciones manuales.
         */
        private class ManualUpdateObserver implements Observer<List<WorkInfo>> {
            @Override
            public void onChanged(List<WorkInfo> workInfos) {
                if (workInfos == null || workInfos.isEmpty()) return;
                boolean allFinished = true;
                for (WorkInfo workInfo : workInfos) {
                    if (!workInfo.getState().isFinished()) allFinished = false;
                }
                if (!allFinished) return;

                Preference updateNowPreference = findPreference(KEY_UPDATE_NOW);
                if (updateNowPreference != null) {
                    updateNowPreference.setSummary("Comprueba ahora nuevas versiones de yt-dlp y de las reglas del AdBlock");
                }
                refreshUpdateStatus();
            }
        }
    }
}
