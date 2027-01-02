package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.components.StoragePathMacros;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.util.xmlb.annotations.Attribute;
import com.intellij.util.xmlb.annotations.Tag;
import com.intellij.util.xmlb.annotations.XCollection;
import io.github.pavanraotk.configtrace.core.ColumnLabels;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/**
 * Per-project choices that survive IDE restarts (CT-105, CT-203): the analysis mode, the flat or tree
 * view, and the manually selected files with their column names, in column order.
 *
 * <p>Kept in the workspace file, which is local to the user and not meant for version control. Holds
 * paths and column names only, never configuration values.
 */
@Service(Service.Level.PROJECT)
@State(name = "ConfigTraceSettings", storages = @Storage(StoragePathMacros.WORKSPACE_FILE))
public final class ConfigTraceSettings implements PersistentStateComponent<ConfigTraceSettings.SettingsState> {

    /** Serialised form. Public and mutable because IntelliJ's XML serialiser requires it. */
    public static final class SettingsState {
        @Attribute
        public String mode = AnalysisMode.AUTOMATIC.name();

        @Attribute
        public String view = ViewMode.FLAT.name();

        @XCollection(style = XCollection.Style.v2)
        public List<FileState> files = new ArrayList<>();
    }

    /** One selected file; {@code path} is relative to the project folder when inside it, otherwise a URL. */
    @Tag("file")
    public static final class FileState {
        @Attribute
        public String path = "";

        @Attribute
        public String label = "";
    }

    private final Project project;
    private AnalysisMode mode = AnalysisMode.AUTOMATIC;
    private ViewMode view = ViewMode.FLAT;
    private List<SelectedFile> files = List.of();

    public ConfigTraceSettings(Project project) {
        this.project = project;
    }

    static ConfigTraceSettings getInstance(Project project) {
        return project.getService(ConfigTraceSettings.class);
    }

    synchronized AnalysisMode mode() {
        return mode;
    }

    synchronized void setMode(AnalysisMode mode) {
        this.mode = mode;
    }

    synchronized ViewMode view() {
        return view;
    }

    synchronized void setView(ViewMode view) {
        this.view = view;
    }

    /** Selected files in column order. */
    synchronized List<SelectedFile> files() {
        return files;
    }

    synchronized void setFiles(List<SelectedFile> files) {
        this.files = List.copyOf(files);
    }

    @Override
    public synchronized @NotNull SettingsState getState() {
        SettingsState state = new SettingsState();
        state.mode = mode.name();
        state.view = view.name();
        for (SelectedFile file : files) {
            FileState saved = new FileState();
            saved.path = toStoredPath(project.getBasePath(), file.url());
            saved.label = file.label();
            state.files.add(saved);
        }
        return state;
    }

    /** Tolerates hand-edited or damaged state: unusable entries are dropped and bad labels replaced. */
    @Override
    public synchronized void loadState(@NotNull SettingsState state) {
        mode = AnalysisMode.MANUAL.name().equals(state.mode) ? AnalysisMode.MANUAL : AnalysisMode.AUTOMATIC;
        view = ViewMode.TREE.name().equals(state.view) ? ViewMode.TREE : ViewMode.FLAT;
        List<SelectedFile> loaded = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        Set<String> urls = new HashSet<>();
        for (FileState saved : state.files) {
            String url = toUrl(project.getBasePath(), saved.path);
            if (url == null || !urls.add(url)) {
                continue;
            }
            String label = ColumnLabels.problem(saved.label, labels) == null
                    ? ColumnLabels.clean(saved.label)
                    : ColumnLabels.suggest(saved.path, labels);
            labels.add(label);
            loaded.add(new SelectedFile(url, label));
        }
        files = List.copyOf(loaded);
    }

    static String toStoredPath(String basePath, String url) {
        String path = VfsUtilCore.urlToPath(url);
        boolean insideProject = basePath != null
                && url.equals(VfsUtilCore.pathToUrl(path))
                && FileUtil.isAncestor(basePath, path, true);
        return insideProject ? FileUtil.getRelativePath(basePath, path, '/') : url;
    }

    /** Returns null if the stored path cannot be resolved. */
    static String toUrl(String basePath, String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            return null;
        }
        if (storedPath.contains("://")) {
            return storedPath;
        }
        return basePath == null ? null : VfsUtilCore.pathToUrl(basePath + "/" + storedPath);
    }
}
