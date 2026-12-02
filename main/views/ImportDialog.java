package views;

import controllers.ImportChecker;
import controllers.ImportFlow;
import controllers.ImportService;
import controllers.ImportTracker;
import java.awt.Frame;
import models.DocumentStore;

/** File > Import: asks for a file and a title, then starts the import in the background. */
public class ImportDialog {

    private final ImportFlow flow;

    public ImportDialog(Frame owner, DocumentStore store, ImportTracker tracker) {
        this(new ImportFlow(new ImportChecker(store, tracker), tracker, new SwingImportPrompts(owner)));
    }

    /**
     * Stopgap for MainFrame, which does not share a tracker yet. Each dialog gets its own,
     * so there are no progress bars and no "still importing" check across clicks until
     * MainFrame passes one tracker to both the list and this dialog.
     */
    public ImportDialog(Frame owner, DocumentStore store) {
        this(owner, store, new ImportTracker(new ImportService(store)));
    }

    ImportDialog(ImportFlow flow) {
        this.flow = flow;
    }

    /** Runs the import conversation. Call on the GUI thread. */
    public void open() {
        flow.run();
    }
}