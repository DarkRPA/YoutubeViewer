package com.eryos.youtuberviewer.network;

import androidx.annotation.NonNull;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Dns;

/**
 * Resolución de nombres que usa solo direcciones IPv4 si las hay.
 *
 * Las URLs de stream de YouTube van ligadas a la IP que las pidió (parámetro {@code ip=}). Si la petición al
 * reproductor sale por IPv6 y la descarga por IPv4 (o con otra dirección IPv6 temporal), googlevideo responde
 * 403. Forzando IPv4 en ambas peticiones la IP coincide siempre (equivale a {@code yt-dlp --force-ipv4}).
 * En redes solo IPv6 se usan las direcciones IPv6 que haya.
 */
public class Ipv4PreferringDns implements Dns {

    private final Dns delegate;

    public Ipv4PreferringDns(Dns delegate) {
        this.delegate = delegate;
    }

    @NonNull
    @Override
    public List<InetAddress> lookup(@NonNull String hostname) throws UnknownHostException {
        List<InetAddress> allAddresses = delegate.lookup(hostname);
        List<InetAddress> ipv4Addresses = new ArrayList<>();
        for (InetAddress address : allAddresses) {
            if (address instanceof Inet4Address) ipv4Addresses.add(address);
        }
        return ipv4Addresses.isEmpty() ? allAddresses : ipv4Addresses;
    }
}
