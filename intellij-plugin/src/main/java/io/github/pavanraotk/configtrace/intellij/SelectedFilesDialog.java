package io.github.pavanraotk.configtrace.intellij;

import com.intellij.openapi.fileChooser.FileChooser;
import com.intellij.openapi.fileChooser.FileChooserDescriptor;
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.ui.ValidationInfo;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.JBColor;
import com.intellij.ui.ToolbarDecorator;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.table.JBTable;
import com.intellij.util.ui.JBUI;
import io.github.pavanraotk.configtrace.core.model.ConfigurationFile;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import org.jetbrains.annotations.Nullable;

/** Adds, removes, reorders and names the files for manual comparison (CT-102, CT-103). */
final class SelectedFilesDialog extends DialogWrapper {

    private final Project project;
    private final SelectedFilesModel model;
    private final JBTable table;
    private final JBLabel message = new JBLabel(
            "Files are compared independently: nothing is inherited or overridden between them.");

    SelectedFilesDialog(Project project, List<SelectedFile> files) {
        super(project);
        this.project = project;
        this.model = new SelectedFilesModel(project, files);
        this.table = new JBTable(model);
        setTitle("Select Configuration Files");
        setOKButtonText("Compare");
        init();
        initValidation();
    }

    List<SelectedFile> files() {
        return model.files();
    }

    @Override
    protected JComponent createCenterPanel() {
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.getEmptyText().setText("Add the YAML or properties files to compare");
        table.getColumnModel().getColumn(SelectedFilesModel.FILE_COLUMN).setPreferredWidth(JBUI.scale(430));
        table.getColumnModel().getColumn(SelectedFilesModel.LABEL_COLUMN).setPreferredWidth(JBUI.scale(170));
        table.getColumnModel().getColumn(SelectedFilesModel.FILE_COLUMN).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable t, Object value, boolean selected, boolean focused, int row, int column) {
                super.getTableCellRendererComponent(t, value, selected, focused, row, column);
                setToolTipText(model.fullPath(row));
                if (!selected) {
                    setForeground(model.isFound(row) ? t.getForeground() : JBColor.RED);
                }
                return this;
            }
        });

        // Remove, Move Up and Move Down come from the model being an EditableModel.
        JPanel tablePanel = ToolbarDecorator.createDecorator(table)
                .setAddAction(button -> addFiles())
                .setAddActionName("Add Files…")
                .createPanel();
        tablePanel.setPreferredSize(JBUI.size(620, 240));

        JPanel panel = new JPanel(new BorderLayout(0, JBUI.scale(6)));
        panel.add(tablePanel, BorderLayout.CENTER);
        panel.add(message, BorderLayout.SOUTH);
        return panel;
    }

    private void addFiles() {
        FileChooserDescriptor descriptor = FileChooserDescriptorFactory.multiFiles()
                .withTitle("Select Configuration Files")
                .withDescription("Choose one or more .yml, .yaml or .properties files. Repeat to add files from other folders.")
                .withExtensionFilter("YAML and properties files", ConfigurationFile.SUPPORTED_EXTENSIONS.toArray(String[]::new));
        VirtualFile[] chosen = FileChooser.chooseFiles(descriptor, getContentPanel(), project, ProjectUtil.guessProjectDir(project));
        List<VirtualFile> supported = List.of(chosen).stream()
                .filter(file -> !file.isDirectory() && ConfigurationFile.isSupportedExtension(file.getExtension()))
                .toList();
        int unsupported = chosen.length - supported.size();
        int duplicates = model.add(supported);
        if (unsupported + duplicates > 0) {
            message.setText((duplicates > 0 ? "Skipped, already selected: " + duplicates + ". " : "")
                    + (unsupported > 0 ? "Skipped, not a .yml, .yaml or .properties file: " + unsupported + "." : ""));
        }
    }

    @Override
    public JComponent getPreferredFocusedComponent() {
        return table;
    }

    @Override
    protected @Nullable ValidationInfo doValidate() {
        String problem = model.problem();
        return problem == null ? null : new ValidationInfo(problem, table);
    }
}
