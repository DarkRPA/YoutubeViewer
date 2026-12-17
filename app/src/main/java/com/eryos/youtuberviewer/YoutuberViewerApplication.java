package com.eryos.youtuberviewer;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import com.eryos.youtuberviewer.player.PlaybackSession;
import com.eryos.youtuberviewer.rules.RemoteRulesRepository;
import com.eryos.youtuberviewer.offline.OfflineModeScheduler;
import com.eryos.youtuberviewer.updates.UpdateScheduler;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Punto de entrada de la aplicación. Se encarga de inicializar los componentes globales
 * que deben estar listos antes de que se abra cualquier pantalla.
 */
public class YoutuberViewerApplication extends Application {

    private final ExecutorService startupExecutor = Executors.newSingleThreadExecutor();

    @Override
    public void onCreate() {
        super.onCreate();
        startupExecutor.execute(new AdBlockRulesLoadTask());
        UpdateScheduler.schedulePeriodicUpdates(this);
        registerActivityLifecycleCallbacks(new BackgroundPlaybackPauser());
        OfflineModeScheduler.install(this);
    }

    /**
     * Cuenta las pantallas visibles de la app; cuando no queda ninguna (el usuario ha salido de la app),
     * pausa el vídeo de la sesión para que no siga sonando en segundo plano.
     */
    private class BackgroundPlaybackPauser implements ActivityLifecycleCallbacks {
        private int startedActivities;

        @Override
        public void onActivityStarted(Activity activity) {
            startedActivities++;
        }

        @Override
        public void onActivityStopped(Activity activity) {
            startedActivities--;
            if (startedActivities <= 0 && !activity.isChangingConfigurations()) {
                PlaybackSession.getInstance(YoutuberViewerApplication.this).pause();
            }
        }

        @Override
        public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        }

        @Override
        public void onActivityResumed(Activity activity) {
        }

        @Override
        public void onActivityPaused(Activity activity) {
        }

        @Override
        public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
        }

        @Override
        public void onActivityDestroyed(Activity activity) {
        }
    }

    /**
     * Carga las reglas del AdBlock en segundo plano para no retrasar el arranque.
     */
    private class AdBlockRulesLoadTask implements Runnable {
        @Override
        public void run() {
            RemoteRulesRepository.getInstance(YoutuberViewerApplication.this).loadActiveRuleSet();
        }
    }
}
