package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.VFileProperty;
import com.intellij.openapi.vfs.VfsUtil;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.editor.Document;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.FileColumn;
import io.github.pavanraotk.configtrace.core.model.IndependentSource;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the configuration files in one configuration root, or takes individually selected ones, and
 * reads their text (FR-001, FR-010, CT-102).
 *
 * <p>Open files are read from the editor's in-memory document, so unsaved edits are included.
 * During discovery only direct children of the root are considered, so build output folders and symbolic links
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

    /** As {@link #displayPath(Project, VirtualFile)}, for a file that may no longer exist. */
    static String displayPath(Project project, String url) {
        VirtualFile projectDir = ProjectUtil.guessProjectDir(project);
        if (projectDir != null && FileUtil.startsWith(url, projectDir.getUrl())) {
            String relative = FileUtil.getRelativePath(projectDir.getUrl(), url, '/');
            if (relative != null) {
                return relative;
            }
        }
        return fullPath(url);
    }

    /** Returns the complete path, with the home folder shortened to {@code ~}. */
    static String fullPath(String url) {
        return FileUtil.getLocationRelativeToUserHome(FileUtil.toSystemDependentName(VfsUtilCore.urlToPath(url)));
    }

    /**
     * Reads individually selected files, in order (CT-102). A file that is missing or can't be read
     * becomes a source with a diagnostic, never an empty configuration.
     *
     * <p>Must not be called under a read action: it first syncs the files with the disk, so changes and
     * deletions made outside the IDE are seen.
     */
    static List<IndependentSource> collectSelected(Project project, List<SelectedFile> selected) {
        VirtualFileManager manager = VirtualFileManager.getInstance();
        List<VirtualFile> known = new ArrayList<>();
        for (SelectedFile file : selected) {
            VirtualFile found = manager.refreshAndFindFileByUrl(file.url());
            if (found != null) {
                known.add(found);
            }
        }
        VfsUtil.markDirtyAndRefresh(false, false, false, known.toArray(VirtualFile.EMPTY_ARRAY));

        return ReadAction.nonBlocking(() -> {
            List<IndependentSource> sources = new ArrayList<>();
            for (SelectedFile file : selected) {
                ProgressManager.checkCanceled();
                String path = VfsUtilCore.urlToPath(file.url());
                FileColumn column = new FileColumn(file.label(), path, displayPath(project, file.url()));
                sources.add(readSelected(column, manager.findFileByUrl(file.url())));
            }
            return sources;
        }).executeSynchronously();
    }

    private static IndependentSource readSelected(FileColumn column, VirtualFile file) {
        if (file == null || !file.isValid() || file.isDirectory()) {
            return IndependentSource.unavailable(column, Diagnostic.error(Diagnostic.Code.MISSING_FILE,
                    "Selected file not found; it may have been moved, renamed or deleted", column.path(), 0));
        }
        if (!ConfigurationFile.isSupportedExtension(file.getExtension())) {
            return IndependentSource.unavailable(column, Diagnostic.error(Diagnostic.Code.UNSUPPORTED_FILE_TYPE,
                    "Only .yml, .yaml and .properties files can be compared", column.path(), 0));
        }
        try {
            return IndependentSource.of(column, ConfigurationFile.independent(column.path(), readText(file)).orElseThrow());
        } catch (IOException e) {
            return IndependentSource.unavailable(column, Diagnostic.error(
                    Diagnostic.Code.UNREADABLE_FILE, "File could not be read", column.path(), 0));
        }
    }

    /** Returns the editor's text if the file is open there, so unsaved edits are included (FR-010). */
    private static String readText(VirtualFile file) throws IOException {
        Document document = FileDocumentManager.getInstance().getCachedDocument(file);
        return document != null ? document.getText() : VfsUtilCore.loadText(file);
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
            for (VirtualFile child : root.getChildren()) {
                ProgressManager.checkCanceled();
                if (child.isDirectory()
                        || child.is(VFileProperty.SYMLINK)
                        || !ConfigurationFile.isSupportedFileName(child.getName())) {
                    continue;
                }
                try {
                    ConfigurationFile.fromPath(child.getPath(), readText(child)).ifPresent(files::add);
                } catch (IOException e) {
                    diagnostics.add(Diagnostic.error(
                            Diagnostic.Code.UNREADABLE_FILE, "File could not be read", child.getPath(), 0));
                }
            }
            return new Collected(files, diagnostics);
        }).executeSynchronously();
    }
}
