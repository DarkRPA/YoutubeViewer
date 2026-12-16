package com.eryos.youtuberviewer.network;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Dns;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.dnsoverhttps.DnsOverHttps;

/**
 * Clientes HTTP compartidos con configuraciones especiales de red.
 */
public final class HttpClients {

    private static OkHttpClient fastPathClient;
    private static OkHttpClient blockedDomainResistantClient;

    private HttpClients() {
    }

    /**
     * Cliente para la vía rápida: lo usan tanto la petición al reproductor de Innertube como la descarga del
     * stream, siempre por IPv4 si es posible, para que la IP ligada a la URL coincida.
     */
    public static synchronized OkHttpClient fastPathClient() {
        if (fastPathClient == null) {
            fastPathClient = new OkHttpClient.Builder()
                    .dns(new Ipv4PreferringDns(Dns.SYSTEM))
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .build();
        }
        return fastPathClient;
    }

    /**
     * Cliente que, si el DNS del sistema bloquea el dominio (responde 0.0.0.0), lo resuelve con el DNS
     * sobre HTTPS de Cloudflare.
     */
    public static synchronized OkHttpClient blockedDomainResistantClient() {
        if (blockedDomainResistantClient == null) {
            OkHttpClient bootstrapClient = new OkHttpClient.Builder()
                    .connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .build();
            Dns cloudflareDns = new DnsOverHttps.Builder()
                    .client(bootstrapClient)
                    .url(HttpUrl.get("https://cloudflare-dns.com/dns-query"))
                    .bootstrapDnsHosts(cloudflareBootstrapAddresses())
                    .build();
            blockedDomainResistantClient = bootstrapClient.newBuilder()
                    .dns(new BlockedDomainFallbackDns(Dns.SYSTEM, cloudflareDns))
                    .build();
        }
        return blockedDomainResistantClient;
    }

    /**
     * Direcciones fijas del servidor DNS de Cloudflare, para no depender del DNS bloqueado para encontrarlo.
     */
    private static List<InetAddress> cloudflareBootstrapAddresses() {
        try {
            return Arrays.asList(
                    InetAddress.getByAddress("cloudflare-dns.com", new byte[]{1, 1, 1, 1}),
                    InetAddress.getByAddress("cloudflare-dns.com", new byte[]{1, 0, 0, 1}));
        } catch (UnknownHostException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
