package com.serverwatch.app.monitor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.serverwatch.app.data.Monitor;
import com.sun.net.httpserver.HttpServer;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;

/** Runs real checks against a tiny HTTP server started on localhost. */
public class MonitorCheckerTest {

    private HttpServer server;
    private String base;

    @Before
    public void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", ex -> reply(ex, 200, "Status: healthy"));
        server.createContext("/error", ex -> reply(ex, 503, "Service down"));
        server.createContext("/redirect", ex -> {
            ex.getResponseHeaders().add("Location", "/ok");
            ex.sendResponseHeaders(301, -1);
            ex.close();
        });
        server.createContext("/slow", ex -> {
            try { Thread.sleep(3000); } catch (InterruptedException ignored) { }
            reply(ex, 200, "late");
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @After
    public void stopServer() {
        server.stop(0);
    }

    private static void reply(com.sun.net.httpserver.HttpExchange ex, int code, String body) throws java.io.IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }

    @Test
    public void successCodes() {
        assertTrue(MonitorChecker.isSuccessCode(200));
        assertTrue(MonitorChecker.isSuccessCode(302));
        assertFalse(MonitorChecker.isSuccessCode(404));
        assertFalse(MonitorChecker.isSuccessCode(500));
        assertFalse(MonitorChecker.isSuccessCode(199));
    }

    @Test
    public void http200_isUp_withResponseTime() {
        CheckOutcome o = MonitorChecker.checkHttp(base + "/ok", null, 5);
        assertTrue(o.up);
        assertEquals(200, o.statusCode);
        assertTrue(o.responseMs >= 0);
    }

    @Test
    public void http503_isDown_withCode() {
        CheckOutcome o = MonitorChecker.checkHttp(base + "/error", null, 5);
        assertFalse(o.up);
        assertEquals(503, o.statusCode);
    }

    @Test
    public void redirect_isFollowed() {
        CheckOutcome o = MonitorChecker.checkHttp(base + "/redirect", null, 5);
        assertTrue(o.up);
        assertEquals(200, o.statusCode);
    }

    @Test
    public void keyword_foundCaseInsensitive_orMissing() {
        assertTrue(MonitorChecker.checkHttp(base + "/ok", "HEALTHY", 5).up);
        CheckOutcome missing = MonitorChecker.checkHttp(base + "/ok", "maintenance", 5);
        assertFalse(missing.up);
        assertTrue(missing.message.contains("not found"));
    }

    @Test
    public void slowServer_timesOut() {
        CheckOutcome o = MonitorChecker.checkHttp(base + "/slow", null, 1);
        assertFalse(o.up);
        assertTrue(o.message.startsWith("Timed out"));
    }

    @Test
    public void unknownHost_isDown() {
        CheckOutcome o = MonitorChecker.checkHttp("http://does-not-exist.invalid/", null, 3);
        assertFalse(o.up);
    }

    @Test
    public void tcpPort_openAndClosed() throws Exception {
        try (ServerSocket open = new ServerSocket(0)) {
            assertTrue(MonitorChecker.checkPort("127.0.0.1", open.getLocalPort(), 3).up);
        }
        int closedPort;
        try (ServerSocket s = new ServerSocket(0)) { closedPort = s.getLocalPort(); }
        CheckOutcome closed = MonitorChecker.checkPort("127.0.0.1", closedPort, 3);
        assertFalse(closed.up);
    }

    @Test
    public void check_dispatchesByMonitorType() {
        Monitor m = new Monitor();
        m.type = Monitor.TYPE_KEYWORD;
        m.url = base + "/ok";
        m.keyword = "healthy";
        m.timeoutSec = 5;
        assertTrue(MonitorChecker.check(m).up);
    }
}
