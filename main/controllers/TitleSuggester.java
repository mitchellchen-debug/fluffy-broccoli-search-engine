package controllers;

import java.nio.file.Path;

/** Suggests a document title for a file that is about to be imported. */
public final class TitleSuggester {

    private TitleSuggester() {
    }

    /** The file's name without its last extension, e.g. {@code notes.txt} gives {@code notes}. */
    public static String fromFile(Path file) {
        String name = file.getFileName().toString().trim();
        int dot = name.lastIndexOf('.');
        if (dot <= 0) {
            return name; // no extension, or a name like ".hidden"
        }
        return name.substring(0, dot).trim();
    }
}