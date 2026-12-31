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
 * Renders matrix cells. Every state has a text label, so colour is never the only signal
 * (PRD section 9, NFR-006).
 */
final class MatrixCellRenderer extends DefaultTableCellRenderer {

    private static final JBColor DIFFERENT = new JBColor(0xFFF1D6, 0x4A3F26);
    private static final JBColor WARNING = new JBColor(0xC7222D, 0xFF6B68);

    private final Set<String> revealedKeys;

    MatrixCellRenderer(Set<String> revealedKeys) {
        this.revealedKeys = revealedKeys;
        // Show values as text: Swing would otherwise render one that starts with <html>, and load its images.
        putClientProperty("html.disable", Boolean.TRUE);
    }

    @Override
    public Component getTableCellRendererComponent(
            JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
        super.getTableCellRendererComponent(table, "", isSelected, hasFocus, row, column);
        MatrixTableModel model = (MatrixTableModel) table.getModel();
        int modelColumn = table.convertColumnIndexToModel(column);
        ComparisonRow matrixRow = (ComparisonRow) value;

        setFont(table.getFont());
        setToolTipText(null);
        if (!isSelected) {
            setForeground(table.getForeground());
            setBackground(matrixRow.has(ComparisonStatus.DIFFERENT) ? DIFFERENT : table.getBackground());
        }

        if (modelColumn == MatrixTableModel.KEY_COLUMN) {
            setText(matrixRow.key() + (matrixRow.sensitive() ? "  [masked]" : ""));
            if (matrixRow.originalKeys().size() > 1 || !matrixRow.originalKeys().contains(matrixRow.key())) {
                setToolTipText("Written as: " + String.join(", ", matrixRow.originalKeys()));
            }
        } else if (model.isStatusColumn(modelColumn)) {
            setText(CellText.statuses(matrixRow));
        } else {
            ComparisonCell cell = model.cellAt(table.convertRowIndexToModel(row), modelColumn);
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

    private static String fileName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
