package io.github.pavanraotk.configtrace.intellij;

import com.intellij.ui.JBColor;
import com.intellij.util.ui.UIUtil;
import io.github.pavanraotk.configtrace.core.export.CellText;
import io.github.pavanraotk.configtrace.core.model.ComparisonCell;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import io.github.pavanraotk.configtrace.core.model.Origin;
import io.github.pavanraotk.configtrace.core.model.FileColumn;
import java.awt.Component;
import java.awt.Font;
import java.util.Set;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Renders matrix cells in both views. Every state has a text label, so colour is never the only signal
 * (PRD section 9, NFR-006).
 */
final class MatrixCellRenderer extends DefaultTableCellRenderer {

    private static final JBColor DIFFERENT = new JBColor(0xFFF1D6, 0x4A3F26);
    private static final JBColor WARNING = new JBColor(0xC7222D, 0xFF6B68);

    static final String MASKED_SUFFIX = "  [masked]";

    private final MatrixTableModel model;
    private final Set<String> revealedKeys;

    /** @param model describes the columns; the tree view shares them with the flat table */
    MatrixCellRenderer(MatrixTableModel model, Set<String> revealedKeys) {
        this.model = model;
        this.revealedKeys = revealedKeys;
        // Show values as text: Swing would otherwise render one that starts with <html>, and load its images.
        putClientProperty("html.disable", Boolean.TRUE);
    }

    @Override
    public Component getTableCellRendererComponent(
            JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
        super.getTableCellRendererComponent(table, "", isSelected, hasFocus, row, column);
        int modelColumn = table.convertColumnIndexToModel(column);
        ComparisonRow matrixRow = (ComparisonRow) value;

        setFont(table.getFont());
        setToolTipText(null);
        if (matrixRow == null) { // a group in the tree view has no values of its own
            if (!isSelected) {
                setForeground(table.getForeground());
                setBackground(table.getBackground());
            }
            return this;
        }
        if (!isSelected) {
            setForeground(table.getForeground());
            setBackground(matrixRow.has(ComparisonStatus.DIFFERENT) ? DIFFERENT : table.getBackground());
        }

        if (modelColumn == MatrixTableModel.KEY_COLUMN) {
            setText(matrixRow.key() + (matrixRow.sensitive() ? MASKED_SUFFIX : ""));
            setToolTipText(spellings(matrixRow));
        } else if (model.isStatusColumn(modelColumn)) {
            setText(CellText.statuses(matrixRow));
        } else {
            ComparisonCell cell = model.cell(matrixRow, modelColumn);
            boolean reveal = revealedKeys.contains(matrixRow.key());
            setText(CellText.valueWithOrigin(matrixRow, cell, reveal));
            if (!isSelected) {
                if (cell.origin() == Origin.INHERITED || cell.origin() == Origin.ABSENT) {
                    setForeground(UIUtil.getContextHelpForeground());
                } else if (cell.origin() == Origin.UNSUPPORTED) {
                    setForeground(WARNING);
                }
            }
            if (cell.origin() == Origin.ABSENT) {
                setFont(table.getFont().deriveFont(Font.ITALIC));
            }
            if (cell.source() != null) {
                // Selected files can share a name, so show where each one is (CT-103).
                FileColumn file = model.fileAt(modelColumn);
                String shown = file == null ? fileName(cell.source().filePath()) : file.displayPath();
                setToolTipText(cell.origin().label() + ": " + shown + ":" + cell.source().line());
            }
        }
        return this;
    }

    /** Says how the files spell a key, or returns null if they all use its canonical form. */
    static String spellings(ComparisonRow row) {
        boolean canonicalOnly = row.originalKeys().size() == 1 && row.originalKeys().contains(row.key());
        return canonicalOnly ? null : "Written as: " + String.join(", ", row.originalKeys());
    }

    private static String fileName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
