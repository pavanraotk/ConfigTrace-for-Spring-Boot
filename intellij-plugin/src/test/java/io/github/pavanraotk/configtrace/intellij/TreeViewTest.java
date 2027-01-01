package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.JDOMUtil;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.JBColor;
import com.intellij.ui.SimpleColoredComponent;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.util.ui.UIUtil;
import com.intellij.util.xmlb.XmlSerializer;
import io.github.pavanraotk.configtrace.core.SensitiveKeyDetector;
import io.github.pavanraotk.configtrace.core.export.MatrixExporter;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.tree.PropertyNode;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

/** Search, the tree view and switching between views, end to end (CT-201 to CT-206). */
public class TreeViewTest extends BasePlatformTestCase {

    private static final String ROOT = "src/main/resources";

    private ConfigTracePanel panel;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        myFixture.addFileToProject(ROOT + "/application.yml", """
                server:
                  port: 8080
                spring:
                  datasource:
                    url: jdbc:example
                    username: svc
                    password: local-secret
                  jpa:
                    hibernate:
                      ddl-auto: none
                payment:
                  apiUrl: http://example.invalid
                """);
        myFixture.addFileToProject(ROOT + "/application-prod.properties", """
                spring.datasource.url=jdbc:prod
                spring.datasource.password=prod-secret
                logging.level=plain
                logging.level.root=WARN
                """);
        panel = newPanel(ROOT);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            ConfigTraceSettings.getInstance(getProject()).loadState(new ConfigTraceSettings.SettingsState());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private ConfigTracePanel newPanel(String root) {
        ConfigTracePanel created = new ConfigTracePanel(getProject(), myFixture.findFileInTempDir(root));
        Disposer.register(getTestRootDisposable(), created);
        return created;
    }

    private void analyseAndWait(Runnable action) {
        var before = panel.result();
        action.run();
        PlatformTestUtil.waitWithEventsDispatching(
                "Analysis did not finish", () -> panel.result() != null && panel.result() != before, 10);
    }

    private void showTree() {
        analyseAndWait(panel::refresh);
        panel.setView(ViewMode.TREE);
    }

    private PropertyTreeTable tree() {
        return panel.treeTable();
    }

    /** What the property column shows, top to bottom. */
    private List<String> shown() {
        List<String> shown = new ArrayList<>();
        var tree = tree().getTree();
        for (int row = 0; row < tree().getRowCount(); row++) {
            var path = tree.getPathForRow(row);
            var component = (SimpleColoredComponent) tree.getCellRenderer().getTreeCellRendererComponent(tree,
                    path.getLastPathComponent(), false, tree.isExpanded(row), tree.getModel().isLeaf(path.getLastPathComponent()), row, false);
            shown.add("  ".repeat(path.getPathCount() - 2) + component.getCharSequence(false));
        }
        return shown;
    }

    private int treeRow(String path, boolean group) {
        for (int row = 0; row < tree().getRowCount(); row++) {
            PropertyNode node = tree().nodeAt(row);
            if (node.path().equals(path) && node.isGroup() == group) {
                return row;
            }
        }
        throw new AssertionError("No row " + path + " in " + shown());
    }

    private void toggle(String group) {
        int row = treeRow(group, true);
        if (tree().getTree().isExpanded(row)) {
            tree().getTree().collapseRow(row);
        } else {
            tree().getTree().expandRow(row);
        }
    }

    private static String rendered(JTable table, int row, int column) {
        return ((JLabel) table.prepareRenderer(table.getCellRenderer(row, column), row, column)).getText();
    }

    private String copied() throws Exception {
        panel.copy(MatrixExporter.Format.MARKDOWN);
        return (String) CopyPasteManager.getInstance().getContents().getTransferData(DataFlavor.stringFlavor);
    }

    private static boolean isShown(JTable table) {
        return UIUtil.getParentOfType(JBScrollPane.class, table).isVisible();
    }

    public void testHiddenViewFollowsThemeChanges() { // a theme change updates the panel's component tree
        showTree();
        assertTrue(SwingUtilities.isDescendingFrom(panel.table(), panel));
        panel.setView(ViewMode.FLAT);
        assertTrue(SwingUtilities.isDescendingFrom(tree(), panel));
    }

    public void testFlatIsTheDefaultView() { // CT-203
        analyseAndWait(panel::refresh);

        assertEquals(ViewMode.FLAT, ConfigTraceSettings.getInstance(getProject()).view());
        assertTrue(isShown(panel.table()));
        assertFalse(isShown(tree()));
        assertFalse(panel.canExpandAndCollapse());
    }

    public void testSearchShowsCountAndEmptyState() { // CT-201
        analyseAndWait(panel::refresh);
        assertEquals("", panel.matchLabel().getText());

        panel.search().setText("SPRING.DATASOURCE");
        assertEquals(3, panel.table().getRowCount());
        assertEquals("3 of 8 properties", panel.matchLabel().getText());

        panel.differentFilter().doClick(); // combines with the filters
        assertEquals("2 of 8 properties", panel.matchLabel().getText());
        panel.differentFilter().doClick();

        panel.search().setText("apiUrl"); // as written; the canonical key is api-url
        assertEquals(1, panel.table().getRowCount());

        for (ViewMode view : ViewMode.values()) {
            panel.setView(view);
            panel.search().setText("no.such.key");
            var table = view == ViewMode.TREE ? tree() : panel.table();
            assertEquals(0, table.getRowCount());
            assertEquals("0 of 8 properties", panel.matchLabel().getText());
            assertEquals("No property keys match \"no.such.key\"", table.getEmptyText().getText());
            panel.search().setText("prod-secret"); // a value, not a key
            assertEquals(0, table.getRowCount());
        }

        panel.search().setText("");
        assertEquals("", panel.matchLabel().getText());
        assertEquals(8, panel.result().rows().size());
    }

    public void testGroupsExpandAndCollapse() { // CT-202, CT-206
        showTree();
        assertEquals(List.of("logging (0 differences)", "payment (0 differences)", "server (0 differences)", "spring (2 differences)"), shown());

        toggle("spring");
        toggle("spring.datasource");

        assertEquals(List.of("logging (0 differences)", "payment (0 differences)", "server (0 differences)", "spring",
                "  datasource", "    password  [masked]", "    url", "    username", "  jpa (0 differences)"), shown());
        int url = treeRow("spring.datasource.url", false);
        assertEquals("jdbc:example", rendered(tree(), url, 1));
        assertEquals("jdbc:prod (override)", rendered(tree(), url, 2));
        assertEquals("Different", rendered(tree(), url, 3));
        assertEquals("svc (inherited)", rendered(tree(), treeRow("spring.datasource.username", false), 2));
        for (int column = 1; column < tree().getColumnCount(); column++) { // groups have no values
            assertEquals("", rendered(tree(), treeRow("spring.datasource", true), column));
        }

        toggle("spring");
        assertEquals(4, tree().getRowCount());
        toggle("spring"); // as in other IDE trees, closing a group closes the groups inside it
        assertEquals(6, tree().getRowCount());
    }

    public void testKeyThatIsBothValueAndParent() { // CT-202
        showTree();
        toggle("logging");
        toggle("logging.level");

        assertEquals(List.of("logging", "  level", "    (value)", "    root"), shown().subList(0, 4));
        assertEquals("plain (profile-only)", rendered(tree(), treeRow("logging.level", false), 2));
        assertEquals("WARN (profile-only)", rendered(tree(), treeRow("logging.level.root", false), 2));
        assertEquals("Absent", rendered(tree(), treeRow("logging.level", false), 1));
    }

    public void testBothViewsShowTheSameCells() { // CT-203
        showTree();
        tree().expandAll();
        int compared = 0;
        for (int flatRow = 0; flatRow < panel.table().getRowCount(); flatRow++) {
            ComparisonRow row = (ComparisonRow) panel.table().getValueAt(flatRow, 0);
            int treeRow = treeRow(row.key(), false);
            assertSame(row, tree().nodeAt(treeRow).row());
            for (int column = 1; column < panel.table().getColumnCount(); column++) {
                assertEquals(panel.table().getColumnName(column), tree().getColumnName(column));
                assertEquals(rendered(panel.table(), flatRow, column), rendered(tree(), treeRow, column));
            }
            compared++;
        }
        assertEquals(8, compared);
    }

    public void testSwitchingKeepsResultSearchFiltersAndProfiles() { // CT-203
        analyseAndWait(panel::refresh);
        var result = panel.result();
        panel.search().setText("datasource");
        panel.differentFilter().doClick();

        panel.setView(ViewMode.TREE);

        assertEquals(List.of("spring", "  datasource", "    password  [masked]", "    url"), shown());
        panel.search().setText("url");
        panel.setView(ViewMode.FLAT);
        assertEquals(1, panel.table().getRowCount());
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        assertSame(result, panel.result()); // not analysed again
        assertTrue(panel.differentFilter().isSelected());
        assertEquals("url", panel.search().getText());
    }

    public void testSearchOpensGroupsAndClearingRestoresThem() { // CT-204
        showTree();
        toggle("spring");
        toggle("payment");
        List<String> before = shown();

        panel.search().setText("datasource");
        assertEquals(List.of("spring", "  datasource", "    password  [masked]", "    url", "    username"), shown());
        toggle("spring.datasource"); // refused: it would hide the results
        assertEquals(5, tree().getRowCount());
        assertFalse(panel.canExpandAndCollapse());
        panel.search().setText("ddl");
        assertEquals(List.of("spring", "  jpa", "    hibernate", "      ddl-auto"), shown());

        panel.search().setText("");
        assertEquals(before, shown());
        assertTrue(panel.canExpandAndCollapse());
    }

    public void testExpansionSurvivesFiltersRefreshAndSwitching() { // CT-202
        showTree();
        toggle("spring");
        List<String> before = shown();

        panel.differentFilter().doClick();
        assertEquals(List.of("spring", "  datasource (2 differences)"), shown());
        panel.differentFilter().doClick();
        assertEquals(before, shown());
        analyseAndWait(panel::refresh);
        assertEquals(before, shown());
        panel.setView(ViewMode.FLAT);
        panel.setView(ViewMode.TREE);
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        assertEquals(before, shown());
    }

    public void testExpandAllAndCollapseAll() { // CT-205
        showTree();
        List<String> collapsed = shown();

        tree().expandAll();
        assertEquals(8 + 8, tree().getRowCount()); // 8 properties and 8 groups
        tree().collapseAll();

        assertEquals(collapsed, shown());
        toggle("spring"); // nested groups were closed as well
        assertEquals(List.of("spring", "  datasource (2 differences)", "  jpa (0 differences)"), shown().subList(3, 6));
    }

    public void testSecretsStayMaskedInTheTreeAndInCopies() throws Exception { // CT-202, FR-009
        showTree();
        tree().expandAll();
        int password = treeRow("spring.datasource.password", false);
        assertEquals(SensitiveKeyDetector.MASK, rendered(tree(), password, 1));
        assertEquals(SensitiveKeyDetector.MASK + " (override)", rendered(tree(), password, 2));

        tree().setRowSelectionInterval(password, password);
        panel.toggleReveal();
        assertEquals("local-secret", rendered(tree(), password, 1));
        String text = copied();
        assertTrue(text, text.contains("| spring.datasource.password | ****** | ****** (override) | Different |"));
        assertFalse(text, text.contains("secret"));
        assertFalse(text, text.contains("server.port"));
    }

    public void testSwingCopyNeverWritesRows() throws Exception { // rows hold raw values
        showTree();
        tree().expandAll();
        for (JTable table : List.of(panel.table(), tree())) {
            table.updateUI(); // a theme change must not bring the default back
            table.selectAll();
            Clipboard clipboard = new Clipboard("test");
            clipboard.setContents(new StringSelection("untouched"), null);
            table.getTransferHandler().exportToClipboard(table, clipboard, TransferHandler.COPY);
            assertEquals("untouched", clipboard.getData(DataFlavor.stringFlavor));
        }
    }

    public void testCopyingAGroupCopiesItsMatchingProperties() throws Exception { // FR-013
        showTree();
        int spring = treeRow("spring", true);
        tree().setRowSelectionInterval(spring, spring);
        String group = copied();
        assertTrue(group, group.contains("spring.datasource.url") && group.contains("spring.jpa.hibernate.ddl-auto"));
        assertFalse(group, group.contains("server.port"));

        tree().clearSelection();
        assertTrue(copied().contains("server.port")); // everything, even inside closed groups

        panel.search().setText("url");
        String found = copied();
        assertTrue(found, found.contains("spring.datasource.url") && found.contains("payment.api-url"));
        assertFalse(found, found.contains("username"));
    }

    private void doubleClick(JTable table, int row, int column) {
        Rectangle cell = table.getCellRect(row, column, true);
        for (int clicks = 1; clicks <= 2; clicks++) {
            for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
                table.dispatchEvent(new MouseEvent(table, id, System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                        cell.x + cell.width - 5, cell.y + cell.height / 2, clicks, false, MouseEvent.BUTTON1));
            }
        }
    }

    private void assertOpened(String file, int line) {
        var editors = FileEditorManager.getInstance(getProject());
        assertEquals(file, editors.getSelectedFiles()[0].getName());
        assertEquals(line, editors.getSelectedTextEditor().getCaretModel().getLogicalPosition().line + 1);
        editors.closeFile(editors.getSelectedFiles()[0]);
    }

    public void testDoubleClickOpensTheSource() throws Exception { // CT-202, FR-008
        Path dir = Files.createTempDirectory("configtrace-tree").toRealPath(); // navigation needs files on disk
        Disposer.register(getTestRootDisposable(), () -> FileUtil.delete(dir.toFile()));
        VfsRootAccess.allowRootAccess(getTestRootDisposable(), dir.toString());
        for (String name : List.of("application.yml", "application-prod.properties")) {
            Files.writeString(dir.resolve(name), VfsUtilCore.loadText(myFixture.findFileInTempDir(ROOT + "/" + name)));
        }
        panel = new ConfigTracePanel(getProject(), LocalFileSystem.getInstance().refreshAndFindFileByNioFile(dir));
        Disposer.register(getTestRootDisposable(), panel);
        showTree();
        tree().expandAll();
        tree().setSize(1000, 600);
        tree().doLayout();

        doubleClick(tree(), treeRow("spring.datasource.url", false), 2);
        assertOpened("application-prod.properties", 1);
        doubleClick(tree(), treeRow("spring.datasource.url", false), 0); // the name: first column that declares it
        assertOpened("application.yml", 5);
        doubleClick(tree(), treeRow("logging.level", false), 0);
        assertOpened("application-prod.properties", 3);
        doubleClick(tree(), treeRow("logging.level", false), 1); // absent in Base
        doubleClick(tree(), treeRow("spring.datasource", true), 1); // a group
        assertEmpty(FileEditorManager.getInstance(getProject()).getSelectedFiles());
    }

    /** Writes pictures in both themes for a manual look when CONFIGTRACE_RENDER names a folder. */
    public void testRendersInBothThemes() throws Exception { // CT-202
        showTree();
        toggle("spring");
        toggle("spring.datasource");
        boolean dark = !JBColor.isBright();
        try {
            for (boolean theme : new boolean[] {false, true}) {
                JBColor.setDark(theme);
                for (int width : new int[] {1300, 620}) {
                    panel.setSize(width, 420);
                    for (int pass = 0; pass < 3; pass++) {
                        layoutTree(panel);
                    }
                    var image = new BufferedImage(width, 420, BufferedImage.TYPE_INT_RGB);
                    var graphics = image.createGraphics();
                    panel.printAll(graphics);
                    graphics.dispose();
                    String folder = System.getenv("CONFIGTRACE_RENDER");
                    if (folder != null) {
                        ImageIO.write(image, "png", Path.of(folder, "tree-" + (theme ? "dark-" : "light-") + width + ".png").toFile());
                    }
                }
            }
        } finally {
            JBColor.setDark(dark);
        }
    }

    private static void layoutTree(Container container) {
        container.doLayout();
        for (var child : container.getComponents()) {
            if (child instanceof Container nested) {
                layoutTree(nested);
            }
        }
    }

    public void testViewSurvivesRestart() throws Exception { // CT-203
        showTree();
        var element = XmlSerializer.serialize(ConfigTraceSettings.getInstance(getProject()).getState());
        assertFalse(JDOMUtil.write(element).contains("secret"));
        ConfigTraceSettings restored = new ConfigTraceSettings(getProject());
        restored.loadState(XmlSerializer.deserialize(element, ConfigTraceSettings.SettingsState.class));
        assertEquals(ViewMode.TREE, restored.view());

        ConfigTraceSettings.SettingsState damaged = new ConfigTraceSettings.SettingsState();
        damaged.view = "SOMETHING_ELSE";
        restored.loadState(damaged);
        assertEquals(ViewMode.FLAT, restored.view());

        panel = newPanel(ROOT); // a reopened tool window
        analyseAndWait(panel::refresh);
        assertTrue(isShown(tree()));
        assertFalse(isShown(panel.table()));
        assertEquals(4, tree().getRowCount());
    }

    public void testManualComparison() { // CT-201, CT-202
        var main = myFixture.findFileInTempDir(ROOT + "/application.yml");
        var prod = myFixture.findFileInTempDir(ROOT + "/application-prod.properties");
        analyseAndWait(() -> panel.setMode(AnalysisMode.MANUAL));
        analyseAndWait(() -> panel.setSelectedFiles(List.of(
                new SelectedFile(main.getUrl(), "Main"), new SelectedFile(prod.getUrl(), "Live"))));
        panel.setView(ViewMode.TREE);

        panel.search().setText("datasource.u");

        assertEquals(List.of("spring", "  datasource", "    url", "    username"), shown());
        assertEquals("Main", tree().getColumnName(1));
        int url = treeRow("spring.datasource.url", false);
        assertEquals("jdbc:example", rendered(tree(), url, 1));
        assertEquals("jdbc:prod", rendered(tree(), url, 2)); // independent: no origin suffix
        assertEquals("Absent", rendered(tree(), treeRow("spring.datasource.username", false), 2));
        assertEquals("2 of 8 properties", panel.matchLabel().getText());
    }

    public void testLargeConfigurationStaysResponsive() throws Exception { // 1,224 properties
        Path fixture = Path.of(System.getProperty("configtrace.fixtures"), "large-service/src/main/resources");
        try (var files = Files.list(fixture)) {
            for (Path file : files.toList()) {
                myFixture.addFileToProject("large/" + file.getFileName(), Files.readString(file));
            }
        }
        panel = newPanel("large");
        analyseAndWait(panel::refresh);
        int total = panel.result().rows().size();
        assertTrue("Only " + total, total >= 1000);

        measure("switch to tree", () -> panel.setView(ViewMode.TREE));
        measure("expand all", tree()::expandAll);
        assertTrue(tree().getRowCount() > total);
        for (String query : List.of("p", "po", "pool", "pool.", "pool.timeout")) {
            measure("search " + query, () -> panel.search().setText(query));
        }
        assertEquals("144 of " + total + " properties", panel.matchLabel().getText());
        measure("clear search", () -> panel.search().setText(""));
        measure("collapse all", tree()::collapseAll);
        assertEquals(12, tree().getRowCount());
        measure("switch to flat", () -> panel.setView(ViewMode.FLAT));
        assertEquals(total, panel.table().getRowCount());
        measure("search flat", () -> panel.search().setText("pool"));
    }

    /** Generous limit for slow CI machines; locally every step takes a few tens of milliseconds at most. */
    private static void measure(String step, Runnable action) {
        long start = System.nanoTime();
        action.run();
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
        long millis = (System.nanoTime() - start) / 1_000_000;
        System.out.println("large configuration: " + step + " took " + millis + " ms");
        assertTrue(step + " took " + millis + " ms", millis < 2000);
    }
}
