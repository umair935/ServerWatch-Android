package com.serverwatch.app.monitor;

import com.serverwatch.app.data.Monitor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;

/**
 * Performs a single check of a monitor. Uses only java.net, so the same code is
 * exercised by the unit tests against a local test server. Call off the main thread.
 */
public final class MonitorChecker {

    static final String USER_AGENT = "ServerWatch/1.0 (Android uptime monitor)";
    private static final int MAX_BODY_BYTES = 1024 * 1024;

    private MonitorChecker() { }

    public static CheckOutcome check(Monitor m) {
        return m.type == Monitor.TYPE_PORT ? checkPort(m.host, m.port, m.timeoutSec)
                : checkHttp(m.url, m.type == Monitor.TYPE_KEYWORD ? m.keyword : null, m.timeoutSec);
    }

    /** 2xx and 3xx responses count as "up". */
    public static boolean isSuccessCode(int code) {
        return code >= 200 && code < 400;
    }

    public static CheckOutcome checkHttp(String url, String keyword, int timeoutSec) {
        HttpURLConnection c = null;
        long start = System.nanoTime();
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeoutSec * 1000);
            c.setReadTimeout(timeoutSec * 1000);
            c.setInstanceFollowRedirects(true);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Cache-Control", "no-cache");

            int code = c.getResponseCode();
            long ms = elapsedMs(start);
            long ssl = certificateExpiry(c);
            String reason = c.getResponseMessage();
            String statusText = code + (reason == null || reason.isEmpty() ? "" : " " + reason);

            if (!isSuccessCode(code)) {
                return new CheckOutcome(false, ms, code, statusText, ssl);
            }
            if (keyword != null && !keyword.isEmpty()) {
                String body = readBody(c.getInputStream());
                if (!body.toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT))) {
                    return new CheckOutcome(false, ms, code, "Keyword \"" + keyword + "\" not found", ssl);
                }
                return new CheckOutcome(true, ms, code, statusText + " · keyword found", ssl);
            }
            return new CheckOutcome(true, ms, code, statusText, ssl);
        } catch (UnknownHostException e) {
            return CheckOutcome.down("DNS lookup failed");
        } catch (SocketTimeoutException e) {
            return CheckOutcome.down("Timed out after " + timeoutSec + " s");
        } catch (ConnectException e) {
            return CheckOutcome.down("Connection refused");
        } catch (SSLException e) {
            return CheckOutcome.down("SSL error: certificate not trusted or handshake failed");
        } catch (IOException | IllegalArgumentException | ClassCastException e) {
            return CheckOutcome.down(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static CheckOutcome checkPort(String host, int port, int timeoutSec) {
        long start = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutSec * 1000);
            return new CheckOutcome(true, elapsedMs(start), 0, "Port " + port + " open", 0);
        } catch (UnknownHostException e) {
            return CheckOutcome.down("DNS lookup failed");
        } catch (SocketTimeoutException e) {
            return CheckOutcome.down("Timed out after " + timeoutSec + " s");
        } catch (ConnectException e) {
            return CheckOutcome.down("Port " + port + " closed (connection refused)");
        } catch (IOException | IllegalArgumentException e) {
            return CheckOutcome.down(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private static long certificateExpiry(HttpURLConnection c) {
        if (!(c instanceof HttpsURLConnection)) return 0;
        try {
            Certificate[] certs = ((HttpsURLConnection) c).getServerCertificates();
            if (certs.length > 0 && certs[0] instanceof X509Certificate) {
                return ((X509Certificate) certs[0]).getNotAfter().getTime();
            }
        } catch (Exception ignored) {
            // Not available (e.g. connection reused); leave unknown.
        }
        return 0;
    }

    private static String readBody(InputStream in) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = is.read(buf)) != -1 && total < MAX_BODY_BYTES) {
                out.write(buf, 0, n);
                total += n;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }
}
