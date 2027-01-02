package io.github.pavanraotk.configtrace.intellij;

import io.github.pavanraotk.configtrace.core.model.ComparisonCell;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.FileColumn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/** Columns: Property, Base (profiles only), one per selected profile or file, Status (FR-005, CT-103). */
final class MatrixTableModel extends AbstractTableModel {

    static final int KEY_COLUMN = 0;
    private static final int FIRST_VALUE_COLUMN = 1;

    private static final List<String> BASE_ONLY = Collections.singletonList(null);

    private List<ComparisonRow> rows = List.of();
    /** Value columns in order; null stands for Base, as in {@link ComparisonRow#cell}. */
    private List<String> valueColumns = BASE_ONLY;
    private List<FileColumn> files = List.of();

    void setResult(ComparisonResult result) {
        rows = result == null ? List.of() : result.rows();
        files = result == null ? List.of() : result.fileColumns();
        valueColumns = new ArrayList<>(result == null || result.hasBase() ? BASE_ONLY : List.of());
        if (result != null) {
            valueColumns.addAll(result.columns());
        }
        fireTableStructureChanged();
    }

    ComparisonRow row(int modelRow) {
        return rows.get(modelRow);
    }

    boolean isStatusColumn(int column) {
        return column == getColumnCount() - 1;
    }

    /** Returns the file shown in a column, or null if the column does not stand for one selected file. */
    FileColumn fileAt(int column) {
        return isValueColumn(column) && !files.isEmpty() ? files.get(column - FIRST_VALUE_COLUMN) : null;
    }

    boolean isValueColumn(int column) {
        return column >= FIRST_VALUE_COLUMN && !isStatusColumn(column);
    }

    /** Returns a row's cell in a column, or null if the column does not hold values. */
    ComparisonCell cell(ComparisonRow row, int column) {
        return isValueColumn(column) ? row.cell(valueColumns.get(column - FIRST_VALUE_COLUMN)) : null;
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return valueColumns.size() + 2;
    }

    @Override
    public String getColumnName(int column) {
        if (column == KEY_COLUMN) {
            return "Property";
        }
        if (isStatusColumn(column)) {
            return "Status";
        }
        String name = valueColumns.get(column - FIRST_VALUE_COLUMN);
        return name == null ? "Base" : name;
    }

    /** Returns the row itself; the renderer decides what to show, so values never leak via toString. */
    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        return rows.get(rowIndex);
    }
}
