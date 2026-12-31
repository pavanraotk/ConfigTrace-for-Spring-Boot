package io.github.pavanraotk.configtrace.core.model;

import java.util.List;

/**
 * Output of an analysis.
 *
 * @param mode               how the columns relate to each other
 * @param configurationRoot  the analysed configuration root, or null in an independent file comparison
 * @param discoveredProfiles every profile found, sorted
 * @param selectedProfiles   profiles shown in the matrix, in display order
 * @param fileColumns        the compared files, in display order; empty unless comparing independent files
 * @param rows               matrix rows, sorted by key
 * @param diagnostics        problems and limitations
 * @param complete           false if any limitation means the results are not authoritative
 */
public record ComparisonResult(
        ComparisonMode mode,
        String configurationRoot,
        List<String> discoveredProfiles,
        List<String> selectedProfiles,
        List<FileColumn> fileColumns,
        List<ComparisonRow> rows,
        List<Diagnostic> diagnostics,
        boolean complete) {

    public ComparisonResult {
        discoveredProfiles = List.copyOf(discoveredProfiles);
        selectedProfiles = List.copyOf(selectedProfiles);
        fileColumns = List.copyOf(fileColumns);
        rows = List.copyOf(rows);
        diagnostics = List.copyOf(diagnostics);
    }

    public static ComparisonResult ofProfiles(
            String configurationRoot,
            List<String> discoveredProfiles,
            List<String> selectedProfiles,
            List<ComparisonRow> rows,
            List<Diagnostic> diagnostics,
            boolean complete) {
        return new ComparisonResult(ComparisonMode.PROFILES, configurationRoot, discoveredProfiles, selectedProfiles,
                List.of(), rows, diagnostics, complete);
    }

    public static ComparisonResult ofFiles(
            List<FileColumn> fileColumns, List<ComparisonRow> rows, List<Diagnostic> diagnostics, boolean complete) {
        return new ComparisonResult(ComparisonMode.INDEPENDENT_FILES, null, List.of(), List.of(),
                fileColumns, rows, diagnostics, complete);
    }

    /** Returns true if there is a Base column that the other columns inherit from. */
    public boolean hasBase() {
        return mode == ComparisonMode.PROFILES;
    }

    /** Names of the value columns after Base, as used by {@link ComparisonRow#cell}. */
    public List<String> columns() {
        return hasBase() ? selectedProfiles : fileColumns.stream().map(FileColumn::label).toList();
    }

    public long count(ComparisonStatus status) {
        return rows.stream().filter(row -> row.has(status)).count();
    }
}
