package app;

import java.io.IOException;
import java.nio.file.Path;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import models.DocumentStore;
import models.FileDocumentStore;
import views.MainFrame;

/**
 * Starts the app: opens the document store on disk and shows the main frame.
 * Imported documents are saved in {@code ~/.local-search-engine}, so they are still there
 * after the app is closed and opened again.
 */
public class App {

    static final Path DATA_DIR = Path.of(System.getProperty("user.home"), ".local-search-engine");

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            useCrossPlatformLookAndFeel();
            try {
                new MainFrame(openStore(DATA_DIR)).setVisible(true);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "Could not open the document folder " + DATA_DIR + ":\n"
                        + e.getMessage(), "Local Search Engine", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    /**
     * Uses the same Metal look and feel on every OS. Without this, macOS uses Aqua, which draws
     * the search tabs as a centered segmented control and every button as a large rounded pill.
     */
    static void useCrossPlatformLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            // Keep the default look and feel; the app still works.
        }
    }

    /** Opens (or creates) the store in {@code dataDir}, loading every document saved there before. */
    static DocumentStore openStore(Path dataDir) throws IOException {
        return new FileDocumentStore(dataDir);
    }
}
