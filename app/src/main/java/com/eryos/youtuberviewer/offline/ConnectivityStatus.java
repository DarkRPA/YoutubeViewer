package com.eryos.youtuberviewer.offline;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/**
 * Consulta si hay conexión a Internet utilizable (red activa con Internet y validada por el sistema).
 */
public final class ConnectivityStatus {

    private ConnectivityStatus() {
    }

    /**
     * @return true si hay una red activa con acceso a Internet comprobado
     */
    public static boolean isOnline(Context context) {
        NetworkCapabilities capabilities = getActiveCapabilities(context);
        return capabilities != null && hasUsableInternet(capabilities);
    }

    /**
     * @return true si la red tiene Internet y el sistema ha comprobado que funciona
     */
    static boolean hasUsableInternet(NetworkCapabilities capabilities) {
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private static NetworkCapabilities getActiveCapabilities(Context context) {
        ConnectivityManager connectivityManager = context.getSystemService(ConnectivityManager.class);
        if (connectivityManager == null) return null;
        Network activeNetwork = connectivityManager.getActiveNetwork();
        if (activeNetwork == null) return null;
        return connectivityManager.getNetworkCapabilities(activeNetwork);
    }
}
