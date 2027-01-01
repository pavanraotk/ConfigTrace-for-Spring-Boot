package io.github.pavanraotk.configtrace.core.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pavanraotk.configtrace.core.model.ComparisonCell;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Grouping of comparison rows by key (CT-202, CT-206). */
class PropertyNodeTest {

    private static ComparisonRow row(String key, ComparisonStatus... statuses) {
        return new ComparisonRow(key, Set.of(key), false, ComparisonCell.absent(), Map.of(), Set.of(statuses));
    }

    private static PropertyNode tree(String... keys) {
        return PropertyNode.treeOf(Stream.of(keys).map(key -> row(key)).toList());
    }

    /** Labels indented by depth, one per line. */
    private static String outline(PropertyNode root) {
        StringBuilder out = new StringBuilder();
        root.children().forEach(child -> outline(child, "", out));
        return out.toString();
    }

    private static void outline(PropertyNode node, String indent, StringBuilder out) {
        out.append(indent).append(node.label()).append('\n');
        node.children().forEach(child -> outline(child, indent + "  ", out));
    }

    private static List<String> keys(PropertyNode node) {
        List<String> keys = new ArrayList<>();
        node.forEachRow(row -> keys.add(row.key()));
        return keys;
    }

    @Test
    void groupsByDottedKey() {
        PropertyNode root = tree("server.port", "spring.datasource.password", "spring.datasource.url", "spring.jpa.hibernate.ddl-auto");

        assertEquals("""
                server
                  port
                spring
                  datasource
                    password
                    url
                  jpa
                    hibernate
                      ddl-auto
                """, outline(root));
        PropertyNode datasource = root.children().get(1).children().get(0);
        assertEquals("spring.datasource", datasource.path());
        assertTrue(datasource.isGroup());
        assertNull(datasource.row());
    }

    @Test
    void keepsBothTheValueAndTheChildrenOfAKey() {
        PropertyNode root = tree("logging.level", "logging.level.root");

        assertEquals("""
                logging
                  level
                    (value)
                    root
                """, outline(root));
        PropertyNode level = root.children().get(0).children().get(0);
        assertTrue(level.isGroup());
        assertEquals("logging.level", level.children().get(0).row().key());
        assertEquals(List.of("logging.level", "logging.level.root"), keys(root));
    }

    @Test
    void groupsStayTogetherWhenASiblingSortsBetweenThem() { // '-' sorts before '.'
        assertEquals("""
                a
                  (value)
                  x
                a-b
                  y
                """, outline(tree("a", "a-b.y", "a.x")));
    }

    @Test
    void bracketsAreLevelsAndTheirDotsDoNotSeparate() {
        assertEquals(List.of("a", "a.b", "a.b[0]", "a.b[0].c"), PropertyNode.paths("a.b[0].c"));
        assertEquals(List.of("a", "a[0]", "a[0][1]"), PropertyNode.paths("a[0][1]"));
        assertEquals(List.of("levels", "levels[com.example.Foo]"), PropertyNode.paths("levels[com.example.Foo]"));
        assertEquals(List.of("a", "a[b.c"), PropertyNode.paths("a[b.c"));
        assertEquals("""
                origins
                  (value)
                  [0]
                  [1]
                """, outline(tree("origins", "origins[0]", "origins[1]")));
    }

    @Test
    void oddKeysAreNeverLostOrMerged() {
        List<String> odd = List.of("", ".", ".a", "a", "a.", "a..b", "a.[x]", "a[x]", "[x].y", "[x]y");

        List<String> shown = keys(PropertyNode.treeOf(odd.stream().map(key -> row(key)).toList()));

        assertEquals(odd.size(), shown.size());
        assertEquals(Set.copyOf(odd), Set.copyOf(shown));
    }

    @Test
    void extremelyDeepKeysAreCapped() {
        String key = "a.".repeat(200_000) + "z";

        PropertyNode root = tree(key);

        assertEquals(PropertyNode.MAX_DEPTH, PropertyNode.paths(key).size());
        assertEquals(List.of(key), keys(root));
    }

    @Test
    void countsDifferentRowsOnly() { // CT-206
        PropertyNode root = PropertyNode.treeOf(List.of(
                row("a.b", ComparisonStatus.DIFFERENT, ComparisonStatus.ABSENT),
                row("a.b.c", ComparisonStatus.DIFFERENT),
                row("a.b.d", ComparisonStatus.ABSENT),
                row("a.e", ComparisonStatus.UNKNOWN),
                row("s.port", ComparisonStatus.SAME)));

        assertEquals(2, root.children().get(0).differences());
        assertEquals(2, root.children().get(0).children().get(0).differences());
        assertEquals(0, root.children().get(1).differences());
    }

    @Test
    void filterKeepsAncestorsAndFullCounts() { // CT-204
        ComparisonRow url = row("spring.datasource.url", ComparisonStatus.SAME);
        PropertyNode root = PropertyNode.treeOf(List.of(
                row("server.port"), row("spring.datasource.password", ComparisonStatus.DIFFERENT), url));

        PropertyNode filtered = root.filter(row -> row.key().contains("url"));

        assertEquals("""
                spring
                  datasource
                    url
                """, outline(filtered));
        assertEquals(1, filtered.children().get(0).differences());
        assertSame(url, filtered.children().get(0).children().get(0).children().get(0).row());
        assertTrue(root.filter(row -> false).children().isEmpty());
        assertFalse(root.children().isEmpty());
    }
}
