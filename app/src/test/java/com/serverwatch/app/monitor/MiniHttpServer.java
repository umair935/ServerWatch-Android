package com.serverwatch.app.monitor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A tiny HTTP/1.1 server for unit tests, built only on java.net so it works on the
 * Android unit-test classpath (where com.sun.net.httpserver is not available).
 */
final class MiniHttpServer implements AutoCloseable {

    /** One canned response. */
    static final class Route {
        final int code;
        final String body;
        final String location;
        final long delayMs;

        Route(int code, String body, String location, long delayMs) {
            this.code = code;
            this.body = body;
            this.location = location;
            this.delayMs = delayMs;
        }
    }

    private final ServerSocket server;
    private final Map<String, Route> routes = new ConcurrentHashMap<>();
    private final Thread acceptThread;
    private volatile boolean running = true;

    MiniHttpServer() throws IOException {
        server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        acceptThread = new Thread(this::acceptLoop, "mini-http");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    MiniHttpServer route(String path, int code, String body) {
        routes.put(path, new Route(code, body, null, 0));
        return this;
    }

    MiniHttpServer redirect(String path, String location) {
        routes.put(path, new Route(301, "", location, 0));
        return this;
    }

    MiniHttpServer slow(String path, long delayMs) {
        routes.put(path, new Route(200, "late", null, delayMs));
        return this;
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getLocalPort();
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket s = server.accept();
                Thread t = new Thread(() -> handle(s), "mini-http-conn");
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                if (!running) return;
            }
        }
    }

    private void handle(Socket s) {
        try (Socket socket = s) {
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            String requestLine = in.readLine();
            if (requestLine == null) return;
            String line;
            while ((line = in.readLine()) != null && !line.isEmpty()) { /* skip headers */ }

            String path = requestLine.split(" ")[1];
            Route r = routes.get(path);
            if (r == null) r = new Route(404, "not found", null, 0);
            if (r.delayMs > 0) Thread.sleep(r.delayMs);

            byte[] body = r.body.getBytes(StandardCharsets.UTF_8);
            StringBuilder head = new StringBuilder()
                    .append("HTTP/1.1 ").append(r.code).append(' ').append(reason(r.code)).append("\r\n")
                    .append("Content-Type: text/plain; charset=utf-8\r\n")
                    .append("Content-Length: ").append(body.length).append("\r\n")
                    .append("Connection: close\r\n");
            if (r.location != null) head.append("Location: ").append(r.location).append("\r\n");
            head.append("\r\n");

            OutputStream out = socket.getOutputStream();
            out.write(head.toString().getBytes(StandardCharsets.US_ASCII));
            out.write(body);
            out.flush();
        } catch (IOException | InterruptedException ignored) {
            // client went away (e.g. timeout test) – nothing to do
        }
    }

    private static String reason(int code) {
        switch (code) {
            case 200: return "OK";
            case 301: return "Moved Permanently";
            case 404: return "Not Found";
            case 503: return "Service Unavailable";
            default: return "Status";
        }
    }

    @Override
    public void close() throws IOException {
        running = false;
        server.close();
    }
}
