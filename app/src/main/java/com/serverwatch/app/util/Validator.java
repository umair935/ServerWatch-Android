package com.serverwatch.app.util;

import android.util.Patterns;

public final class Validator {

    private Validator() { }

    public static boolean isValidEmail(String email) {
        return email != null && Patterns.EMAIL_ADDRESS.matcher(email).matches();
    }

    /** At least 8 characters with at least one letter and one digit. */
    public static boolean isStrongPassword(String pw) {
        if (pw == null || pw.length() < 8) return false;
        boolean letter = false, digit = false;
        for (char ch : pw.toCharArray()) {
            if (Character.isLetter(ch)) letter = true;
            else if (Character.isDigit(ch)) digit = true;
        }
        return letter && digit;
    }

    /** Parses a whole number, returning -1 when the text is empty or not a number. */
    public static int parseIntOrNeg(String s) {
        if (s == null || s.trim().isEmpty()) return -1;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
