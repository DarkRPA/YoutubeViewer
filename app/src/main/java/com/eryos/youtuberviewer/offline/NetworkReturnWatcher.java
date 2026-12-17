package com.eryos.youtuberviewer.offline;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

/**
 * Avisa (en el hilo principal) cuando vuelve a haber conexión a Internet. Lo usa el feed para salir del modo sin
 * conexión automáticamente.
 */
public class NetworkReturnWatcher {

    /** Recibe el aviso de que ha vuelto la conexión. */
    public interface Listener {
        void onConnectionRestored();
    }

    private final ConnectivityManager connectivityManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private final NetworkCallback networkCallback = new NetworkCallback();
    private final NotifyRestoredTask notifyRestoredTask = new NotifyRestoredTask();
    private boolean watching;

    public NetworkReturnWatcher(Context context, Listener listener) {
        this.connectivityManager = context.getApplicationContext().getSystemService(ConnectivityManager.class);
        this.listener = listener;
    }

    /** Empieza a vigilar la red (no hace nada si ya estaba vigilando). */
    public void start() {
        if (watching || connectivityManager == null) return;
        watching = true;
        connectivityManager.registerDefaultNetworkCallback(networkCallback);
    }

    /** Deja de vigilar la red. */
    public void stop() {
        if (!watching) return;
        watching = false;
        mainHandler.removeCallbacks(notifyRestoredTask);
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback);
        } catch (IllegalArgumentException alreadyUnregistered) {
            // El sistema ya lo había quitado
        }
    }

    private class NetworkCallback extends ConnectivityManager.NetworkCallback {
        @Override
        public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) {
            if (!ConnectivityStatus.hasUsableInternet(capabilities)) return;
            mainHandler.removeCallbacks(notifyRestoredTask);
            mainHandler.post(notifyRestoredTask);
        }
    }

    private class NotifyRestoredTask implements Runnable {
        @Override
        public void run() {
            if (!watching) return;
            stop();
            listener.onConnectionRestored();
        }
    }
}
