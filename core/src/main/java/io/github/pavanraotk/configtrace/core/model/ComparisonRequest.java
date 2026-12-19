package io.github.pavanraotk.configtrace.core.model;

import java.util.List;
import java.util.Set;

/**
 * Input to an analysis.
 *
 * @param configurationRoot the single configuration root being analysed (FR-001), for display
 * @param files             configuration files found in that root
 * @param selectedProfiles  profiles to compare, in display order; empty means all discovered profiles
 * @param excludedProfiles  profiles to leave out (US-010), applied after {@code selectedProfiles}; names that
 *                          were not discovered are ignored, so a stale exclusion after a refresh is harmless
 */
public record ComparisonRequest(
        String configurationRoot,
        List<ConfigurationFile> files,
        List<String> selectedProfiles,
        Set<String> excludedProfiles) {

    public ComparisonRequest {
        files = List.copyOf(files);
        selectedProfiles = List.copyOf(selectedProfiles);
        excludedProfiles = Set.copyOf(excludedProfiles);
    }

    public ComparisonRequest(String configurationRoot, List<ConfigurationFile> files, List<String> selectedProfiles) {
        this(configurationRoot, files, selectedProfiles, Set.of());
    }

    public static ComparisonRequest allProfiles(String configurationRoot, List<ConfigurationFile> files) {
        return new ComparisonRequest(configurationRoot, files, List.of(), Set.of());
    }

    /** Compares every discovered profile except {@code excluded}, so profiles added later are included by default. */
    public static ComparisonRequest excluding(String configurationRoot, List<ConfigurationFile> files, Set<String> excluded) {
        return new ComparisonRequest(configurationRoot, files, List.of(), excluded);
    }
}
