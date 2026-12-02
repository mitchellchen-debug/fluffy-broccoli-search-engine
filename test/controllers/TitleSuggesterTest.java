package controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class TitleSuggesterTest {

    @Test
    void removesTheExtensionAndTheFolders() {
        assertEquals("notes", TitleSuggester.fromFile(Path.of("/home/jams/docs/notes.txt")));
    }

    @Test
    void removesOnlyTheLastExtension() {
        assertEquals("archive.tar", TitleSuggester.fromFile(Path.of("archive.tar.gz")));
    }

    @Test
    void keepsANameWithoutAnExtension() {
        assertEquals("README", TitleSuggester.fromFile(Path.of("README")));
    }

    @Test
    void aLeadingDotIsNotAnExtension() {
        assertEquals(".hidden", TitleSuggester.fromFile(Path.of(".hidden")));
    }

    @Test
    void spacesBeforeTheExtensionAreTrimmed() {
        assertEquals("my notes", TitleSuggester.fromFile(Path.of("my notes .txt")));
    }
}