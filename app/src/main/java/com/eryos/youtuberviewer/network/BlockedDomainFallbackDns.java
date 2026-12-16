package com.eryos.youtuberviewer.network;

import androidx.annotation.NonNull;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

import okhttp3.Dns;

/**
 * Resolución de nombres con respaldo para dominios bloqueados por el DNS del dispositivo o de la red.
 *
 * Los filtros de DNS (DNS privado de Android, Pi-hole, router...) bloquean un dominio respondiendo
 * {@code 0.0.0.0}. Si eso ocurre, se resuelve con un DNS público alternativo. Solo se usa para servicios que el
 * usuario ha pedido expresamente (Return YouTube Dislike).
 */
public class BlockedDomainFallbackDns implements Dns {

    private final Dns systemDns;
    private final Dns fallbackDns;

    public BlockedDomainFallbackDns(Dns systemDns, Dns fallbackDns) {
        this.systemDns = systemDns;
        this.fallbackDns = fallbackDns;
    }

    @NonNull
    @Override
    public List<InetAddress> lookup(@NonNull String hostname) throws UnknownHostException {
        List<InetAddress> addresses;
        try {
            addresses = systemDns.lookup(hostname);
        } catch (UnknownHostException notResolved) {
            return fallbackDns.lookup(hostname);
        }
        return isBlocked(addresses) ? fallbackDns.lookup(hostname) : addresses;
    }

    /**
     * @return true si todas las direcciones son "sin destino" (0.0.0.0, ::) o locales: respuesta típica de un bloqueo
     */
    static boolean isBlocked(List<InetAddress> addresses) {
        if (addresses.isEmpty()) return true;
        for (InetAddress address : addresses) {
            if (!address.isAnyLocalAddress() && !address.isLoopbackAddress()) return false;
        }
        return true;
    }
}
