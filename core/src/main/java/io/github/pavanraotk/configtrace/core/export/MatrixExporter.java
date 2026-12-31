package io.github.pavanraotk.configtrace.core.export;

import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Renders matrix rows as Markdown or tab-separated text for the clipboard (FR-013).
 *
 * <p>Sensitive values are always masked, whatever the UI is currently revealing.
 */
public final class MatrixExporter {

    public enum Format {
        MARKDOWN,
        TSV
    }

    private MatrixExporter() {}

    /**
     * @param configurationRoot root to name in the header line
     * @param profiles          profile columns to include, in order
     * @param rows              rows to include, already filtered
     */
    public static String export(Format format, String configurationRoot, List<String> profiles, List<ComparisonRow> rows) {
        String note = "ConfigTrace: " + configurationRoot + " (values reflect supported local configuration files only)";
        return export(format, note, true, profiles, rows);
    }

    /**
     * Exports rows of either kind of comparison. Independent file comparisons have no Base column, and
     * their header line says which file each column label stands for.
     *
     * @param rows rows of {@code result} to include, already filtered
     */
    public static String export(Format format, ComparisonResult result, List<ComparisonRow> rows) {
        if (result.hasBase()) {
            return export(format, result.configurationRoot(), result.selectedProfiles(), rows);
        }
        String files = result.fileColumns().stream()
                .map(column -> column.label() + " = " + column.displayPath())
                .collect(Collectors.joining("; "));
        String note = "ConfigTrace: independent file comparison (values as declared in each file; no inheritance or"
                + " runtime overrides applied). " + files;
        return export(format, note.replaceAll("[\\t\\r\\n]", " "), false, result.columns(), rows);
    }

    private static String export(
            Format format, String note, boolean hasBase, List<String> columns, List<ComparisonRow> rows) {
        List<String> header = new ArrayList<>();
        header.add("Property");
        if (hasBase) {
            header.add("Base");
        }
        header.addAll(columns);
        header.add("Status");

        StringBuilder out = new StringBuilder();
        if (format == Format.MARKDOWN) {
            out.append(note).append("\n\n");
            appendMarkdownRow(out, header);
            appendMarkdownRow(out, header.stream().map(h -> "---").toList());
        } else {
            out.append(note).append('\n');
            appendTsvRow(out, header);
        }

        for (ComparisonRow row : rows) {
            List<String> cells = new ArrayList<>();
            cells.add(row.key());
            if (hasBase) {
                cells.add(CellText.value(row, row.base(), false));
            }
            for (String column : columns) {
                cells.add(CellText.valueWithOrigin(row, row.cell(column), false));
            }
            cells.add(CellText.statuses(row));
            if (format == Format.MARKDOWN) {
                appendMarkdownRow(out, cells);
            } else {
                appendTsvRow(out, cells);
            }
        }
        return out.toString();
    }

    private static void appendMarkdownRow(StringBuilder out, List<String> cells) {
        out.append('|');
        for (String cell : cells) {
            out.append(' ').append(cell.replace("\\", "\\\\").replace("|", "\\|").replaceAll("\\R", " ")).append(" |");
        }
        out.append('\n');
    }

    private static void appendTsvRow(StringBuilder out, List<String> cells) {
        out.append(String.join("\t", cells.stream().map(c -> c.replaceAll("[\\t\\r\\n]", " ")).toList())).append('\n');
    }
}
