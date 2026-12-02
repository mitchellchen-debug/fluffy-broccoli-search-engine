package app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import models.DocumentStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppTest {

    @TempDir
    Path dir;

    @Test
    void importedDocumentsAreStillThereAfterReopeningTheApp() throws Exception {
        DocumentStore firstRun = App.openStore(dir);
        firstRun.put("Notes", "Computer Algorithms");

        DocumentStore secondRun = App.openStore(dir);

        assertEquals(1, secondRun.getAll().size());
        assertEquals("Computer Algorithms", secondRun.findByTitle("Notes").orElseThrow().getText());
    }
}
