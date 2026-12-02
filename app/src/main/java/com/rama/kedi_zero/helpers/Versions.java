package com.rama.kedi_zero.helpers;

import java.util.Locale;

/** Version label comparison. Versions are compared as text, not ordered. */
public final class Versions {
    private Versions() {
    }

    /**
     * Lower-cases and drops everything before the first digit, so "v1.2", "release-1.2" and
     * "1.2" all match. A label without any digit is only trimmed.
     */
    public static String norm(String v) {
        String s = v == null ? "" : v.trim().toLowerCase(Locale.ROOT);
        int i = 0;
        while (i < s.length() && !Character.isDigit(s.charAt(i))) i++;
        return i < s.length() ? s.substring(i) : s;
    }

    public static boolean same(String a, String b) {
        String x = norm(a);
        return !x.isEmpty() && x.equals(norm(b));
    }
}
