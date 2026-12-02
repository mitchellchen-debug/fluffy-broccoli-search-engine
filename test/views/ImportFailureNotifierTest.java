package views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import controllers.ImportTracker;
import controllers.MockFileImporter;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class ImportFailureNotifierTest {

    private static final Path FILE = Path.of("notes.txt");

    private final MockFileImporter importer = new MockFileImporter();
    private final ImportTracker tracker = new ImportTracker(importer);
    private final List<String> shown = new ArrayList<>();

    ImportFailureNotifierTest() {
        new ImportFailureNotifier(tracker, shown::add);
    }

    /** Waits until the GUI thread has run everything queued so far. */
    private void waitForGui() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }

    @Test
    void failedImportShowsATitleAndReason() throws Exception {
        tracker.start(FILE, "Notes");

        importer.last().fail("disk full");
        waitForGui();

        assertEquals(List.of("Could not import \"Notes\": disk full"), shown);
    }

    @Test
    void failureReportedOnABackgroundThreadIsStillShown() throws Exception {
        tracker.start(FILE, "Notes");
        Thread worker = new Thread(() -> importer.last().fail("unreadable"));
        worker.start();
        worker.join();
        waitForGui();

        assertEquals(1, shown.size());
    }

    @Test
    void finishedAndCancelledImportsShowNothing() throws Exception {
        tracker.start(FILE, "A");
        tracker.start(FILE, "B");
        importer.getStarted().get(0).finish();
        importer.getStarted().get(1).cancel();
        importer.getStarted().get(1).confirmCancelled();
        waitForGui();

        assertTrue(shown.isEmpty());
    }
}