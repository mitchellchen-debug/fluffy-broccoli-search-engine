package controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import models.InMemoryDocumentStore;
import org.junit.jupiter.api.Test;

class ImportFlowTest {

    private static final Path FILE = Path.of("/docs/Notes.txt");

    private final InMemoryDocumentStore store = new InMemoryDocumentStore();
    private final MockFileImporter importer = new MockFileImporter();
    private final ImportTracker tracker = new ImportTracker(importer);
    private final MockImportPrompts prompts = new MockImportPrompts();
    private final ImportFlow flow = new ImportFlow(new ImportChecker(store, tracker), tracker, prompts);

    @Test
    void nothingHappensWhenNoFileIsChosen() {
        flow.run();

        assertTrue(importer.getStarted().isEmpty());
        assertTrue(prompts.getSuggestedTitles().isEmpty());
    }

    @Test
    void titlePromptStartsWithTheFileNameWithoutItsExtension() {
        prompts.willChoose(FILE);
        prompts.willType("Notes");

        flow.run();

        assertEquals(List.of("Notes"), prompts.getSuggestedTitles());
    }

    @Test
    void importStartsWithTheTrimmedTitleTheUserTyped() {
        prompts.willChoose(FILE);
        prompts.willType("  My Notes ");

        flow.run();

        assertEquals(1, importer.getStarted().size());
        assertEquals("My Notes", importer.last().getTitle());
        assertEquals(FILE, importer.last().getFile());
    }

    @Test
    void cancellingTheTitlePromptStartsNothing() {
        prompts.willChoose(FILE);
        prompts.willCancelTitle();

        flow.run();

        assertTrue(importer.getStarted().isEmpty());
    }

    @Test
    void blankTitleIsRefusedAndAskedAgain() {
        prompts.willChoose(FILE);
        prompts.willType("   ");
        prompts.willType("Other");

        flow.run();

        assertEquals(1, prompts.getMessages().size());
        assertEquals(List.of("Notes", ""), prompts.getSuggestedTitles());
        assertEquals(1, importer.getStarted().size());
        assertEquals("Other", importer.last().getTitle());
    }

    @Test
    void titleThatIsStillImportingIsRefusedAndAskedAgain() {
        tracker.start(Path.of("/docs/old.txt"), "Notes");
        prompts.willChoose(FILE);
        prompts.willType("Notes");
        prompts.willType("Other");

        flow.run();

        assertEquals(1, prompts.getMessages().size());
        assertTrue(prompts.getMessages().get(0).contains("Notes"));
        assertEquals(List.of("Notes", "Notes"), prompts.getSuggestedTitles());
        assertEquals(2, importer.getStarted().size()); // the first one we started ourselves, then "Other"
        assertEquals("Other", importer.last().getTitle());
    }

    @Test
    void confirmedReplaceStartsTheImport() {
        store.put("Notes", "old text");
        prompts.willChoose(FILE);
        prompts.willType("Notes");
        prompts.willConfirmReplace(true);

        flow.run();

        assertEquals(List.of("Notes"), prompts.getReplaceQuestions());
        assertEquals(1, importer.getStarted().size());
        assertEquals("Notes", importer.last().getTitle());
    }

    @Test
    void declinedReplaceAsksForATitleAgain() {
        store.put("Notes", "old text");
        prompts.willChoose(FILE);
        prompts.willType("Notes");
        prompts.willConfirmReplace(false);
        prompts.willType("Notes 2");

        flow.run();

        assertEquals(List.of("Notes"), prompts.getReplaceQuestions());
        assertEquals(List.of("Notes", "Notes"), prompts.getSuggestedTitles());
        assertEquals(1, importer.getStarted().size());
        assertEquals("Notes 2", importer.last().getTitle());
    }
}