package io.github.pavanraotk.configtrace.core;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Default names and validation for the columns of an independent file comparison (CT-103).
 *
 * <p>Labels are display text only. They are never interpreted as Spring profiles.
 */
public final class ColumnLabels {

    /** Names of the fixed matrix columns, which a label must not repeat. */
    private static final List<String> RESERVED = List.of("Property", "Status");

    private ColumnLabels() {}

    /** Trims a label and collapses whitespace, including tabs and line breaks. */
    public static String clean(String label) {
        return label == null ? "" : label.strip().replaceAll("\\s+", " ");
    }

    /** Returns why a label can't be used next to {@code others}, or null if it can. */
    public static String problem(String label, Collection<String> others) {
        String cleaned = clean(label);
        if (cleaned.isEmpty()) {
            return "Column name must not be blank";
        }
        if (RESERVED.stream().anyMatch(cleaned::equalsIgnoreCase)) {
            return "Column name '" + cleaned + "' is already used by the matrix";
        }
        // Labels that differ only in case or spacing are too easy to confuse.
        if (others.stream().anyMatch(other -> clean(other).equalsIgnoreCase(cleaned))) {
            return "Column name '" + cleaned + "' is used more than once";
        }
        return null;
    }

    /**
     * Suggests a unique label from a file's location: {@code src/main/resources/application.yml} gives
     * {@code Main}, {@code componenttest/src/test/resources/application.yml} gives
     * {@code componenttest Test}, and {@code config/limits.yml} gives {@code limits}.
     *
     * @param path     path relative to the project where possible, with {@code /} separators
     * @param existing labels already in use
     */
    public static String suggest(String path, Collection<String> existing) {
        String[] segments = path.split("/");
        String fileName = segments[segments.length - 1];
        int dot = fileName.lastIndexOf('.');
        String stem = clean(dot > 0 ? fileName.substring(0, dot) : fileName);
        String place = clean(place(segments));

        String preferred = stem.equalsIgnoreCase("application") && !place.isEmpty() ? place : stem;
        if (problem(preferred, existing) == null) {
            return preferred;
        }
        String detailed = place.isEmpty() || preferred.equals(place) ? preferred : preferred + " (" + place + ")";
        if (detailed.isEmpty()) {
            detailed = "File";
        }
        String candidate = detailed;
        for (int i = 2; problem(candidate, existing) != null; i++) {
            candidate = detailed + " " + i;
        }
        return candidate;
    }

    /** Module and source set for a {@code src/<source set>/} layout, otherwise the parent folder. */
    private static String place(String[] segments) {
        for (int i = segments.length - 3; i >= 0; i--) {
            if (segments[i].equals("src")) {
                String sourceSet = humanise(segments[i + 1]);
                return i == 0 ? sourceSet : segments[i - 1] + " " + sourceSet;
            }
        }
        return segments.length > 1 ? segments[segments.length - 2] : "";
    }

    /** {@code integrationTest} becomes {@code Integration Test}. */
    private static String humanise(String name) {
        String spaced = name.replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ");
        return spaced.isEmpty() ? spaced : spaced.substring(0, 1).toUpperCase(Locale.ROOT) + spaced.substring(1);
    }
}
