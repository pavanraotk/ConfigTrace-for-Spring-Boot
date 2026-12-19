package io.github.pavanraotk.configtrace.core.export;

import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import java.util.ArrayList;
import java.util.List;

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
        List<String> header = new ArrayList<>();
        header.add("Property");
        header.add("Base");
        header.addAll(profiles);
        header.add("Status");

        StringBuilder out = new StringBuilder();
        String note = "ConfigTrace: " + configurationRoot + " (values reflect supported local configuration files only)";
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
            cells.add(CellText.value(row, row.base(), false));
            for (String profile : profiles) {
                cells.add(CellText.valueWithOrigin(row, row.cell(profile), false));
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
