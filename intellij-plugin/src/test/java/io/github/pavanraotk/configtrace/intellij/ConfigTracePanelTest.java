package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.pavanraotk.configtrace.core.SensitiveKeyDetector;
import io.github.pavanraotk.configtrace.core.export.MatrixExporter;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.Origin;
import java.awt.datatransfer.DataFlavor;
import javax.swing.JLabel;

/** Drives the tool window panel end to end: discovery, background analysis, filters, rendering and copy. */
public class ConfigTracePanelTest extends BasePlatformTestCase {

    private ConfigTracePanel panel;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        myFixture.addFileToProject("src/main/resources/application.yml", """
                server:
                  port: 8080
                spring:
                  datasource:
                    password: local-secret
                payment:
                  timeout: 5000
                """);
        myFixture.addFileToProject("src/main/resources/application-prod.yml", """
                payment:
                  timeout: 30000
                spring:
                  datasource:
                    password: prod-secret
                """);
        myFixture.addFileToProject("src/main/resources/application-dev.yml", """
                logging:
                  level:
                    root: DEBUG
                """);
        panel = new ConfigTracePanel(getProject(), myFixture.findFileInTempDir("src/main/resources"));
        Disposer.register(getTestRootDisposable(), panel);
    }

    private void refreshAndWait() throws Exception {
        analyseAndWait(panel::refresh);
    }

    /** Runs an action that starts an analysis and waits until its result is shown. */
    private void analyseAndWait(Runnable action) throws Exception {
        var before = panel.result();
        action.run();
        PlatformTestUtil.waitWithEventsDispatching(
                "Analysis did not finish", () -> panel.result() != null && panel.result() != before, 10);
    }

    private java.util.List<String> columnNames() {
        var names = new java.util.ArrayList<String>();
        for (int i = 0; i < panel.table().getColumnCount(); i++) {
            names.add(panel.table().getColumnName(i));
        }
        return names;
    }

    public void testDeselectingAProfileRemovesItsColumnAndKeys() throws Exception { // US-010
        refreshAndWait();
        assertEquals(java.util.List.of("Property", "Base", "dev", "prod", "Status"), columnNames());
        assertEquals("Profiles: dev, prod (all)", panel.profilesLabel().getText());

        analyseAndWait(() -> panel.setProfileSelected("dev", false));

        assertEquals(java.util.List.of("dev", "prod"), panel.result().discoveredProfiles());
        assertEquals(java.util.List.of("Property", "Base", "prod", "Status"), columnNames());
        assertTrue(panel.result().rows().stream().noneMatch(r -> r.key().equals("logging.level.root")));
        assertEquals("Profiles: prod (1 of 2)", panel.profilesLabel().getText());
    }

    public void testProfileSelectionSurvivesRefresh() throws Exception { // FR-010
        refreshAndWait();
        analyseAndWait(() -> panel.setProfileSelected("dev", false));

        refreshAndWait();

        assertEquals(java.util.List.of("prod"), panel.result().selectedProfiles());
    }

    public void testNewProfileIsComparedByDefault() throws Exception {
        refreshAndWait();
        analyseAndWait(() -> panel.setProfileSelected("dev", false));
        myFixture.addFileToProject("src/main/resources/application-uat.yml", "server:\n  port: 9000\n");

        refreshAndWait();

        assertEquals(java.util.List.of("prod", "uat"), panel.result().selectedProfiles());
    }

    public void testSelectAllRestoresEveryProfile() throws Exception {
        refreshAndWait();
        analyseAndWait(() -> panel.setProfileSelected("dev", false));

        analyseAndWait(panel::selectAllProfiles);

        assertEquals(java.util.List.of("dev", "prod"), panel.result().selectedProfiles());
    }

    public void testNoProfilesSelectedShowsBaseOnly() throws Exception {
        refreshAndWait();
        analyseAndWait(() -> panel.setProfileSelected("dev", false));
        analyseAndWait(() -> panel.setProfileSelected("prod", false));

        assertEquals(java.util.List.of("Property", "Base", "Status"), columnNames());
        assertEquals("Profiles: none selected, showing Base only", panel.profilesLabel().getText());
    }

    public void testCopyIncludesOnlySelectedProfiles() throws Exception { // FR-013
        refreshAndWait();
        analyseAndWait(() -> panel.setProfileSelected("dev", false));

        panel.copy(MatrixExporter.Format.MARKDOWN);

        String copied = clipboard();
        assertTrue(copied, copied.contains("prod"));
        assertFalse(copied, copied.contains("dev"));
    }

    private String renderedText(int viewRow, int viewColumn) {
        var table = panel.table();
        var component = table.prepareRenderer(table.getCellRenderer(viewRow, viewColumn), viewRow, viewColumn);
        return ((JLabel) component).getText();
    }

    private int viewRowOf(String key) {
        var table = panel.table();
        for (int i = 0; i < table.getRowCount(); i++) {
            if (((ComparisonRow) table.getValueAt(i, 0)).key().equals(key)) {
                return i;
            }
        }
        throw new AssertionError("No row " + key);
    }

    private ComparisonRow row(String key) {
        return panel.result().rows().stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow();
    }

    private String clipboard() throws Exception {
        return (String) CopyPasteManager.getInstance().getContents().getTransferData(DataFlavor.stringFlavor);
    }

    public void testRefreshBuildsMatrix() throws Exception {
        refreshAndWait();

        var table = panel.table();
        assertEquals(4, table.getRowCount());
        assertEquals(5, table.getColumnCount()); // Property, Base, dev, prod, Status
        assertEquals("dev", table.getColumnName(2));
        assertEquals("prod", table.getColumnName(3));
        int timeout = viewRowOf("payment.timeout");
        assertEquals("5000 (inherited)", renderedText(timeout, 2));
        assertEquals("30000 (override)", renderedText(timeout, 3));
        assertEquals("Different", renderedText(timeout, 4));
        int logging = viewRowOf("logging.level.root");
        assertEquals("Absent", renderedText(logging, 1));
        assertEquals("DEBUG (profile-only)", renderedText(logging, 2));
        assertEquals("Absent", renderedText(logging, 4));
    }

    public void testSensitiveValuesAreMaskedUntilRevealed() throws Exception { // AT-008, FR-009
        refreshAndWait();
        int row = viewRowOf("spring.datasource.password");

        assertEquals(SensitiveKeyDetector.MASK, renderedText(row, 1));

        panel.revealedKeys().add("spring.datasource.password");
        assertEquals("local-secret", renderedText(row, 1));
    }

    public void testSearchMatchesKeysOnly() throws Exception { // FR-007
        refreshAndWait();

        panel.search().setText("PAYMENT");
        assertEquals(1, panel.table().getRowCount());

        panel.search().setText("prod-secret"); // a value, not a key
        assertEquals(0, panel.table().getRowCount());
    }

    public void testDifferentFilter() throws Exception { // FR-007
        refreshAndWait();

        panel.differentFilter().doClick();

        assertEquals(2, panel.table().getRowCount()); // timeout and password differ; port is the same, logging is absent
    }

    public void testCopyMasksRevealedSecretsAndHonoursFilters() throws Exception { // AT-028, AT-029
        refreshAndWait();
        panel.revealedKeys().add("spring.datasource.password");
        panel.search().setText("datasource");

        panel.copy(MatrixExporter.Format.MARKDOWN);

        String copied = clipboard();
        assertTrue(copied, copied.contains("| spring.datasource.password | ****** | ****** (inherited) | ****** (override) | Different |"));
        assertFalse(copied.contains("secret"));
        assertFalse(copied.contains("payment.timeout"));
    }

    public void testRefreshPicksUpUnsavedEdits() throws Exception { // AT-016
        refreshAndWait();
        var file = myFixture.findFileInTempDir("src/main/resources/application-prod.yml");
        var document = FileDocumentManager.getInstance().getDocument(file);
        WriteCommandAction.runWriteCommandAction(getProject(),
                () -> document.setText("payment:\n  timeout: 5000\n"));

        refreshAndWait();

        ComparisonRow timeout = row("payment.timeout");
        assertEquals(Origin.OVERRIDE, timeout.cell("prod").origin());
        assertEquals("5000", timeout.cell("prod").value());
        // prod no longer declares the password, so it now inherits from base
        assertEquals(Origin.INHERITED, row("spring.datasource.password").cell("prod").origin());
    }
}
