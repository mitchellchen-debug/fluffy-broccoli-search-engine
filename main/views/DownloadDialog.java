package views;

import controllers.ExportService;
import java.awt.Component;
import java.io.IOException;
import java.nio.file.Path;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import models.Document;

/** Chooses a destination and exports a document without blocking the GUI thread. */
public final class DownloadDialog {

    private DownloadDialog() {
    }

    public static void show(Component parent, Document document) {
        show(parent, document, new ExportService());
    }

    /** Package-visible overload used by tests and by the viewer. */
    static void show(Component parent, Document document, ExportService exporter) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Download document");

        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path destination = chooser.getSelectedFile().toPath();
        if (destination.toFile().exists()) {
            int answer = JOptionPane.showConfirmDialog(
                    parent,
                    "The file already exists. Overwrite it?",
                    "Confirm overwrite",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) {
                return;
            }
        }

        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            @Override
            protected Void doInBackground() throws IOException {
                exporter.export(document, destination);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(
                            parent,
                            "Document downloaded successfully.",
                            "Download complete",
                            JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception error) {
                    Throwable cause = error.getCause() == null ? error : error.getCause();
                    String message = cause.getMessage() == null
                            ? cause.toString()
                            : cause.getMessage();
                    JOptionPane.showMessageDialog(
                            parent,
                            message,
                            "Download failed",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }
}
