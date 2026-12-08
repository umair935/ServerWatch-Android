package com.serverwatch.app.util;

import java.util.List;

/** Builds RFC 4180 style CSV text (pure Java, unit tested). */
public final class CsvBuilder {

    private final StringBuilder sb = new StringBuilder();

    public CsvBuilder row(Object... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(escape(cells[i] == null ? "" : String.valueOf(cells[i])));
        }
        sb.append("\r\n");
        return this;
    }

    public CsvBuilder rows(List<Object[]> rows) {
        for (Object[] r : rows) row(r);
        return this;
    }

    public CsvBuilder blank() {
        sb.append("\r\n");
        return this;
    }

    public static String escape(String value) {
        // Neutralise spreadsheet formula injection (=, +, -, @ at the start).
        if (!value.isEmpty() && "=+-@".indexOf(value.charAt(0)) >= 0 && !value.matches("-?\\d+(\\.\\d+)?")) {
            value = "'" + value;
        }
        boolean quote = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String v = value.replace("\"", "\"\"");
        return quote ? "\"" + v + "\"" : v;
    }

    @Override
    public String toString() {
        return sb.toString();
    }
}
