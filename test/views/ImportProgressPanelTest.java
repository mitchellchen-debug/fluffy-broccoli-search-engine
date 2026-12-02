package views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import controllers.ImportTracker;
import controllers.MockFileImporter;
import java.nio.file.Path;
import java.util.List;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ImportProgressPanelTest {

    private static final Path FILE = Path.of("notes.txt");

    private final MockFileImporter importer = new MockFileImporter();
    private final ImportTracker tracker = new ImportTracker(importer);
    private ImportProgressPanel panel;

    @BeforeEach
    void setUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> panel = new ImportProgressPanel(tracker));
    }

    /** Waits until the GUI thread has run everything queued so far. */
    private void waitForGui() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }

    @Test
    void startsEmpty() {
        assertTrue(panel.getTitles().isEmpty());
    }

    @Test
    void startedImportShowsARowAtZeroPercent() throws Exception {
        tracker.start(FILE, "Notes");
        waitForGui();

        assertEquals(List.of("Notes"), panel.getTitles());
        assertEquals(0, panel.getBar("Notes").getValue());
    }

    @Test
    void progressMovesTheBar() throws Exception {
        tracker.start(FILE, "Notes");
        importer.last().reportProgress(40);
        waitForGui();

        assertEquals(40, panel.getBar("Notes").getValue());
    }

    @Test
    void finishedImportRemovesItsRow() throws Exception {
        tracker.start(FILE, "Notes");
        importer.last().finish();
        waitForGui();

        assertTrue(panel.getTitles().isEmpty());
    }

    @Test
    void rowsStaySortedWhenOneIsAddedInTheMiddle() throws Exception {
        tracker.start(FILE, "apple");
        tracker.start(FILE, "Cherry");
        waitForGui();

        tracker.start(FILE, "banana");
        waitForGui();

        assertEquals(List.of("apple", "banana", "Cherry"), panel.getTitles());
    }

    @Test
    void otherRowsKeepTheirProgressWhenOneEnds() throws Exception {
        tracker.start(FILE, "A");
        tracker.start(FILE, "B");
        importer.getStarted().get(0).reportProgress(30);
        importer.getStarted().get(1).reportProgress(60);
        importer.getStarted().get(0).finish();
        waitForGui();

        assertEquals(List.of("B"), panel.getTitles());
        assertEquals(60, panel.getBar("B").getValue());
    }

    @Test
    void xButtonAsksToCancelAndDisablesItselfUntilTheImportStops() throws Exception {
        tracker.start(FILE, "Notes");
        waitForGui();
        JButton x = panel.getCancelButton("Notes");

        SwingUtilities.invokeAndWait(x::doClick);

        assertTrue(importer.last().isCancelled());
        assertFalse(x.isEnabled());
        assertEquals(List.of("Notes"), panel.getTitles()); // still winding down

        importer.last().confirmCancelled();
        waitForGui();

        assertTrue(panel.getTitles().isEmpty());
    }

    @Test
    void importStartedOnABackgroundThreadStillShowsUp() throws Exception {
        Thread worker = new Thread(() -> tracker.start(FILE, "Notes"));
        worker.start();
        worker.join();
        waitForGui();

        assertEquals(List.of("Notes"), panel.getTitles());
    }
}