package controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ImportTrackerTest {

    private static final Path FILE = Path.of("notes.txt");

    private final MockFileImporter importer = new MockFileImporter();
    private final ImportTracker tracker = new ImportTracker(importer);

    private List<String> runningTitles() {
        return tracker.getRunning().stream().map(ImportTracker.Progress::title).toList();
    }

    @Test
    void startsWithNothingRunning() {
        assertTrue(tracker.getRunning().isEmpty());
    }

    @Test
    void startedImportShowsAtZeroUnderItsTrimmedTitle() {
        tracker.start(FILE, "  Notes ");

        assertEquals(List.of(new ImportTracker.Progress("Notes", 0)), tracker.getRunning());
        assertEquals("Notes", importer.last().getTitle());
        assertEquals(FILE, importer.last().getFile());
        assertTrue(tracker.isImporting("Notes"));
    }

    @Test
    void progressUpdatesThePercentage() {
        tracker.start(FILE, "Notes");
        importer.last().reportProgress(40);
        assertEquals(40, tracker.getRunning().get(0).percent());
    }

    @Test
    void progressIsKeptBetween0And100() {
        tracker.start(FILE, "Notes");
        importer.last().reportProgress(150);
        assertEquals(100, tracker.getRunning().get(0).percent());
        importer.last().reportProgress(-5);
        assertEquals(0, tracker.getRunning().get(0).percent());
    }

    @Test
    void finishedImportDisappears() {
        tracker.start(FILE, "Notes");
        importer.last().finish();
        assertTrue(tracker.getRunning().isEmpty());
        assertEquals(false, tracker.isImporting("Notes"));
    }

    @Test
    void cancelOnlyAsksTheImporterToStopAndTheRowStaysUntilItReportsBack() {
        tracker.start(FILE, "Notes");

        tracker.cancel("Notes");

        assertTrue(importer.last().isCancelled());
        assertTrue(tracker.isImporting("Notes")); // still winding down

        importer.last().confirmCancelled();

        assertTrue(tracker.getRunning().isEmpty());
        tracker.cancel("Nothing"); // unknown title: nothing happens
    }

    @Test
    void importThatFinishesDespiteBeingCancelledIsStillRemoved() {
        tracker.start(FILE, "Notes");
        tracker.cancel("Notes");

        importer.last().finish(); // the cancel came too late

        assertTrue(tracker.getRunning().isEmpty());
    }

    @Test
    void failedImportDisappearsAndReportsTheMessage() {
        List<String> failures = new ArrayList<>();
        tracker.addFailureListener((title, message) -> failures.add(title + ": " + message));
        tracker.start(FILE, "Notes");

        importer.last().fail("disk full");

        assertTrue(tracker.getRunning().isEmpty());
        assertEquals(List.of("Notes: disk full"), failures);
    }

    @Test
    void sameTitleCannotBeImportedTwiceAtOnce() {
        tracker.start(FILE, "Notes");

        assertThrows(IllegalStateException.class, () -> tracker.start(FILE, " Notes"));
        assertEquals(1, importer.getStarted().size());

        importer.last().finish();
        tracker.start(FILE, "Notes"); // allowed again once the first one is done
        assertEquals(2, importer.getStarted().size());
    }

    @Test
    void lateCallbackFromAnOldImportIsIgnored() {
        tracker.start(FILE, "Notes");
        MockFileImporter.MockJob old = importer.last();
        old.finish();
        tracker.start(FILE, "Notes");

        old.reportProgress(90);

        assertEquals(0, tracker.getRunning().get(0).percent());
    }

    @Test
    void rowsAreSortedByTitle() {
        tracker.start(FILE, "banana");
        tracker.start(FILE, "Cherry");
        tracker.start(FILE, "apple");
        assertEquals(List.of("apple", "banana", "Cherry"), runningTitles());
    }

    @Test
    void changeListenersAreToldAboutEveryChange() {
        List<String> calls = new ArrayList<>();
        tracker.addChangeListener(() -> calls.add("changed"));

        tracker.start(FILE, "Notes");
        importer.last().reportProgress(50);
        importer.last().finish();

        assertEquals(3, calls.size());
    }
}