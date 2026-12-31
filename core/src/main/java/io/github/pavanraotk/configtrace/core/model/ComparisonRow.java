package io.github.pavanraotk.configtrace.core.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * A property across every column: the base configuration and each selected profile, or, in an
 * independent file comparison, each selected file.
 *
 * @param key          canonical key
 * @param originalKeys spellings as written in the source files, for tooltips
 * @param sensitive    true if the value should be masked (FR-009)
 * @param base         base configuration cell; always Absent in an independent file comparison, which has no base
 * @param profiles     cells by profile name, or by file column label, in display order
 * @param statuses     comparison flags
 */
public record ComparisonRow(
        String key,
        Set<String> originalKeys,
        boolean sensitive,
        ComparisonCell base,
        Map<String, ComparisonCell> profiles,
        Set<ComparisonStatus> statuses) {

    public ComparisonRow {
        originalKeys = Set.copyOf(originalKeys);
        profiles = Collections.unmodifiableMap(new LinkedHashMap<>(profiles));
        statuses = statuses.isEmpty()
                ? Set.of()
                : Collections.unmodifiableSet(EnumSet.copyOf(statuses));
    }

    public ComparisonCell cell(String profile) {
        return profile == null ? base : profiles.get(profile);
    }

    public boolean has(ComparisonStatus status) {
        return statuses.contains(status);
    }

    public boolean hasOrigin(Origin origin) {
        return profiles.values().stream().anyMatch(cell -> cell.origin() == origin);
    }
}
