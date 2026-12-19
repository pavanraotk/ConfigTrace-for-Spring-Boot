package io.github.pavanraotk.configtrace.intellij;

import io.github.pavanraotk.configtrace.core.model.ComparisonCell;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/** Columns: Property, Base, one per selected profile, Status (FR-005). */
final class MatrixTableModel extends AbstractTableModel {

    static final int KEY_COLUMN = 0;
    static final int BASE_COLUMN = 1;

    private List<ComparisonRow> rows = List.of();
    private List<String> profiles = List.of();

    void setResult(ComparisonResult result) {
        rows = result == null ? List.of() : result.rows();
        profiles = result == null ? List.of() : result.selectedProfiles();
        fireTableStructureChanged();
    }

    List<String> profiles() {
        return profiles;
    }

    ComparisonRow row(int modelRow) {
        return rows.get(modelRow);
    }

    boolean isStatusColumn(int column) {
        return column == getColumnCount() - 1;
    }

    /** Returns the profile for a value column: null for Base. Only valid for value columns. */
    String profileAt(int column) {
        return column == BASE_COLUMN ? null : profiles.get(column - 2);
    }

    boolean isValueColumn(int column) {
        return column >= BASE_COLUMN && !isStatusColumn(column);
    }

    ComparisonCell cellAt(int modelRow, int column) {
        return isValueColumn(column) ? rows.get(modelRow).cell(profileAt(column)) : null;
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return profiles.size() + 3;
    }

    @Override
    public String getColumnName(int column) {
        if (column == KEY_COLUMN) {
            return "Property";
        }
        if (isStatusColumn(column)) {
            return "Status";
        }
        return column == BASE_COLUMN ? "Base" : profiles.get(column - 2);
    }

    /** Returns the row itself; the renderer decides what to show, so values never leak via toString. */
    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        return rows.get(rowIndex);
    }
}
