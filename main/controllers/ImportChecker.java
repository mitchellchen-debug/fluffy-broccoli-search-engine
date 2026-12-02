package controllers;

import models.DocumentStore;

/** Decides whether a title the user typed can be imported, needs a replace confirmation, or is refused. */
public class ImportChecker {

    /** What should happen with a proposed title. */
    public enum Verdict {
        OK,
        BLANK,
        ALREADY_IMPORTING,
        WILL_REPLACE
    }

    private final DocumentStore store;
    private final ImportTracker tracker;

    public ImportChecker(DocumentStore store, ImportTracker tracker) {
        this.store = store;
        this.tracker = tracker;
    }

    public Verdict check(String title) {
        String trimmed = title.trim();
        if (trimmed.isEmpty()) {
            return Verdict.BLANK;
        }
        if (tracker.isImporting(trimmed)) {
            return Verdict.ALREADY_IMPORTING;
        }
        if (store.findByTitle(trimmed).isPresent()) {
            return Verdict.WILL_REPLACE;
        }
        return Verdict.OK;
    }
}