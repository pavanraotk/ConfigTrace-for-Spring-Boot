package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.pavanraotk.configtrace.core.SensitiveKeyDetector;
import io.github.pavanraotk.configtrace.core.export.MatrixExporter;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import io.github.pavanraotk.configtrace.core.model.Origin;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;

/** Manual file comparison end to end, on real files outside the project (CT-101 to CT-106). */
public class ManualComparisonTest extends BasePlatformTestCase {

    private static final String MAIN = "src/main/resources/application.yml";
    private static final String UNIT = "src/test/resources/application.yml";
    private static final String COMPONENT = "componenttest/src/test/resources/application.yml";

    private Path dir;
    private ConfigTracePanel panel;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        dir = Files.createTempDirectory("configtrace-manual").toRealPath();
        VfsRootAccess.allowRootAccess(getTestRootDisposable(), dir.toString());
        write(MAIN, "server:\n  port: 8080\npayment:\n  timeout: 5000\n  apiUrl: same\ndb:\n  password: main-secret\n");
        write(UNIT, "server:\n  port: 0\npayment:\n  timeout: 1000\n  api-url: same\ndb:\n  password: test-secret\n");
        write(COMPONENT, "server:\n  port: 9090\npayment:\n  api_url: same\n");
        myFixture.addFileToProject("src/main/resources/application.yml", "auto:\n  base: 1\n");
        myFixture.addFileToProject("src/main/resources/application-dev.yml", "auto:\n  dev: 2\n");
        myFixture.addFileToProject("src/main/resources/application-prod.yml", "auto:\n  base: 3\n");
        panel = newPanel();
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            ConfigTraceSettings.getInstance(getProject()).loadState(new ConfigTraceSettings.SettingsState());
            FileUtil.delete(dir);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    private ConfigTracePanel newPanel() {
        ConfigTracePanel created = new ConfigTracePanel(getProject(), myFixture.findFileInTempDir("src/main/resources"));
        Disposer.register(getTestRootDisposable(), created);
        return created;
    }

    private void write(String path, String text) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private VirtualFile file(String path) {
        VirtualFile file = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(dir.resolve(path));
        assertNotNull(path, file);
        return file;
    }

    private SelectedFile selected(String path, String label) {
        return new SelectedFile(VfsUtilCore.pathToUrl(FileUtil.toSystemIndependentName(dir.resolve(path).toString())), label);
    }

    private void analyseAndWait(Runnable action) throws Exception {
        var before = panel.result();
        action.run();
        PlatformTestUtil.waitWithEventsDispatching(
                "Analysis did not finish", () -> panel.result() != null && panel.result() != before, 10);
    }

    private void compareThree() throws Exception {
        analyseAndWait(() -> panel.setMode(AnalysisMode.MANUAL));
        analyseAndWait(() -> panel.setSelectedFiles(List.of(
                selected(MAIN, "Main"), selected(UNIT, "Unit Test"), selected(COMPONENT, "Component Test"))));
    }

    private List<String> columnNames() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < panel.table().getColumnCount(); i++) {
            names.add(panel.table().getColumnName(i));
        }
        return names;
    }

    private ComparisonRow row(String key) {
        return panel.result().rows().stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow();
    }

    private int viewRowOf(String key) {
        for (int i = 0; i < panel.table().getRowCount(); i++) {
            if (((ComparisonRow) panel.table().getValueAt(i, 0)).key().equals(key)) {
                return i;
            }
        }
        throw new AssertionError("No row " + key);
    }

    private JLabel rendered(String key, int column) {
        int row = viewRowOf(key);
        return (JLabel) panel.table().prepareRenderer(panel.table().getCellRenderer(row, column), row, column);
    }

    private String copied(MatrixExporter.Format format) throws Exception {
        panel.copy(format);
        return (String) CopyPasteManager.getInstance().getContents().getTransferData(DataFlavor.stringFlavor);
    }

    public void testAutomaticIsTheDefaultMode() {
        assertEquals(AnalysisMode.AUTOMATIC, ConfigTraceSettings.getInstance(getProject()).mode());
    }

    public void testComparesSameNamedFilesIndependently() throws Exception { // CT-102, CT-104
        compareThree();

        assertEquals(List.of("Property", "Main", "Unit Test", "Component Test", "Status"), columnNames());
        assertEquals("8080", rendered("server.port", 1).getText());
        assertEquals("0", rendered("server.port", 2).getText());
        assertEquals("Absent", rendered("payment.timeout", 3).getText());
        assertEquals("Different, Absent", rendered("payment.timeout", 4).getText());
        assertEquals("Same", rendered("payment.api-url", 4).getText());
        assertTrue(rendered("server.port", 2).getToolTipText().endsWith(UNIT + ":2"));
        assertTrue(panel.result().complete());
    }

    public void testHeaderTooltipShowsTheFullPath() throws Exception { // CT-103
        compareThree();
        var header = panel.table().getTableHeader();
        panel.table().getColumnModel().getColumn(0).setWidth(100);
        header.setSize(1000, 20);
        var cell = header.getHeaderRect(3);
        var event = new MouseEvent(header, MouseEvent.MOUSE_MOVED, 0, 0, cell.x + 2, 5, 0, false);

        String tooltip = header.getToolTipText(event);

        assertTrue(tooltip, FileUtil.toSystemIndependentName(tooltip).endsWith(COMPONENT));
    }

    public void testScopeNoticeIsShownInBothModesAndAfterRefresh() throws Exception { // CT-101
        analyseAndWait(panel::refresh);
        assertBannerShown();
        compareThree();
        assertBannerShown();
        analyseAndWait(panel::refresh);
        assertBannerShown();
        assertEmpty(panel.diagnostics()); // the notice is not a diagnostic
    }

    private void assertBannerShown() {
        assertTrue(panel.scopeBanner().isVisible());
        assertTrue(com.intellij.util.ui.UIUtil.isAncestor(panel, panel.scopeBanner()));
        assertTrue(ConfigTracePanel.SCOPE_NOTICE.startsWith("File-based configuration only."));
    }

    public void testSwitchingModesKeepsEachModesChoices() throws Exception { // CT-105, CT-106
        analyseAndWait(panel::refresh);
        analyseAndWait(() -> panel.setProfileSelected("dev", false));
        compareThree();

        analyseAndWait(() -> panel.setMode(AnalysisMode.AUTOMATIC));

        assertEquals(List.of("Property", "Base", "prod", "Status"), columnNames());
        assertEquals("3 (override)", rendered("auto.base", 2).getText());
        assertEquals(Origin.OVERRIDE, row("auto.base").cell("prod").origin());

        analyseAndWait(() -> panel.setMode(AnalysisMode.MANUAL));
        assertEquals(List.of("Property", "Main", "Unit Test", "Component Test", "Status"), columnNames());
    }

    public void testInheritedFilterIsOnlyForAutomaticMode() throws Exception { // CT-104
        analyseAndWait(panel::refresh);
        panel.inheritedFilter().doClick();
        compareThree();

        assertFalse(panel.inheritedFilter().isEnabled());
        assertEquals(4, panel.table().getRowCount());
        panel.differentFilter().doClick();
        assertEquals(3, panel.table().getRowCount());
        panel.search().setText("timeout");
        assertEquals(1, panel.table().getRowCount());

        analyseAndWait(() -> panel.setMode(AnalysisMode.AUTOMATIC));
        assertTrue(panel.inheritedFilter().isEnabled() && panel.inheritedFilter().isSelected());
    }

    public void testSecretsStayMaskedAcrossModesAndInCopies() throws Exception { // CT-104
        compareThree();
        assertEquals(SensitiveKeyDetector.MASK, rendered("db.password", 1).getText());
        panel.revealedKeys().add("db.password");
        assertEquals("main-secret", rendered("db.password", 1).getText());

        for (MatrixExporter.Format format : MatrixExporter.Format.values()) {
            String text = copied(format);
            assertTrue(text, text.contains("Component Test"));
            assertFalse(text, text.contains("secret"));
        }
        analyseAndWait(() -> panel.setMode(AnalysisMode.AUTOMATIC));
        assertEmpty(panel.revealedKeys());
    }

    public void testIncludesUnsavedEdits() throws Exception { // CT-104
        compareThree();
        var document = FileDocumentManager.getInstance().getDocument(file(UNIT));
        WriteCommandAction.runWriteCommandAction(getProject(), () -> document.setText("server:\n  port: 7777\n"));

        analyseAndWait(panel::refresh);

        assertEquals("7777", row("server.port").cell("Unit Test").value());
        assertTrue(Files.readString(dir.resolve(UNIT)).contains("port: 0")); // still read-only
        WriteCommandAction.runWriteCommandAction(getProject(), () -> FileDocumentManager.getInstance().reloadFromDisk(document));
    }

    public void testDeletedAndInvalidFilesAreReportedNotEmpty() throws Exception { // CT-104, CT-105
        compareThree();
        Files.delete(dir.resolve(UNIT)); // outside the IDE
        write(COMPONENT, "server: [1\n");

        analyseAndWait(panel::refresh);

        assertEquals(Origin.UNSUPPORTED, row("server.port").cell("Unit Test").origin());
        assertEquals(Origin.UNSUPPORTED, row("server.port").cell("Component Test").origin());
        assertTrue(row("server.port").has(ComparisonStatus.UNKNOWN));
        assertEquals(2, panel.diagnostics().size());
        assertTrue(panel.diagnostics().get(0), panel.diagnostics().get(0).contains("Unit Test: ")
                && panel.diagnostics().get(0).contains("not found"));
        assertTrue(panel.diagnostics().get(1), panel.diagnostics().get(1).contains("Component Test: "));
        assertEquals(3, ConfigTraceSettings.getInstance(getProject()).files().size()); // selection is kept
    }

    public void testNavigatesToTheRightFileAmongSameNames() throws Exception { // FR-008
        compareThree();
        int row = viewRowOf("server.port");
        panel.table().changeSelection(row, 2, false, false);

        panel.navigateToSelectedCell();

        assertEquals(List.of(file(UNIT)), List.of(FileEditorManager.getInstance(getProject()).getSelectedFiles()));
        assertEquals(1, FileEditorManager.getInstance(getProject()).getSelectedTextEditor().getCaretModel().getLogicalPosition().line);
        FileEditorManager.getInstance(getProject()).closeFile(file(UNIT));
    }

    public void testNoFilesSelected() throws Exception {
        analyseAndWait(() -> panel.setMode(AnalysisMode.MANUAL));

        assertEmpty(panel.result().rows());
        assertTrue(panel.table().getEmptyText().toString(), panel.table().getEmptyText().getText().startsWith("No files selected"));
    }

    public void testSettingsSurviveRestartWithoutValues() throws Exception { // CT-105
        compareThree();
        var element = com.intellij.util.xmlb.XmlSerializer.serialize(ConfigTraceSettings.getInstance(getProject()).getState());
        String xml = com.intellij.openapi.util.JDOMUtil.write(element);
        assertFalse(xml, xml.contains("secret") || xml.contains("8080"));

        ConfigTraceSettings restored = new ConfigTraceSettings(getProject());
        restored.loadState(com.intellij.util.xmlb.XmlSerializer.deserialize(element, ConfigTraceSettings.SettingsState.class));

        assertEquals(AnalysisMode.MANUAL, restored.mode());
        assertEquals(ConfigTraceSettings.getInstance(getProject()).files(), restored.files());

        panel = newPanel(); // a reopened tool window starts from the saved settings
        analyseAndWait(panel::refresh);
        assertEquals(List.of("Property", "Main", "Unit Test", "Component Test", "Status"), columnNames());
    }

    public void testPathsInsideTheProjectAreStoredRelative() { // CT-105
        assertEquals("a/src/x.yml", ConfigTraceSettings.toStoredPath("/work/app", "file:///work/app/a/src/x.yml"));
        assertEquals("file:///work/app2/x.yml", ConfigTraceSettings.toStoredPath("/work/app", "file:///work/app2/x.yml"));
        assertEquals("file:///work/app/a/src/x.yml", ConfigTraceSettings.toUrl("/work/app", "a/src/x.yml"));
        assertEquals("file:///else/x.yml", ConfigTraceSettings.toUrl("/work/app", "file:///else/x.yml"));
        assertNull(ConfigTraceSettings.toUrl("/work/app", " "));
    }

    public void testDamagedSettingsAreRepaired() { // CT-105
        ConfigTraceSettings.SettingsState state = new ConfigTraceSettings.SettingsState();
        state.mode = "SOMETHING_ELSE";
        for (String[] saved : new String[][] {{"a/one.yml", "X"}, {"a/two.yml", "x"}, {"a/one.yml", "Y"}, {"", "Z"}, {"a/three.yml", ""}}) {
            ConfigTraceSettings.FileState file = new ConfigTraceSettings.FileState();
            file.path = saved[0];
            file.label = saved[1];
            state.files.add(file);
        }
        ConfigTraceSettings settings = new ConfigTraceSettings(getProject());

        settings.loadState(state);

        assertEquals(AnalysisMode.AUTOMATIC, settings.mode());
        assertEquals(List.of("X", "two", "three"), settings.files().stream().map(SelectedFile::label).toList());
    }

    public void testFileListAddsNamesReordersAndRejectsDuplicates() throws Exception { // CT-102, CT-103
        SelectedFilesModel model = new SelectedFilesModel(getProject(), List.of(selected("gone.yml", "Gone")));
        assertFalse(model.isFound(0));
        assertEquals(0, model.add(List.of(file(MAIN), file(UNIT), file(COMPONENT))));
        assertEquals(1, model.add(List.of(file(MAIN))));
        Path link = Files.createSymbolicLink(dir.resolve("link.yml"), dir.resolve(MAIN));
        assertEquals(1, model.add(List.of(file(link.getFileName().toString())))); // same physical file
        assertEquals(4, model.getRowCount());

        model.removeRow(0);
        assertTrue(model.getValueAt(0, SelectedFilesModel.LABEL_COLUMN).toString().endsWith("Main"));
        assertNull(model.problem());
        model.setValueAt("  Unit   Test ", 1, SelectedFilesModel.LABEL_COLUMN);
        model.exchangeRows(0, 1);
        assertEquals("Unit Test", model.files().get(0).label());
        assertEquals(file(UNIT).getUrl(), model.files().get(0).url());

        model.setValueAt("unit test", 1, SelectedFilesModel.LABEL_COLUMN);
        assertNotNull(model.problem());
        model.setValueAt(" ", 1, SelectedFilesModel.LABEL_COLUMN);
        assertNotNull(model.problem());
    }

    public void testDialogBlocksAmbiguousNames() { // CT-103
        SelectedFilesDialog dialog = new SelectedFilesDialog(
                getProject(), List.of(selected(MAIN, "Main"), selected(UNIT, "main")));
        try {
            assertNotNull(dialog.doValidate());
            assertEquals(2, dialog.files().size());
        } finally {
            dialog.close(com.intellij.openapi.ui.DialogWrapper.CANCEL_EXIT_CODE);
        }
    }

    /** Writes a picture for a manual look at the layout when CONFIGTRACE_RENDER names a folder. */
    public void testRendersWithoutErrors() throws Exception {
        compareThree();
        for (int width : new int[] {1300, 520}) {
            panel.setSize(width, 380);
            for (int pass = 0; pass < 3; pass++) {
                layoutTree(panel);
            }
            var image = new java.awt.image.BufferedImage(width, 380, java.awt.image.BufferedImage.TYPE_INT_RGB);
            var graphics = image.createGraphics();
            panel.printAll(graphics);
            graphics.dispose();
            assertTrue("Banner has no height", panel.scopeBanner().getHeight() > 0);
            String folder = System.getenv("CONFIGTRACE_RENDER");
            if (folder != null) {
                javax.imageio.ImageIO.write(image, "png", Path.of(folder, "panel-" + width + ".png").toFile());
            }
        }
    }

    private static void layoutTree(java.awt.Container container) {
        container.doLayout();
        for (var child : container.getComponents()) {
            if (child instanceof java.awt.Container nested) {
                layoutTree(nested);
            }
        }
    }
}
