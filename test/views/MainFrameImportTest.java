package views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import controllers.ImportTracker;
import controllers.MockFileImporter;
import models.InMemoryDocumentStore;

class MainFrameImportTest {

    private final InMemoryDocumentStore store = new InMemoryDocumentStore();
    private final MockFileImporter importer = new MockFileImporter();
    private final ImportTracker tracker = new ImportTracker(importer);

    @BeforeEach
    void checkDisplay() {
        assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
    }

    private MainFrame createFrame(java.util.function.Supplier<MainFrame> factory) throws Exception {
        MainFrame[] frame = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> frame[0] = factory.get());
        return frame[0];
    }

    @Test
    void importsStartedOnTheSharedTrackerAppearInTheDocumentList() throws Exception {
        MainFrame frame = createFrame(() -> new MainFrame(store, tracker));

        tracker.start(Path.of("notes.txt"), "Notes");
        importer.last().reportProgress(25);
        SwingUtilities.invokeAndWait(() -> { }); // wait for queued GUI updates

        ImportProgressPanel progress = frame.getDocumentList().getProgressPanel();
        assertEquals(List.of("Notes"), progress.getTitles());
        assertEquals(25, progress.getBar("Notes").getValue());
    }

    @Test
    void frameWithoutATrackerStillOpensWithNoImportsRunning() throws Exception {
        MainFrame frame = createFrame(() -> new MainFrame(store));

        assertTrue(frame.getDocumentList().getProgressPanel().getTitles().isEmpty());
    }
}