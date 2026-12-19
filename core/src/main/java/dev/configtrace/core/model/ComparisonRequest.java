package dev.configtrace.core.model;

import java.util.List;

/**
 * Input to an analysis.
 *
 * @param configurationRoot the single configuration root being analysed (FR-001), for display
 * @param files             configuration files found in that root
 * @param selectedProfiles  profiles to compare, in display order; empty means all discovered profiles
 */
public record ComparisonRequest(String configurationRoot, List<ConfigurationFile> files, List<String> selectedProfiles) {

    public ComparisonRequest {
        files = List.copyOf(files);
        selectedProfiles = List.copyOf(selectedProfiles);
    }

    public static ComparisonRequest allProfiles(String configurationRoot, List<ConfigurationFile> files) {
        return new ComparisonRequest(configurationRoot, files, List.of());
    }
}
