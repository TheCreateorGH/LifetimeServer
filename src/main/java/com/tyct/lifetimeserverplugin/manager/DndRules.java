package com.tyct.lifetimeserverplugin.manager;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class DndRules {
    public static final int MAX_ALIASES = 10;
    public static final int MAX_ALIAS_LENGTH = 32;
    public static final long NOTICE_COOLDOWN_NANOS = TimeUnit.SECONDS.toNanos(5);

    private DndRules() {
    }

    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim();
        return normalized.replaceAll("\\s+", " ");
    }

    public static boolean matches(String message, String candidate) {
        String normalizedMessage = normalize(message);
        String normalizedCandidate = normalize(candidate);
        if (normalizedMessage.isEmpty() || normalizedCandidate.isEmpty()) {
            return false;
        }
        return (" " + normalizedMessage + " ").contains(" " + normalizedCandidate + " ");
    }

    public static AliasValidation validateAlias(String alias, Collection<String> aliases) {
        if (alias == null) {
            return AliasValidation.EMPTY;
        }
        String trimmed = alias.trim();
        if (trimmed.isEmpty() || normalize(trimmed).isEmpty()) {
            return AliasValidation.EMPTY;
        }
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_ALIAS_LENGTH) {
            return AliasValidation.TOO_LONG;
        }
        if (aliases.stream().anyMatch(existing ->
                normalize(existing).equals(normalize(trimmed)))) {
            return AliasValidation.DUPLICATE;
        }
        if (aliases.size() >= MAX_ALIASES) {
            return AliasValidation.LIMIT_REACHED;
        }
        return AliasValidation.VALID;
    }

    public static boolean isCoolingDown(long lastNoticeNanos, long nowNanos) {
        return nowNanos - lastNoticeNanos < NOTICE_COOLDOWN_NANOS;
    }

    public enum AliasValidation {
        VALID,
        EMPTY,
        TOO_LONG,
        LIMIT_REACHED,
        DUPLICATE
    }
}
