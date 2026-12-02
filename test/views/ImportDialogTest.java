package views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import controllers.ImportChecker;
import controllers.ImportFlow;
import controllers.ImportTracker;
import controllers.MockFileImporter;
import controllers.MockImportPrompts;
import java.nio.file.Path;
import models.InMemoryDocumentStore;
import org.junit.jupiter.api.Test;

class ImportDialogTest {

    private final InMemoryDocumentStore store = new InMemoryDocumentStore();
    private final MockFileImporter importer = new MockFileImporter();
    private final ImportTracker tracker = new ImportTracker(importer);
    private final MockImportPrompts prompts = new MockImportPrompts();
    private final ImportDialog dialog =
            new ImportDialog(new ImportFlow(new ImportChecker(store, tracker), tracker, prompts));

    @Test
    void openRunsTheImportConversation() {
        prompts.willChoose(Path.of("/docs/Notes.txt"));
        prompts.willType("Notes");

        dialog.open();

        assertEquals(1, importer.getStarted().size());
        assertEquals("Notes", importer.last().getTitle());
    }

    @Test
    void cancellingTheFileChooserStartsNothing() {
        dialog.open();

        assertTrue(importer.getStarted().isEmpty());
    }
}