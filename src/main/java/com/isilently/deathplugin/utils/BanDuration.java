package com.isilently.deathplugin.utils;

import java.time.DateTimeException;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BanDuration {
    private static final Pattern PART = Pattern.compile("(\\d+)([smhd])");

    private BanDuration() {
    }

    public static Date expiration(String value, Instant now) {
        if (value == null || now == null) {
            throw new IllegalArgumentException("Ban duration and current time must be provided.");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if ("0".equals(normalized) || "permanent".equals(normalized)) {
            return null;
        }

        long seconds = parseSeconds(normalized, value);
        try {
            return Date.from(now.plusSeconds(seconds));
        } catch (ArithmeticException | DateTimeException e) {
            throw new IllegalArgumentException("Ban duration is too long: " + value, e);
        }
    }

    public static long durationMillis(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Duration must be provided.");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if ("0".equals(normalized)) {
            return 0;
        }
        return Math.multiplyExact(parseSeconds(normalized, value), 1000);
    }

    private static long parseSeconds(String normalized, String original) {
        Matcher matcher = PART.matcher(normalized);
        long seconds = 0;
        int end = 0;
        while (matcher.find()) {
            if (matcher.start() != end) {
                throw new IllegalArgumentException("Invalid ban duration: " + original);
            }
            long amount = Long.parseLong(matcher.group(1));
            long unit = unitSeconds(matcher.group(2).charAt(0));
            try {
                seconds = Math.addExact(seconds, Math.multiplyExact(amount, unit));
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("Ban duration is too long: " + original, e);
            }
            end = matcher.end();
        }
        if (end != normalized.length() || end == 0 || seconds == 0) {
            throw new IllegalArgumentException("Invalid ban duration: " + original);
        }
        return seconds;
    }

    private static long unitSeconds(char unit) {
        switch (unit) {
            case 's':
                return 1;
            case 'm':
                return 60;
            case 'h':
                return 3600;
            case 'd':
                return 86400;
            default:
                throw new IllegalArgumentException("Unsupported duration unit: " + unit);
        }
    }
}
