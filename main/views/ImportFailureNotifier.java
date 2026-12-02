package views;

import controllers.ImportTracker;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/** Tells the user when an import fails. How the text is shown is up to the caller, so tests can collect it. */
final class ImportFailureNotifier {

    ImportFailureNotifier(ImportTracker tracker, Consumer<String> display) {
        // The tracker reports failures from a background thread; Swing must only be touched on the GUI thread.
        tracker.addFailureListener((title, reason) ->
                SwingUtilities.invokeLater(() -> display.accept(message(title, reason))));
    }

    static String message(String title, String reason) {
        return "Could not import \"" + title + "\": " + reason;
    }
}