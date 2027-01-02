package io.github.pavanraotk.configtrace.core.tree;

import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Comparison rows arranged by their canonical dotted keys (CT-202).
 *
 * <p>Presentation only: nodes refer to the rows of an existing analysis and never resolve, merge or
 * compare values. A node is either a group, which has children and no value, or a leaf, which has one
 * row. A key that is both a value and a parent becomes a group whose first child is a leaf labelled
 * {@link #OWN_VALUE}, so neither is lost.
 */
public final class PropertyNode {

    /** Label of the leaf that holds the value of a key which also has nested keys. */
    public static final String OWN_VALUE = "(value)";

    /** Deeper levels stay together in one label, so a damaged file cannot produce an endless hierarchy. */
    static final int MAX_DEPTH = 50;

    private final String path;
    private final String label;
    private final ComparisonRow row;
    private final List<PropertyNode> children;
    private final int differences;

    private PropertyNode(String path, String label, ComparisonRow row, List<PropertyNode> children, int differences) {
        this.path = path;
        this.label = label;
        this.row = row;
        this.children = children;
        this.differences = differences;
    }

    /** Returns a root group, with an empty path and label, holding every row exactly once. */
    public static PropertyNode treeOf(List<ComparisonRow> rows) {
        Builder root = new Builder("", "");
        for (ComparisonRow row : rows) {
            Builder node = root;
            for (String path : paths(row.key())) {
                node = node.child(path);
            }
            node.row = row;
        }
        return root.build(true);
    }

    /**
     * Returns the tree with only the matching rows and the groups that lead to them. Groups keep the
     * difference count of the whole tree, so a count does not depend on what is currently shown.
     */
    public PropertyNode filter(Predicate<ComparisonRow> predicate) {
        List<PropertyNode> kept = new ArrayList<>();
        for (PropertyNode child : children) {
            if (child.row != null) {
                if (predicate.test(child.row)) {
                    kept.add(child);
                }
            } else {
                PropertyNode group = child.filter(predicate);
                if (!group.children.isEmpty()) {
                    kept.add(group);
                }
            }
        }
        return new PropertyNode(path, label, null, List.copyOf(kept), differences);
    }

    /** Canonical key of a leaf, or the key prefix a group stands for. */
    public String path() {
        return path;
    }

    /** The last part of the path, for display below the parent. */
    public String label() {
        return label;
    }

    /** The compared property, or null for a group. */
    public ComparisonRow row() {
        return row;
    }

    public boolean isGroup() {
        return row == null;
    }

    public List<PropertyNode> children() {
        return children;
    }

    /** Number of properties at or below this node that the comparison marked as Different (CT-206). */
    public int differences() {
        return differences;
    }

    /** Passes on the rows at or below this node, in display order. */
    public void forEachRow(Consumer<ComparisonRow> consumer) {
        if (row != null) {
            consumer.accept(row);
        }
        children.forEach(child -> child.forEachRow(consumer));
    }

    /**
     * Returns the path of every level of a key, ending with the key itself: {@code a.b[0].c} gives
     * {@code a}, {@code a.b}, {@code a.b[0]} and {@code a.b[0].c}. Dots inside brackets do not separate.
     */
    static List<String> paths(String key) {
        List<String> paths = new ArrayList<>();
        for (int i = 0; i < key.length() && paths.size() < MAX_DEPTH - 1; i++) {
            char c = key.charAt(i);
            if (c == '.') {
                paths.add(key.substring(0, i));
            } else if (c == '[') {
                if (i > 0 && key.charAt(i - 1) != '.') {
                    paths.add(key.substring(0, i));
                }
                int end = key.indexOf(']', i);
                i = end < 0 ? key.length() : end;
            }
        }
        paths.add(key);
        return paths;
    }

    private static final class Builder {
        private final String path;
        private final String label;
        private final Map<String, Builder> children = new TreeMap<>();
        private ComparisonRow row;

        Builder(String path, String label) {
            this.path = path;
            this.label = label;
        }

        Builder child(String childPath) {
            return children.computeIfAbsent(childPath, p -> {
                String rest = p.startsWith(path) ? p.substring(path.length()) : p;
                return new Builder(p, rest.startsWith(".") ? rest.substring(1) : rest);
            });
        }

        PropertyNode build(boolean root) {
            if (!root && children.isEmpty()) {
                return leaf(label);
            }
            List<PropertyNode> nodes = new ArrayList<>();
            if (row != null) {
                nodes.add(leaf(OWN_VALUE));
            }
            children.values().forEach(child -> nodes.add(child.build(false)));
            int differences = nodes.stream().mapToInt(PropertyNode::differences).sum();
            return new PropertyNode(path, label, null, List.copyOf(nodes), differences);
        }

        private PropertyNode leaf(String leafLabel) {
            return new PropertyNode(path, leafLabel, row, List.of(), row.has(ComparisonStatus.DIFFERENT) ? 1 : 0);
        }
    }
}
