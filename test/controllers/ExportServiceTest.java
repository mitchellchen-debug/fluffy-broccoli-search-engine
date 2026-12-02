package controllers;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import models.Document;
import org.junit.jupiter.api.Test;

class ExportServiceTest {

    @Test
    void exportedBytesMatchTheStoredDocumentBytes() throws Exception {
        Path directory = Files.createTempDirectory("export-test");
        Path destination = directory.resolve("downloaded.txt");
        Document document = new Document("Notes", "Caf\u00e9\nsecond line");

        new ExportService().export(document, destination);

        byte[] expected = document.getText().getBytes(StandardCharsets.ISO_8859_1);
        assertArrayEquals(expected, Files.readAllBytes(destination));
    }

    @Test
    void nonexistentDestinationFolderProducesAnError() {
        Document document = new Document("Notes", "text");
        Path destination = Path.of("missing-folder-for-export-test", "notes.txt");

        assertThrows(IOException.class, () -> new ExportService().export(document, destination));
    }
}
