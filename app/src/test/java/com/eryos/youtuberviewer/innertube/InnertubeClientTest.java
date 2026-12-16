package com.eryos.youtuberviewer.innertube;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pruebas de la firma de autenticación y de la lectura de la configuración del cliente web.
 */
public class InnertubeClientTest {

    @Test
    public void signatureMatchesGoogleFormat() {
        // sha1("1700000000 abc123 https://www.youtube.com")
        assertEquals("1700000000_9e5071f149fc514366f78b22d1a169786d40ed32",
                InnertubeClient.signature("abc123", 1700000000L));
    }

    @Test
    public void authorizationIncludesAllAvailableVariants() {
        String header = InnertubeClient.buildAuthorizationHeader(
                "PREF=x; SAPISID=abc123; __Secure-1PAPISID=one; __Secure-3PAPISID=three", 1700000000L);
        assertTrue(header.startsWith("SAPISIDHASH 1700000000_"));
        assertTrue(header.contains(" SAPISID1PHASH 1700000000_"));
        assertTrue(header.contains(" SAPISID3PHASH 1700000000_"));
    }

    @Test
    public void noAuthorizationWithoutSession() {
        assertNull(InnertubeClient.buildAuthorizationHeader("PREF=x; VISITOR_INFO1_LIVE=y", 1700000000L));
    }

    @Test
    public void readsClientVersionAndVisitorDataFromHomepage() {
        InnertubeClient.ClientConfig config = InnertubeClient.parseClientConfig(
                "<script>ytcfg.set({\"INNERTUBE_CLIENT_VERSION\":\"2.20261216.00.00\",\"VISITOR_DATA\":\"CgtABC\"})</script>");
        assertEquals("2.20261216.00.00", config.clientVersion);
        assertEquals("CgtABC", config.visitorData);
        assertNull(InnertubeClient.parseClientConfig("<html></html>"));
    }
}
