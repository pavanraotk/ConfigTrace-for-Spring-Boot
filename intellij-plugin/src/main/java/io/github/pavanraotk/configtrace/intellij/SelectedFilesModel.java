package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.util.ui.EditableModel;
import io.github.pavanraotk.configtrace.core.ColumnLabels;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.table.AbstractTableModel;

/** Editable list of files for manual comparison (CT-102, CT-103). Row order is column order. */
final class SelectedFilesModel extends AbstractTableModel implements EditableModel {

    static final int FILE_COLUMN = 0;
    static final int LABEL_COLUMN = 1;

    /** @param identity resolved path of the physical file, used to detect duplicates */
    private record Row(String url, String displayPath, String identity, boolean found, String label) {}

    private final Project project;
    private final List<Row> rows = new ArrayList<>();

    SelectedFilesModel(Project project, List<SelectedFile> files) {
        this.project = project;
        for (SelectedFile file : files) {
            VirtualFile found = VirtualFileManager.getInstance().findFileByUrl(file.url());
            rows.add(new Row(file.url(), ConfigFileCollector.displayPath(project, file.url()),
                    found == null ? file.url() : identity(found), found != null, file.label()));
        }
    }

    /** Adds files with suggested names. Returns how many were skipped because they are already listed. */
    int add(List<VirtualFile> files) {
        Set<String> known = new HashSet<>();
        rows.forEach(row -> known.add(row.identity()));
        int skipped = 0;
        for (VirtualFile file : files) {
            if (!known.add(identity(file))) {
                skipped++;
                continue;
            }
            String displayPath = ConfigFileCollector.displayPath(project, file.getUrl());
            rows.add(new Row(file.getUrl(), displayPath, identity(file), true,
                    ColumnLabels.suggest(displayPath, labels())));
            fireTableRowsInserted(rows.size() - 1, rows.size() - 1);
        }
        return skipped;
    }

    /** Symbolic links resolve to their target, so one physical file has one identity. */
    private static String identity(VirtualFile file) {
        VirtualFile canonical = file.getCanonicalFile();
        return (canonical == null ? file : canonical).getUrl();
    }

    /** Returns why the names can't be used, or null if they can. */
    String problem() {
        List<String> seen = new ArrayList<>();
        for (Row row : rows) {
            String problem = ColumnLabels.problem(row.label(), seen);
            if (problem != null) {
                return problem;
            }
            seen.add(row.label());
        }
        return null;
    }

    List<SelectedFile> files() {
        return rows.stream().map(row -> new SelectedFile(row.url(), ColumnLabels.clean(row.label()))).toList();
    }

    boolean isFound(int row) {
        return rows.get(row).found();
    }

    String fullPath(int row) {
        return ConfigFileCollector.fullPath(rows.get(row).url());
    }

    private List<String> labels() {
        return rows.stream().map(Row::label).toList();
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return 2;
    }

    @Override
    public String getColumnName(int column) {
        return column == FILE_COLUMN ? "File" : "Column name";
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Row row = rows.get(rowIndex);
        if (columnIndex == LABEL_COLUMN) {
            return row.label();
        }
        return row.found() ? row.displayPath() : row.displayPath() + " (not found)";
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return columnIndex == LABEL_COLUMN;
    }

    @Override
    public void setValueAt(Object value, int rowIndex, int columnIndex) {
        Row row = rows.get(rowIndex);
        rows.set(rowIndex, new Row(row.url(), row.displayPath(), row.identity(), row.found(), String.valueOf(value)));
        fireTableCellUpdated(rowIndex, columnIndex);
    }

    @Override
    public void addRow() {
        throw new UnsupportedOperationException("Files are added with the file chooser");
    }

    @Override
    public void removeRow(int index) {
        rows.remove(index);
        fireTableRowsDeleted(index, index);
    }

    @Override
    public void exchangeRows(int oldIndex, int newIndex) {
        Collections.swap(rows, oldIndex, newIndex);
        fireTableRowsUpdated(Math.min(oldIndex, newIndex), Math.max(oldIndex, newIndex));
    }

    @Override
    public boolean canExchangeRows(int oldIndex, int newIndex) {
        return newIndex >= 0 && newIndex < rows.size();
    }
}
