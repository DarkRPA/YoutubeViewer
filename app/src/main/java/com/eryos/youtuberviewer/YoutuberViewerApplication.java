package com.eryos.youtuberviewer;

import android.app.Application;

import com.eryos.youtuberviewer.adblock.AdBlockRulesRepository;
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
    }

    /**
     * Carga las reglas del AdBlock en segundo plano para no retrasar el arranque.
     */
    private class AdBlockRulesLoadTask implements Runnable {
        @Override
        public void run() {
            AdBlockRulesRepository.getInstance(YoutuberViewerApplication.this).loadActiveRuleSet();
        }
    }
}
