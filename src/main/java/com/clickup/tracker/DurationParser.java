package com.clickup.tracker;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DurationParser {
    private static final Pattern P = Pattern.compile(
            "(?:(\\d+)\\s*h)?\\s*(?:(\\d+)\\s*m)?\\s*(?:(\\d+)\\s*s)?",
            Pattern.CASE_INSENSITIVE);

    /** Accepts "1h 30m", "45m", "90", "2h", "1h30m15s". Bare number = minutes. */
    public static long parseToMillis(String input) {
        if (input == null) throw new IllegalArgumentException("Empty duration");
        String s = input.trim().toLowerCase();
        if (s.isEmpty()) throw new IllegalArgumentException("Empty duration");

        if (s.matches("\\d+")) {
            return Long.parseLong(s) * 60_000L;
        }
        Matcher m = P.matcher(s);
        if (!m.matches()) throw new IllegalArgumentException("Invalid duration: " + input);
        long h = m.group(1) != null ? Long.parseLong(m.group(1)) : 0;
        long mi = m.group(2) != null ? Long.parseLong(m.group(2)) : 0;
        long se = m.group(3) != null ? Long.parseLong(m.group(3)) : 0;
        long total = h * 3600_000L + mi * 60_000L + se * 1000L;
        if (total <= 0) throw new IllegalArgumentException("Duration must be > 0");
        return total;
    }
}
