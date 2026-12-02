package views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import controllers.ImportTracker;
import controllers.MockFileImporter;
import java.nio.file.Path;
import java.util.List;
import javax.swing.SwingUtilities;
import models.InMemoryDocumentStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DocumentListPanelImportTest {

    private static final Path FILE = Path.of("notes.txt");

    private final InMemoryDocumentStore store = new InMemoryDocumentStore();
    private final MockFileImporter importer = new MockFileImporter();
    private final ImportTracker tracker = new ImportTracker(importer);
    private DocumentListPanel panel;

    @BeforeEach
    void setUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> panel = new DocumentListPanel(store, tracker));
    }

    /** Waits until the GUI thread has run everything queued so far. */
    private void waitForGui() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }

    @Test
    void runningImportsAreShownInsideTheListPanel() throws Exception {
        tracker.start(FILE, "Notes");
        importer.last().reportProgress(40);
        waitForGui();

        ImportProgressPanel progress = panel.getProgressPanel();
        assertTrue(SwingUtilities.isDescendingFrom(progress, panel));
        assertEquals(List.of("Notes"), progress.getTitles());
        assertEquals(40, progress.getBar("Notes").getValue());
    }

    @Test
    void finishedImportDisappearsFromTheProgressRows() throws Exception {
        tracker.start(FILE, "Notes");
        importer.last().finish();
        waitForGui();

        assertTrue(panel.getProgressPanel().getTitles().isEmpty());
    }
}