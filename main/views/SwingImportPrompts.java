package views;

import controllers.ImportPrompts;
import java.awt.Component;
import java.nio.file.Path;
import java.util.Optional;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The real import popups: a file chooser, a title prompt, a replace question and messages. */
final class SwingImportPrompts implements ImportPrompts {

    private static final String DIALOG_TITLE = "Import document";

    private final Component parent;

    SwingImportPrompts(Component parent) {
        this.parent = parent;
    }

    @Override
    public Optional<Path> chooseFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(DIALOG_TITLE);
        chooser.setFileFilter(new FileNameExtensionFilter("Text files (*.txt)", "txt"));
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return Optional.empty();
        }
        return Optional.of(chooser.getSelectedFile().toPath());
    }

    @Override
    public Optional<String> askTitle(String suggested) {
        Object answer = JOptionPane.showInputDialog(parent, "Title for this document:", DIALOG_TITLE,
                JOptionPane.QUESTION_MESSAGE, null, null, suggested);
        return Optional.ofNullable((String) answer); // null means the user cancelled
    }

    @Override
    public boolean confirmReplace(String title) {
        int choice = JOptionPane.showConfirmDialog(parent,
                "\"" + title + "\" already exists. Replace it with the new file?",
                DIALOG_TITLE, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        return choice == JOptionPane.YES_OPTION;
    }

    @Override
    public void showMessage(String message) {
        JOptionPane.showMessageDialog(parent, message, DIALOG_TITLE, JOptionPane.INFORMATION_MESSAGE);
    }
}