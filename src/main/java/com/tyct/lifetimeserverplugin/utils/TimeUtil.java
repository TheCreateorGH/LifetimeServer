package com.tyct.lifetimeserverplugin.utils;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TimeUtil {
    private static final Pattern DURATION_PATTERN = Pattern.compile(
            "(\\d+)(d|days?|h|hours?|m|minutes?|s|seconds?)",
            Pattern.CASE_INSENSITIVE);

    public static Duration parseDuration(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("The time argument can't be empty.");
        }

        String trimmed = input.trim().toLowerCase();
        
        if (trimmed.equals("now") || trimmed.equals("0") || trimmed.equals("0s")) {
            return Duration.ZERO;
        }

        Duration duration = Duration.ZERO;
        Matcher matcher = DURATION_PATTERN.matcher(trimmed.replaceAll("\\s+", ""));
        boolean matched = false;
        int end = 0;

        while (matcher.find()) {
            matched = true;
            if (matcher.start() != end) {
                throw new IllegalArgumentException("Invalid Time Format: " + input);
            }
            end = matcher.end();
            long amount = Long.parseLong(matcher.group(1));
            String unit = matcher.group(2);

            switch (unit) {
                case "d", "day", "days" -> duration = duration.plusDays(amount);
                case "h", "hour", "hours" -> duration = duration.plusHours(amount);
                case "m", "minute", "minutes" -> duration = duration.plusMinutes(amount);
                case "s", "second", "seconds" -> duration = duration.plusSeconds(amount);
            }
        }

        if (!matched || end != trimmed.replaceAll("\\s+", "").length()) {
            throw new IllegalArgumentException("Invalid Time Format: " + input);
        }

        return duration;
    }
}

