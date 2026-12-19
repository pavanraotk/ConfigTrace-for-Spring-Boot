package io.github.pavanraotk.configtrace.core.model;

import java.util.List;

/**
 * Output of an analysis.
 *
 * @param configurationRoot  the analysed configuration root
 * @param discoveredProfiles every profile found, sorted
 * @param selectedProfiles   profiles shown in the matrix, in display order
 * @param rows               matrix rows, sorted by key
 * @param diagnostics        problems and limitations
 * @param complete           false if any limitation means the results are not authoritative
 */
public record ComparisonResult(
        String configurationRoot,
        List<String> discoveredProfiles,
        List<String> selectedProfiles,
        List<ComparisonRow> rows,
        List<Diagnostic> diagnostics,
        boolean complete) {

    public ComparisonResult {
        discoveredProfiles = List.copyOf(discoveredProfiles);
        selectedProfiles = List.copyOf(selectedProfiles);
        rows = List.copyOf(rows);
        diagnostics = List.copyOf(diagnostics);
    }

    public long count(ComparisonStatus status) {
        return rows.stream().filter(row -> row.has(status)).count();
    }
}
