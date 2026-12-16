package com.eryos.youtuberviewer.player;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import com.eryos.youtuberviewer.settings.AppPreferences;

/**
 * Determina si debe aplicarse el modo conexión lenta según Ajustes y la red actual.
 */
public final class NetworkQuality {

    private NetworkQuality() {
    }

    /**
     * @param context Contexto
     * @return true si el modo conexión lenta está activo ahora mismo
     */
    public static boolean isSlowConnectionActive(Context context) {
        String mode = new AppPreferences(context).getConnectionMode();
        return ConnectionPolicy.isSlowConnection(mode, estimateDownstreamKbps(context));
    }

    /**
     * @param context Contexto
     * @return Resolución máxima para la calidad automática ahora mismo
     */
    public static int automaticMaxResolution(Context context) {
        int configured = new AppPreferences(context).getMaxVideoHeight();
        return ConnectionPolicy.automaticMaxResolution(configured, isSlowConnectionActive(context));
    }

    /**
     * @return Estimación de Android del ancho de banda de bajada de la red activa (kbit/s) o 0 si se desconoce
     */
    private static int estimateDownstreamKbps(Context context) {
        ConnectivityManager connectivity = context.getSystemService(ConnectivityManager.class);
        if (connectivity == null) return 0;
        Network network = connectivity.getActiveNetwork();
        NetworkCapabilities capabilities = network == null ? null : connectivity.getNetworkCapabilities(network);
        return capabilities == null ? 0 : capabilities.getLinkDownstreamBandwidthKbps();
    }
}
