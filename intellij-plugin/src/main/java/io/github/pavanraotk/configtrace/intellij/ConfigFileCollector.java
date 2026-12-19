package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.VFileProperty;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.editor.Document;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the configuration files in one configuration root and reads their text (FR-001, FR-010).
 *
 * <p>Open files are read from the editor's in-memory document, so unsaved edits are included.
 * Only direct children of the root are considered, so build output folders and symbolic links
 * outside the root are never followed.
 */
final class ConfigFileCollector {

    static final String DEFAULT_ROOT = "src/main/resources";

    record Collected(List<ConfigurationFile> files, List<Diagnostic> diagnostics) {}

    private ConfigFileCollector() {}

    /** Returns the default configuration root for the project, or null if it does not exist. */
    static VirtualFile defaultRoot(Project project) {
        VirtualFile projectDir = ProjectUtil.guessProjectDir(project);
        return projectDir == null ? null : projectDir.findFileByRelativePath(DEFAULT_ROOT);
    }

    /**
     * Returns the root as shown in the UI and in copied text: relative to the project folder when
     * inside it, otherwise with the home folder shortened to {@code ~}. Keeps user names and local
     * folder layouts out of anything that gets pasted or screenshotted.
     */
    static String displayPath(Project project, VirtualFile root) {
        if (root == null) {
            return DEFAULT_ROOT;
        }
        VirtualFile projectDir = ProjectUtil.guessProjectDir(project);
        if (projectDir != null) {
            String relative = VfsUtilCore.getRelativePath(root, projectDir);
            if (relative != null) {
                return relative.isEmpty() ? "." : relative;
            }
        }
        return FileUtil.getLocationRelativeToUserHome(root.getPresentableUrl());
    }

    /**
     * Reads the configuration files under a non-blocking read action: a pending write action (such as
     * typing in an editor) cancels and restarts it instead of waiting for it, so the UI never freezes.
     * The body has no side effects, so a restart is safe.
     */
    static Collected collect(VirtualFile root) {
        return ReadAction.nonBlocking(() -> {
            List<ConfigurationFile> files = new ArrayList<>();
            List<Diagnostic> diagnostics = new ArrayList<>();
            if (root == null || !root.isValid() || !root.isDirectory()) {
                return new Collected(files, diagnostics);
            }
            FileDocumentManager documents = FileDocumentManager.getInstance();
            for (VirtualFile child : root.getChildren()) {
                ProgressManager.checkCanceled();
                if (child.isDirectory()
                        || child.is(VFileProperty.SYMLINK)
                        || !ConfigurationFile.isSupportedFileName(child.getName())) {
                    continue;
                }
                try {
                    Document document = documents.getCachedDocument(child);
                    String text = document != null ? document.getText() : VfsUtilCore.loadText(child);
                    ConfigurationFile.fromPath(child.getPath(), text).ifPresent(files::add);
                } catch (IOException e) {
                    diagnostics.add(Diagnostic.error(
                            Diagnostic.Code.UNREADABLE_FILE, "File could not be read", child.getPath(), 0));
                }
            }
            return new Collected(files, diagnostics);
        }).executeSynchronously();
    }
}
