package io.github.pavanraotk.configtrace.intellij;

import com.intellij.ui.ColoredTreeCellRenderer;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.treeStructure.treetable.TreeTable;
import com.intellij.ui.treeStructure.treetable.TreeTableModel;
import com.intellij.util.ui.tree.AbstractTreeModel;
import com.intellij.util.ui.tree.TreeUtil;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.tree.PropertyNode;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import javax.swing.JTree;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.tree.ExpandVetoException;
import javax.swing.tree.TreePath;
import org.jetbrains.annotations.NotNull;

/**
 * The matrix as an expandable hierarchy (CT-202). Takes its columns from {@link MatrixTableModel} and its
 * value cells from {@link MatrixCellRenderer}, so both views always show the same values.
 */
class PropertyTreeTable extends TreeTable {

    private final Model model;
    /**
     * Paths of the groups the user has opened. Kept apart from the tree, which forgets expansion whenever
     * its content changes, so it survives searches, filters and refreshes (CT-204).
     */
    private final Set<String> expandedGroups = new HashSet<>();
    private PropertyNode allRows = PropertyNode.treeOf(List.of());
    private boolean searching;
    /** True while the tree is being brought in line with {@link #expandedGroups}, rather than by the user. */
    private boolean applyingExpansion;

    PropertyTreeTable(MatrixTableModel columns, MatrixCellRenderer cellRenderer) {
        this(new Model(columns), cellRenderer);
    }

    private PropertyTreeTable(Model model, MatrixCellRenderer cellRenderer) {
        super(model);
        this.model = model;
        setRootVisible(false);
        getTree().setShowsRootHandles(true);
        setTreeCellRenderer(new KeyRenderer());
        setDefaultRenderer(Object.class, cellRenderer);
        getTree().addTreeExpansionListener(new TreeExpansionListener() {
            @Override
            public void treeExpanded(TreeExpansionEvent event) {
                if (!applyingExpansion && !searching) {
                    expandedGroups.add(node(event.getPath()).path());
                    applyExpansion(); // reopen the nested groups that were open before this one was closed
                }
            }

            @Override
            public void treeCollapsed(TreeExpansionEvent event) {
                if (!applyingExpansion && !searching) {
                    expandedGroups.remove(node(event.getPath()).path());
                }
            }
        });
        getTree().addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(TreeExpansionEvent event) {
            }

            @Override
            public void treeWillCollapse(TreeExpansionEvent event) throws ExpandVetoException {
                if (searching && !applyingExpansion) {
                    throw new ExpandVetoException(event, "Groups stay open during a search so they cannot hide results");
                }
            }
        });
    }

    private static PropertyNode node(TreePath path) {
        return (PropertyNode) path.getLastPathComponent();
    }

    /** Replaces the content after an analysis. The columns may have changed too. */
    void setRows(List<ComparisonRow> rows) {
        allRows = PropertyNode.treeOf(rows);
        model.setRoot(allRows);
        ((AbstractTableModel) getModel()).fireTableStructureChanged();
    }

    /**
     * Shows the matching rows and the groups that lead to them.
     *
     * @param search true while there is a search text: every group is then open, and stays open, so that
     *               none can hide a result. When it is cleared, the groups return to how they were.
     */
    void setFilter(Predicate<ComparisonRow> filter, boolean search) {
        searching = search;
        model.setRoot(allRows.filter(filter));
        applyExpansion();
    }

    void expandAll() {
        addGroups(allRows);
        applyExpansion();
    }

    private void addGroups(PropertyNode parent) {
        for (PropertyNode child : parent.children()) {
            if (child.isGroup()) {
                expandedGroups.add(child.path());
                addGroups(child);
            }
        }
    }

    void collapseAll() {
        expandedGroups.clear();
        model.setRoot(model.root); // a changed root starts with every group closed
        applyExpansion();
    }

    private void applyExpansion() {
        List<TreePath> open = new ArrayList<>();
        addOpenPaths(new TreePath(model.root), open);
        applyingExpansion = true;
        try {
            TreeUtil.expandPaths(getTree(), open);
        } finally {
            applyingExpansion = false;
        }
        ((AbstractTableModel) getModel()).fireTableDataChanged();
    }

    /** Parents first, and nothing below a closed group: expanding a path also expands its parents. */
    private void addOpenPaths(TreePath parent, List<TreePath> open) {
        for (PropertyNode child : node(parent).children()) {
            if (child.isGroup() && (searching || expandedGroups.contains(child.path()))) {
                TreePath path = parent.pathByAddingChild(child);
                open.add(path);
                addOpenPaths(path, open);
            }
        }
    }

    /** The group or property in a row of the table. */
    PropertyNode nodeAt(int viewRow) {
        TreePath path = getTree().getPathForRow(viewRow);
        return path == null ? null : node(path);
    }

    /** Everything that passes the current filter, including what is inside closed groups. */
    PropertyNode shownRoot() {
        return model.root;
    }

    @Override
    public String getToolTipText(@NotNull MouseEvent event) {
        int column = columnAtPoint(event.getPoint());
        PropertyNode node = nodeAt(rowAtPoint(event.getPoint()));
        if (column < 0 || node == null || convertColumnIndexToModel(column) != MatrixTableModel.KEY_COLUMN) {
            return super.getToolTipText(event);
        }
        String spellings = node.isGroup() ? null : MatrixCellRenderer.spellings(node.row());
        return "Key: " + node.path() + (spellings == null ? "" : ". " + spellings);
    }

    static String differencesText(int differences) {
        return differences + (differences == 1 ? " difference" : " differences");
    }

    /** Key column. Shows text only; unlike Swing labels, this renderer never interprets HTML. */
    private static final class KeyRenderer extends ColoredTreeCellRenderer {
        @Override
        public void customizeCellRenderer(
                @NotNull JTree tree, Object value, boolean selected, boolean expanded, boolean leaf, int row, boolean hasFocus) {
            if (!(value instanceof PropertyNode node)) {
                return;
            }
            append(node.label().isEmpty() ? "\"\"" : node.label());
            if (node.isGroup()) {
                if (!expanded) {
                    append(" (" + differencesText(node.differences()) + ")", SimpleTextAttributes.GRAYED_ATTRIBUTES);
                }
            } else if (node.row().sensitive()) {
                append(MatrixCellRenderer.MASKED_SUFFIX);
            }
        }
    }

    private static final class Model extends AbstractTreeModel implements TreeTableModel {

        private final MatrixTableModel columns;
        private PropertyNode root = PropertyNode.treeOf(List.of());

        Model(MatrixTableModel columns) {
            this.columns = columns;
        }

        void setRoot(PropertyNode root) {
            this.root = root;
            treeStructureChanged(new TreePath(root), null, null);
        }

        @Override
        public Object getRoot() {
            return root;
        }

        @Override
        public Object getChild(Object parent, int index) {
            return ((PropertyNode) parent).children().get(index);
        }

        @Override
        public int getChildCount(Object parent) {
            return ((PropertyNode) parent).children().size();
        }

        @Override
        public boolean isLeaf(Object node) {
            return !((PropertyNode) node).isGroup();
        }

        @Override
        public int getIndexOfChild(Object parent, Object child) {
            return ((PropertyNode) parent).children().indexOf(child);
        }

        @Override
        public int getColumnCount() {
            return columns.getColumnCount();
        }

        @Override
        public String getColumnName(int column) {
            return columns.getColumnName(column);
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == MatrixTableModel.KEY_COLUMN ? TreeTableModel.class : Object.class;
        }

        /** As in the flat table, returns the row itself so that values are only ever shown by the renderer. */
        @Override
        public Object getValueAt(Object node, int column) {
            return ((PropertyNode) node).row();
        }

        /** TreeTable passes mouse clicks to the tree only for "editable" cells; nothing can be edited. */
        @Override
        public boolean isCellEditable(Object node, int column) {
            return column == MatrixTableModel.KEY_COLUMN;
        }

        @Override
        public void setValueAt(Object value, Object node, int column) {
        }

        @Override
        public void setTree(JTree tree) {
        }
    }
}
