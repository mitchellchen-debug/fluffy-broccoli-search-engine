package controllers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import models.Document;

/** Writes the immutable text stored in a Document to a user-selected path. */
public class ExportService {

    /**
     * Saves the document using the same one-byte encoding used by the import/storage layer.
     * The method performs file I/O only; callers must run it away from the Swing event thread.
     */
    public void export(Document document, Path destination) throws IOException {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(destination, "destination");

        byte[] bytes = document.getText().getBytes(StandardCharsets.ISO_8859_1);
        Files.write(destination, bytes);
    }
}
