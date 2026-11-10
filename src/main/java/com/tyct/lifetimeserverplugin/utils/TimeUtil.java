package com.tyct.lifetimeserverplugin.utils;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TimeUtil {
    private static final Pattern DURATION_PATTERN = Pattern.compile("(\\d+)\\s*([dhms])", Pattern.CASE_INSENSITIVE);

    public static Duration parseDuration(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("The time argument can't be empty.");
        }

        String trimmed = input.trim().toLowerCase();
        
        if (trimmed.equals("now") || trimmed.equals("0") || trimmed.equals("0s")) {
            return Duration.ZERO;
        }

        Duration duration = Duration.ZERO;
        Matcher matcher = DURATION_PATTERN.matcher(trimmed);
        boolean matched = false;

        while (matcher.find()) {
            matched = true;
            long amount = Long.parseLong(matcher.group(1));
            String unit = matcher.group(2);

            switch (unit) {
                case "d" -> duration = duration.plusDays(amount);
                case "h" -> duration = duration.plusHours(amount);
                case "m" -> duration = duration.plusMinutes(amount);
                case "s" -> duration = duration.plusSeconds(amount);
            }
        }

        if (!matched) {
            throw new IllegalArgumentException("Invalid Time Format: " + input);
        }

        return duration;
    }
}

