package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import java.util.List;

/** Discovery and reading against the real IntelliJ virtual file system and documents (FR-001, FR-010). */
public class ConfigFileCollectorTest extends BasePlatformTestCase {

    private static final String RESOURCES = "src/main/resources";

    private VirtualFile addFile(String name, String text) {
        return myFixture.addFileToProject(RESOURCES + "/" + name, text).getVirtualFile();
    }

    private VirtualFile resources() {
        return myFixture.findFileInTempDir(RESOURCES);
    }

    private static List<String> names(ConfigFileCollector.Collected collected) {
        return collected.files().stream().map(ConfigurationFile::fileName).sorted().toList();
    }

    public void testCollectsOnlySupportedFilesDirectlyInRoot() {
        addFile("application.yml", "a: 1\n");
        addFile("application-dev.properties", "b=2\n");
        addFile("bootstrap.yml", "c: 3\n");
        addFile("notes.txt", "hello\n");
        addFile("config/application.yml", "nested: 1\n");

        ConfigFileCollector.Collected collected = ConfigFileCollector.collect(resources());

        assertEquals(List.of("application-dev.properties", "application.yml"), names(collected));
        assertEmpty(collected.diagnostics());
    }

    public void testReadsUnsavedEditorChanges() { // AT-016
        VirtualFile file = addFile("application.yml", "server:\n  port: 8080\n");
        Document document = FileDocumentManager.getInstance().getDocument(file);
        assertNotNull(document);
        WriteCommandAction.runWriteCommandAction(getProject(), () -> document.setText("server:\n  port: 9999\n"));
        assertTrue(FileDocumentManager.getInstance().isDocumentUnsaved(document));

        ConfigFileCollector.Collected collected = ConfigFileCollector.collect(resources());

        assertEquals("server:\n  port: 9999\n", collected.files().get(0).content());
    }

    public void testDeletedFileIsNoLongerCollected() throws Exception { // AT-017
        addFile("application.yml", "a: 1\n");
        VirtualFile dev = addFile("application-dev.yml", "a: 2\n");
        WriteAction.runAndWait(() -> dev.delete(this));

        assertEquals(List.of("application.yml"), names(ConfigFileCollector.collect(resources())));
    }

    public void testMissingRootCollectsNothing() {
        ConfigFileCollector.Collected collected = ConfigFileCollector.collect(null);

        assertEmpty(collected.files());
        assertEmpty(collected.diagnostics());
    }

    public void testPathsAreUsableForNavigation() { // FR-008
        VirtualFile file = addFile("application.yml", "a: 1\n");

        assertEquals(file.getPath(), ConfigFileCollector.collect(resources()).files().get(0).path());
    }

    public void testDisplayPathNeverShowsHomeFolder() {
        addFile("application.yml", "a: 1\n");

        String shown = ConfigFileCollector.displayPath(getProject(), resources());

        assertFalse(shown, shown.contains(System.getProperty("user.home")));
        assertTrue(shown, shown.endsWith(RESOURCES));
    }
}
