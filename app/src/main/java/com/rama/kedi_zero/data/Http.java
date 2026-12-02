package com.rama.kedi_zero.data;

import android.os.Build;
import android.util.Base64;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * Opens connections. On old Android versions the system trust store lacks newer root certificates
 * (Let's Encrypt's ISRG roots, for example), so there we also accept chains ending in a small set of
 * bundled public roots. Verification is never turned off: the system store is asked first, the
 * bundled roots are only a second chance, and host names are still checked.
 */
final class Http {
    /** Android versions below this get the bundled roots. */
    private static final int BUNDLE_BELOW_SDK = 26;

    private static SSLSocketFactory legacyFactory;
    private static boolean legacyTried;

    private Http() {
    }

    static HttpURLConnection open(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        if (c instanceof HttpsURLConnection && Build.VERSION.SDK_INT < BUNDLE_BELOW_SDK) {
            SSLSocketFactory f = legacyFactory();
            if (f != null) {
                ((HttpsURLConnection) c).setSSLSocketFactory(f);
                // Redirects (GitHub sends downloads to another host) open new connections.
                HttpsURLConnection.setDefaultSSLSocketFactory(f);
            }
        }
        return c;
    }

    private static synchronized SSLSocketFactory legacyFactory() {
        if (legacyTried) return legacyFactory;
        legacyTried = true;
        try {
            final X509TrustManager system = trustManager(null);
            KeyStore bundled = KeyStore.getInstance(KeyStore.getDefaultType());
            bundled.load(null, null);
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            for (int i = 0; i < TrustRoots.ROOTS.length; i++) {
                byte[] der = Base64.decode(TrustRoots.ROOTS[i], Base64.DEFAULT);
                bundled.setCertificateEntry("root" + i, cf.generateCertificate(new ByteArrayInputStream(der)));
            }
            final X509TrustManager extra = trustManager(bundled);
            X509TrustManager both = new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                    system.checkClientTrusted(chain, authType);
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                    try {
                        system.checkServerTrusted(chain, authType);
                    } catch (CertificateException first) {
                        extra.checkServerTrusted(chain, authType);
                    }
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return system.getAcceptedIssuers();
                }
            };
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, new TrustManager[]{both}, null);
            legacyFactory = ctx.getSocketFactory();
        } catch (Exception e) {
            // Keep the system defaults when the fallback cannot be built.
            legacyFactory = null;
        }
        return legacyFactory;
    }

    private static X509TrustManager trustManager(KeyStore store) throws Exception {
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(store);
        for (TrustManager tm : tmf.getTrustManagers()) {
            if (tm instanceof X509TrustManager) return (X509TrustManager) tm;
        }
        throw new IllegalStateException("no X509 trust manager");
    }
}
