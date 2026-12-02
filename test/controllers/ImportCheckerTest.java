package controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import models.InMemoryDocumentStore;
import org.junit.jupiter.api.Test;

class ImportCheckerTest {

    private final InMemoryDocumentStore store = new InMemoryDocumentStore();
    private final ImportTracker tracker = new ImportTracker(new MockFileImporter());
    private final ImportChecker checker = new ImportChecker(store, tracker);

    @Test
    void blankTitleIsRefused() {
        assertEquals(ImportChecker.Verdict.BLANK, checker.check(""));
        assertEquals(ImportChecker.Verdict.BLANK, checker.check("   "));
    }

    @Test
    void unusedTitleIsOk() {
        store.put("Other", "text");
        assertEquals(ImportChecker.Verdict.OK, checker.check("Notes"));
    }

    @Test
    void storedTitleWillBeReplaced() {
        store.put("Notes", "text");
        assertEquals(ImportChecker.Verdict.WILL_REPLACE, checker.check(" Notes "));
    }

    @Test
    void titleThatIsStillImportingIsRefused() {
        tracker.start(Path.of("notes.txt"), "Notes");
        assertEquals(ImportChecker.Verdict.ALREADY_IMPORTING, checker.check("Notes"));
    }

    @Test
    void runningImportComesBeforeReplacing() {
        store.put("Notes", "text");
        tracker.start(Path.of("notes.txt"), "Notes");
        assertEquals(ImportChecker.Verdict.ALREADY_IMPORTING, checker.check("Notes"));
    }
}