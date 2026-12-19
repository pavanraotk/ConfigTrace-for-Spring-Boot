package io.github.pavanraotk.configtrace.core;

import java.util.List;
import java.util.Locale;

/**
 * Best-effort detection of keys whose values should be masked (FR-009).
 *
 * <p>Masking is a safeguard, not a guarantee: it cannot detect every possible secret.
 */
public final class SensitiveKeyDetector {

    /** Text shown in place of a masked value. */
    public static final String MASK = "******";

    /** Patterns in canonical form, so {@code api_key} is covered by {@code api-key}. */
    private static final List<String> DEFAULT_PATTERNS = List.of(
            "password",
            "passwd",
            "secret",
            "token",
            "credential",
            "api-key",
            "private-key",
            "client-secret",
            "access-key");

    private final List<String> patterns;

    public SensitiveKeyDetector() {
        this(DEFAULT_PATTERNS);
    }

    public SensitiveKeyDetector(List<String> patterns) {
        this.patterns = patterns.stream().map(p -> KeyNormalizer.canonicalize(p).toLowerCase(Locale.ROOT)).toList();
    }

    /** Returns true if the key looks like it holds a sensitive value. */
    public boolean isSensitive(String key) {
        // Lower-case everything, including bracketed map keys such as [X-Api-Key].
        String normalised = KeyNormalizer.canonicalize(key).toLowerCase(Locale.ROOT).replace('_', '-');
        return patterns.stream().anyMatch(normalised::contains);
    }
}
