package com.eryos.youtuberviewer.updates;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.pm.PackageInfoCompat;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.eryos.youtuberviewer.rules.RemoteRulesRepository;
import com.eryos.youtuberviewer.settings.AppPreferences;

import java.io.IOException;

/**
 * Comprueba el manifest de reglas del AdBlock publicado en GitHub y aplica la nueva versión si existe,
 * sin necesidad de actualizar la app.
 */
public class RemoteRulesUpdateWorker extends Worker {

    public static final String KEY_RESULT = "result";

    private static final String TAG = "AdBlockUpdate";

    public RemoteRulesUpdateWorker(@NonNull Context context, @NonNull WorkerParameters workerParameters) {
        super(context, workerParameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        RemoteRulesRepository repository = RemoteRulesRepository.getInstance(context);
        UpdateStatusStore statusStore = new UpdateStatusStore(context);
        try {
            if (repository.getActiveRuleSet().getVersion() == 0) repository.loadActiveRuleSet();
            RemoteRulesRepository.UpdateResult result =
                    repository.updateFromRemote(new AppPreferences(context).getAdBlockManifestUrl(), getAppVersionCode(context));
            statusStore.recordAdBlockCheck(result.name());
            Log.i(TAG, "Actualización de reglas: " + result);
            return Result.success(new Data.Builder().putString(KEY_RESULT, result.name()).build());
        } catch (IOException updateError) {
            Log.w(TAG, "No se han podido actualizar las reglas del AdBlock", updateError);
            statusStore.recordAdBlockCheck("ERROR: " + updateError.getMessage());
            return Result.retry();
        }
    }

    private static int getAppVersionCode(Context context) {
        try {
            PackageInfo packageInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return (int) PackageInfoCompat.getLongVersionCode(packageInfo);
        } catch (PackageManager.NameNotFoundException impossible) {
            return 0;
        }
    }
}
