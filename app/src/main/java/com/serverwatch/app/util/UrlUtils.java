package com.serverwatch.app.util;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/** Pure-Java URL / host validation (unit tested). */
public final class UrlUtils {

    private static final Pattern HOSTNAME = Pattern.compile(
            "^(?=.{1,253}$)([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)(\\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*$");
    private static final Pattern IPV4 = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:]+$");

    private UrlUtils() { }

    /** Adds https:// when the user typed only a domain. */
    public static String normalizeUrl(String input) {
        if (input == null) return "";
        String s = input.trim();
        if (s.isEmpty()) return s;
        if (!s.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) s = "https://" + s;
        return s;
    }

    /** True for http(s) URLs with a valid host. */
    public static boolean isValidHttpUrl(String url) {
        try {
            URI u = new URI(url);
            String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) return false;
            String host = u.getHost();
            return host != null && isValidHost(host.replace("[", "").replace("]", ""));
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isValidHost(String host) {
        if (host == null) return false;
        String h = host.trim();
        if (h.isEmpty()) return false;
        if (IPV4.matcher(h).matches()) return true;
        if (h.contains(":")) return IPV6.matcher(h).matches();
        if (h.matches("[0-9.]+")) return false; // looks like a broken IPv4
        return HOSTNAME.matcher(h).matches();
    }

    public static boolean isValidPort(int port) {
        return port >= 1 && port <= 65535;
    }

    public static boolean isHttps(String url) {
        return url != null && url.trim().toLowerCase(Locale.ROOT).startsWith("https://");
    }
}
