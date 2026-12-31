package io.github.pavanraotk.configtrace.intellij;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionToolbar;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonShortcuts;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.actionSystem.Separator;
import com.intellij.openapi.actionSystem.ToggleAction;
import com.intellij.openapi.fileChooser.FileChooser;
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory;
import com.intellij.openapi.fileEditor.OpenFileDescriptor;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.ui.SimpleToolWindowPanel;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.DocumentAdapter;
import com.intellij.ui.EditorNotificationPanel;
import com.intellij.ui.InlineBanner;
import com.intellij.ui.JBSplitter;
import com.intellij.ui.SearchTextField;
import com.intellij.ui.SimpleListCellRenderer;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.components.ActionLink;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBList;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.table.JBTable;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.StatusText;
import io.github.pavanraotk.configtrace.core.analysis.ConfigurationAnalyzer;
import io.github.pavanraotk.configtrace.core.analysis.IndependentFileAnalyzer;
import io.github.pavanraotk.configtrace.core.export.MatrixExporter;
import io.github.pavanraotk.configtrace.core.model.ComparisonCell;
import io.github.pavanraotk.configtrace.core.model.ComparisonRequest;
import io.github.pavanraotk.configtrace.core.model.ComparisonResult;
import io.github.pavanraotk.configtrace.core.model.ComparisonRow;
import io.github.pavanraotk.configtrace.core.model.ComparisonStatus;
import io.github.pavanraotk.configtrace.core.model.Diagnostic;
import io.github.pavanraotk.configtrace.core.model.FileColumn;
import io.github.pavanraotk.configtrace.core.model.Origin;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableRowSorter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/**
 * The ConfigTrace tool window: root selector, refresh, profile selection, summary, search, filters,
 * matrix and diagnostics (PRD section 9). Analysis runs in a cancellable background task (NFR-001).
 */
final class ConfigTracePanel extends SimpleToolWindowPanel implements Disposable {

    /** CT-101. States a limit of the analysis, not that an override was found. */
    static final String SCOPE_NOTICE = "File-based configuration only. Runtime overrides from environment variables, "
            + "system properties, command-line arguments and external configuration sources are not evaluated.";

    /** What one background run produces. */
    private record Analysis(ComparisonResult result, List<Diagnostic> collectionDiagnostics) {}

    private final Project project;
    private final ConfigTraceSettings settings;
    private final ConfigurationAnalyzer analyzer = new ConfigurationAnalyzer();
    private final IndependentFileAnalyzer fileAnalyzer = new IndependentFileAnalyzer();

    private final MatrixTableModel tableModel = new MatrixTableModel();
    private final JBTable table = new JBTable(tableModel) {
        @Override
        protected @NotNull JTableHeader createDefaultTableHeader() {
            return new JBTableHeader() {
                @Override
                public String getToolTipText(@NotNull MouseEvent e) {
                    int column = columnAtPoint(e.getPoint());
                    return column < 0 ? null : columnToolTip(convertColumnIndexToModel(column));
                }
            };
        }
    };
    private final TableRowSorter<MatrixTableModel> sorter = new TableRowSorter<>(tableModel);
    private final Set<String> revealedKeys = new HashSet<>();
    /** Profiles the user turned off (US-010). Stored as exclusions so profiles added later are compared by default. */
    private final Set<String> excludedProfiles = new TreeSet<>();

    private final SearchTextField search = new SearchTextField(false);
    private final JBCheckBox absentFilter = new JBCheckBox("Absent");
    private final JBCheckBox differentFilter = new JBCheckBox("Different");
    private final JBCheckBox inheritedFilter = new JBCheckBox("Inherited");
    private final JBCheckBox unknownFilter = new JBCheckBox("Unknown / unsupported");
    private final InlineBanner scopeBanner =
            new InlineBanner(SCOPE_NOTICE, EditorNotificationPanel.Status.Info).showCloseButton(false);
    private final ComboBox<AnalysisMode> modeSelector = new ComboBox<>(AnalysisMode.values());
    private final ActionLink selectFilesLink = new ActionLink("Select files…", (ActionListener) e -> chooseFiles());
    private final JBLabel rootLabel = new JBLabel();
    private final JBLabel profilesLabel = new JBLabel();
    private final JBLabel summaryLabel = new JBLabel();
    private final DefaultListModel<String> diagnosticsModel = new DefaultListModel<>();

    private VirtualFile root;
    private ComparisonResult result;
    private int generation;
    private boolean disposed;

    ConfigTracePanel(Project project) {
        this(project, ConfigFileCollector.defaultRoot(project));
    }

    ConfigTracePanel(Project project, VirtualFile root) {
        super(true, true);
        this.project = project;
        this.settings = ConfigTraceSettings.getInstance(project);
        this.root = root;

        table.setRowSorter(sorter);
        table.setDefaultRenderer(Object.class, new MatrixCellRenderer(revealedKeys));
        table.setShowGrid(false);
        table.getEmptyText().setText("Refresh to analyse configuration");
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    navigateToSelectedCell();
                }
            }
        });

        search.addDocumentListener(new DocumentAdapter() {
            @Override
            protected void textChanged(@NotNull DocumentEvent e) {
                applyFilters();
            }
        });
        for (JBCheckBox filter : List.of(absentFilter, differentFilter, inheritedFilter, unknownFilter)) {
            filter.addActionListener(e -> applyFilters());
        }

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(8), 0));
        filters.add(search);
        filters.add(new JBLabel("Show only:"));
        filters.add(absentFilter);
        filters.add(differentFilter);
        filters.add(inheritedFilter);
        filters.add(unknownFilter);

        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(JBUI.Borders.empty(4, 8));
        JPanel info = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(16), 0));
        JBLabel modeLabel = new JBLabel("Compare:");
        modeLabel.setLabelFor(modeSelector);
        modeSelector.setRenderer(new SimpleListCellRenderer<>() {
            @Override
            public void customize(
                    @NotNull JList<? extends AnalysisMode> list, AnalysisMode mode, int index, boolean selected, boolean focused) {
                setText(mode == null ? "" : mode.label());
            }
        });
        modeSelector.setSelectedItem(settings.mode());
        modeSelector.addActionListener(e -> setMode(modeSelector.getItem()));
        JPanel source = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(8), 0));
        source.add(modeLabel);
        source.add(modeSelector);
        source.add(selectFilesLink);
        source.add(rootLabel);
        info.add(profilesLabel);
        info.add(summaryLabel);
        header.add(source, BorderLayout.NORTH);
        header.add(info, BorderLayout.CENTER);
        header.add(filters, BorderLayout.SOUTH);

        JBSplitter splitter = new JBSplitter(true, 0.8f);
        splitter.setFirstComponent(new JBScrollPane(table));
        JBList<String> diagnostics = new JBList<>(diagnosticsModel);
        diagnostics.getEmptyText().setText("No diagnostics");
        splitter.setSecondComponent(new JBScrollPane(diagnostics));

        JPanel content = new JPanel(new BorderLayout());
        JPanel top = new JPanel(new BorderLayout());
        top.add(scopeBanner, BorderLayout.NORTH);
        top.add(header, BorderLayout.CENTER);
        content.add(top, BorderLayout.NORTH);
        content.add(splitter, BorderLayout.CENTER);
        setContent(content);
        setToolbar(createToolbar().getComponent());
        updateRootLabel();
        updateModeControls();
    }

    private boolean manual() {
        return settings.mode() == AnalysisMode.MANUAL;
    }

    /** Switches mode and re-analyses. The other mode's folder, profiles and files are kept (CT-105). */
    void setMode(AnalysisMode mode) {
        if (mode == null || mode == settings.mode()) {
            return;
        }
        settings.setMode(mode);
        modeSelector.setSelectedItem(mode);
        resetResult();
        updateModeControls();
        refresh();
    }

    /** Replaces the manually selected files and compares them. */
    void setSelectedFiles(List<SelectedFile> files) {
        settings.setFiles(files);
        resetResult();
        refresh();
    }

    private void chooseFiles() {
        SelectedFilesDialog dialog = new SelectedFilesDialog(project, settings.files());
        if (dialog.showAndGet()) {
            setSelectedFiles(dialog.files());
        }
    }

    /** Clears the matrix, so results for one set of files are never shown as another's, and re-masks secrets. */
    private void resetResult() {
        result = null;
        revealedKeys.clear();
        tableModel.setResult(null);
        diagnosticsModel.clear();
        summaryLabel.setText("");
        summaryLabel.setIcon(null);
        updateProfilesLabel();
    }

    private void updateModeControls() {
        boolean manual = manual();
        selectFilesLink.setVisible(manual);
        rootLabel.setVisible(!manual);
        // Selected files never inherit; the checkbox keeps its state for when automatic mode returns.
        inheritedFilter.setEnabled(!manual);
        inheritedFilter.setToolTipText(manual ? "Selected files are compared independently, so nothing is inherited" : null);
    }

    private String columnToolTip(int modelColumn) {
        FileColumn file = tableModel.fileAt(modelColumn);
        return file == null ? null : ConfigFileCollector.fullPath(file.path());
    }

    private ActionToolbar createToolbar() {
        DefaultActionGroup group = new DefaultActionGroup();
        group.add(action("Refresh", "Re-analyse configuration, including unsaved edits", AllIcons.Actions.Refresh, this::refresh));
        group.add(action("Choose Configuration Folder…", "Analyse a different configuration root", AllIcons.Nodes.Folder, this::chooseRoot, () -> !manual()));
        group.add(action("Select Files…", "Choose, name and order the files to compare in manual mode",
                AllIcons.Actions.AddFile, this::chooseFiles, this::manual));
        group.add(new ProfilesGroup());
        group.addSeparator();

        DumbAwareAction copyMarkdown = action("Copy as Markdown", "Copy selected or visible rows as a Markdown table (secrets masked)",
                AllIcons.Actions.Copy, () -> copy(MatrixExporter.Format.MARKDOWN));
        copyMarkdown.registerCustomShortcutSet(CommonShortcuts.getCopy(), table, this);
        group.add(copyMarkdown);
        group.add(action("Copy as TSV", "Copy selected or visible rows as tab-separated values (secrets masked)",
                AllIcons.FileTypes.Text, () -> copy(MatrixExporter.Format.TSV)));
        group.add(action("Reveal or Mask Selected Values", "Toggle masking of the selected sensitive rows",
                AllIcons.Actions.Show, this::toggleReveal));

        ActionToolbar toolbar = ActionManager.getInstance().createActionToolbar("ConfigTrace", group, false);
        toolbar.setTargetComponent(this);
        return toolbar;
    }

    private static DumbAwareAction action(String text, String description, Icon icon, Runnable runnable) {
        return action(text, description, icon, runnable, () -> true);
    }

    private static DumbAwareAction action(
            String text, String description, Icon icon, Runnable runnable, BooleanSupplier enabled) {
        return new DumbAwareAction(text, description, icon) {
            @Override
            public void update(@NotNull AnActionEvent e) {
                e.getPresentation().setEnabled(enabled.getAsBoolean());
            }

            @Override
            public void actionPerformed(@NotNull AnActionEvent e) {
                runnable.run();
            }

            @Override
            public @NotNull ActionUpdateThread getActionUpdateThread() {
                return ActionUpdateThread.EDT;
            }
        };
    }

    private Function<ProgressIndicator, Analysis> automaticAnalysis() {
        VirtualFile analysedRoot = root;
        Set<String> excluded = Set.copyOf(excludedProfiles);
        return indicator -> {
            ConfigFileCollector.Collected collected = ConfigFileCollector.collect(analysedRoot);
            String rootPath = ConfigFileCollector.displayPath(project, analysedRoot);
            return new Analysis(
                    analyzer.analyze(ComparisonRequest.excluding(rootPath, collected.files(), excluded), indicator::isCanceled),
                    collected.diagnostics());
        };
    }

    private Function<ProgressIndicator, Analysis> manualAnalysis() {
        List<SelectedFile> files = settings.files();
        return indicator -> new Analysis(
                fileAnalyzer.analyze(ConfigFileCollector.collectSelected(project, files), indicator::isCanceled),
                List.of()); // file problems are already part of the result
    }

    /** Re-reads and re-parses the files for the current mode and rebuilds the matrix (FR-010, CT-102). */
    void refresh() {
        int current = ++generation;
        Function<ProgressIndicator, Analysis> analysis = manual() ? manualAnalysis() : automaticAnalysis();
        table.getEmptyText().setText("Analysing configuration…");

        new Task.Backgroundable(project, "Analysing Spring Boot configuration", true) {
            private Analysis analysed;

            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                analysed = analysis.apply(indicator);
            }

            @Override
            public void onSuccess() {
                if (!disposed && current == generation) {
                    show(analysed.result(), analysed.collectionDiagnostics());
                }
            }

            @Override
            public void onCancel() {
                if (!disposed && current == generation) {
                    table.getEmptyText().setText("Analysis cancelled");
                }
            }
        }.queue();
    }

    private void show(ComparisonResult analysed, List<Diagnostic> collectionDiagnostics) {
        result = analysed;
        tableModel.setResult(analysed);
        applyFilters();

        diagnosticsModel.clear();
        for (Diagnostic d : collectionDiagnostics) {
            diagnosticsModel.addElement(format(d));
        }
        for (Diagnostic d : analysed.diagnostics()) {
            diagnosticsModel.addElement(format(d));
        }

        long different = analysed.count(ComparisonStatus.DIFFERENT);
        long absent = analysed.count(ComparisonStatus.ABSENT);
        long unknown = analysed.count(ComparisonStatus.UNKNOWN);
        updateProfilesLabel();
        summaryLabel.setText(analysed.rows().size() + " properties · "
                + different + " different · " + absent + " absent · " + unknown + " unknown"
                + (analysed.complete() ? "" : " · analysis incomplete, see diagnostics"));
        summaryLabel.setIcon(analysed.complete() ? null : AllIcons.General.Warning);

        StatusText empty = table.getEmptyText();
        if (!analysed.hasBase()) {
            if (analysed.fileColumns().isEmpty()) {
                empty.setText("No files selected");
                empty.appendLine("Select files…", SimpleTextAttributes.LINK_PLAIN_ATTRIBUTES, e -> chooseFiles());
            } else if (analysed.rows().isEmpty()) {
                empty.setText("The selected files have no properties to compare; see diagnostics");
            } else {
                empty.setText("No properties match the current search and filters");
            }
        } else if (root == null || !root.isValid()) {
            empty.setText("Configuration folder " + ConfigFileCollector.DEFAULT_ROOT + " not found. Choose a folder from the toolbar.");
        } else if (analysed.rows().isEmpty() && analysed.discoveredProfiles().isEmpty() && analysed.diagnostics().size() <= 1) {
            empty.setText("No supported configuration files (application*.yml, *.yaml, *.properties) found");
        } else {
            empty.setText("No properties match the current search and filters");
        }
    }

    private void applyFilters() {
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        boolean absent = absentFilter.isSelected();
        boolean different = differentFilter.isSelected();
        boolean inherited = inheritedFilter.isEnabled() && inheritedFilter.isSelected();
        boolean unknown = unknownFilter.isSelected();
        boolean anyStatusFilter = absent || different || inherited || unknown;

        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends MatrixTableModel, ? extends Integer> entry) {
                ComparisonRow row = tableModel.row(entry.getIdentifier());
                // Search keys only, never values (FR-007).
                if (!query.isEmpty() && !row.key().toLowerCase(Locale.ROOT).contains(query)) {
                    return false;
                }
                if (!anyStatusFilter) {
                    return true;
                }
                return (absent && row.has(ComparisonStatus.ABSENT))
                        || (different && row.has(ComparisonStatus.DIFFERENT))
                        || (inherited && row.hasOrigin(Origin.INHERITED))
                        || (unknown && row.has(ComparisonStatus.UNKNOWN));
            }
        });
    }

    void navigateToSelectedCell() {
        int viewRow = table.getSelectedRow();
        int viewColumn = table.getSelectedColumn();
        if (viewRow < 0 || viewColumn < 0) {
            return;
        }
        int modelColumn = table.convertColumnIndexToModel(viewColumn);
        ComparisonCell cell = tableModel.cellAt(table.convertRowIndexToModel(viewRow), modelColumn);
        if (cell == null || cell.source() == null) {
            return; // FR-008: no valid source location
        }
        VirtualFile file = LocalFileSystem.getInstance().findFileByPath(cell.source().filePath());
        if (file != null) {
            new OpenFileDescriptor(project, file, Math.max(cell.source().line() - 1, 0), 0).navigate(true);
        }
    }

    private void chooseRoot() {
        VirtualFile chosen = FileChooser.chooseFile(
                FileChooserDescriptorFactory.createSingleFolderDescriptor(), project, root);
        if (chosen != null) {
            root = chosen;
            revealedKeys.clear();
            excludedProfiles.clear();
            updateRootLabel();
            refresh();
        }
    }

    void copy(MatrixExporter.Format format) {
        if (result == null) {
            return;
        }
        List<ComparisonRow> rows = new ArrayList<>();
        int[] selected = table.getSelectedRows();
        if (selected.length > 0) {
            for (int viewRow : selected) {
                rows.add(tableModel.row(table.convertRowIndexToModel(viewRow)));
            }
        } else {
            for (int viewRow = 0; viewRow < table.getRowCount(); viewRow++) {
                rows.add(tableModel.row(table.convertRowIndexToModel(viewRow)));
            }
        }
        String text = MatrixExporter.export(format, result, rows);
        CopyPasteManager.getInstance().setContents(new StringSelection(text));
    }

    private void toggleReveal() {
        for (int viewRow : table.getSelectedRows()) {
            ComparisonRow row = tableModel.row(table.convertRowIndexToModel(viewRow));
            if (row.sensitive() && !revealedKeys.remove(row.key())) {
                revealedKeys.add(row.key());
            }
        }
        table.repaint();
    }

    /** Turns a profile on or off and re-runs the analysis; the choice survives Refresh (FR-010). */
    void setProfileSelected(String profile, boolean selected) {
        boolean changed = selected ? excludedProfiles.remove(profile) : excludedProfiles.add(profile);
        if (changed) {
            refresh();
        }
    }

    void selectAllProfiles() {
        if (!excludedProfiles.isEmpty()) {
            excludedProfiles.clear();
            refresh();
        }
    }

    private boolean isProfileSelected(String profile) {
        return !excludedProfiles.contains(profile);
    }

    private void updateProfilesLabel() {
        if (result != null && !result.hasBase()) {
            List<String> labels = result.columns();
            profilesLabel.setText(labels.isEmpty() ? "" : "Files: " + String.join(", ", labels)
                    + (labels.size() == 1 ? " (select another file to compare)" : ""));
            profilesLabel.setIcon(null);
            return;
        }
        if (result == null || result.discoveredProfiles().isEmpty()) {
            profilesLabel.setText("");
            profilesLabel.setIcon(null);
            return;
        }
        int total = result.discoveredProfiles().size();
        List<String> selected = result.selectedProfiles();
        if (selected.isEmpty()) {
            profilesLabel.setText("Profiles: none selected, showing Base only");
            profilesLabel.setIcon(AllIcons.General.Warning);
        } else {
            profilesLabel.setText("Profiles: " + String.join(", ", selected)
                    + (selected.size() == total ? " (all)" : " (" + selected.size() + " of " + total + ")"));
            profilesLabel.setIcon(null);
        }
    }

    /** Toolbar drop-down with a checkbox per discovered profile (US-010, PRD section 9 item 2). */
    private final class ProfilesGroup extends ActionGroup implements DumbAware {

        ProfilesGroup() {
            super("Profiles", "Choose which profiles to compare", AllIcons.General.Filter);
            setPopup(true);
        }

        @Override
        public void update(@NotNull AnActionEvent e) {
            e.getPresentation().setEnabled(!manual());
        }

        @Override
        public AnAction @NotNull [] getChildren(@Nullable AnActionEvent e) {
            if (result == null || result.discoveredProfiles().isEmpty()) {
                return new AnAction[] {disabled("No profiles found; refresh to discover them")};
            }
            List<AnAction> children = new ArrayList<>();
            children.add(action("Select All Profiles", "Compare every discovered profile", null, ConfigTracePanel.this::selectAllProfiles));
            children.add(Separator.getInstance());
            for (String profile : result.discoveredProfiles()) {
                children.add(new ToggleAction(profile, "Include " + profile + " in the comparison", null) {
                    @Override
                    public boolean isSelected(@NotNull AnActionEvent event) {
                        return isProfileSelected(profile);
                    }

                    @Override
                    public void setSelected(@NotNull AnActionEvent event, boolean state) {
                        setProfileSelected(profile, state);
                    }

                    @Override
                    public boolean isDumbAware() {
                        return true;
                    }

                    @Override
                    public @NotNull ActionUpdateThread getActionUpdateThread() {
                        return ActionUpdateThread.EDT;
                    }
                });
            }
            return children.toArray(AnAction[]::new);
        }

        @Override
        public @NotNull ActionUpdateThread getActionUpdateThread() {
            return ActionUpdateThread.EDT;
        }

        private static AnAction disabled(String text) {
            return new DumbAwareAction(text) {
                @Override
                public void update(@NotNull AnActionEvent event) {
                    event.getPresentation().setEnabled(false);
                }

                @Override
                public void actionPerformed(@NotNull AnActionEvent event) {
                }

                @Override
                public @NotNull ActionUpdateThread getActionUpdateThread() {
                    return ActionUpdateThread.EDT;
                }
            };
        }
    }

    private void updateRootLabel() {
        rootLabel.setText("Configuration folder: " + (root == null
                ? ConfigFileCollector.DEFAULT_ROOT + " (not found)"
                : ConfigFileCollector.displayPath(project, root)));
    }

    private String format(Diagnostic d) {
        String location = d.filePath() == null ? "" : fileName(d.filePath())
                + (d.line() > 0 ? ":" + d.line() : "") + " · ";
        return d.severity() + " · " + location + d.message();
    }

    /** Selected files can share a name, so diagnostics add the column name and path in manual mode. */
    private String fileName(String path) {
        for (FileColumn file : result.fileColumns()) {
            if (file.path().equals(path)) {
                return file.label() + ": " + file.displayPath();
            }
        }
        return path.substring(path.lastIndexOf('/') + 1);
    }

    @TestOnly
    InlineBanner scopeBanner() {
        return scopeBanner;
    }

    @TestOnly
    JBCheckBox inheritedFilter() {
        return inheritedFilter;
    }

    @TestOnly
    List<String> diagnostics() {
        return Collections.list(diagnosticsModel.elements());
    }

    @TestOnly
    JBTable table() {
        return table;
    }

    @TestOnly
    SearchTextField search() {
        return search;
    }

    @TestOnly
    JBCheckBox differentFilter() {
        return differentFilter;
    }

    @TestOnly
    ComparisonResult result() {
        return result;
    }

    @TestOnly
    JBLabel profilesLabel() {
        return profilesLabel;
    }

    @TestOnly
    Set<String> revealedKeys() {
        return revealedKeys;
    }

    @Override
    public void dispose() {
        disposed = true;
        revealedKeys.clear();
    }
}
