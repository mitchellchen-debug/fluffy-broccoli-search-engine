package controllers;

import java.nio.file.Path;
import java.util.Optional;

/** The conversation behind File > Import: choose a file, choose a title, then start the import. */
public class ImportFlow {

    private final ImportChecker checker;
    private final ImportTracker tracker;
    private final ImportPrompts prompts;

    public ImportFlow(ImportChecker checker, ImportTracker tracker, ImportPrompts prompts) {
        this.checker = checker;
        this.tracker = tracker;
        this.prompts = prompts;
    }

    /** Runs the whole conversation. Starts an import in the background if the user goes through with it. */
    public void run() {
        Optional<Path> file = prompts.chooseFile();
        if (file.isEmpty()) {
            return;
        }
        String suggestion = TitleSuggester.fromFile(file.get());
        while (true) {
            Optional<String> answer = prompts.askTitle(suggestion);
            if (answer.isEmpty()) {
                return;
            }
            String title = answer.get().trim();
            if (accept(title)) {
                tracker.start(file.get(), title);
                return;
            }
            suggestion = title; // ask again, showing what they typed
        }
    }

    /** True if the import should start with this title. Otherwise the user has been told why. */
    private boolean accept(String title) {
        return switch (checker.check(title)) {
            case OK -> true;
            case WILL_REPLACE -> prompts.confirmReplace(title);
            case BLANK -> refuse("Please enter a title.");
            case ALREADY_IMPORTING -> refuse("\"" + title + "\" is still being imported. Please choose another title.");
        };
    }

    private boolean refuse(String message) {
        prompts.showMessage(message);
        return false;
    }
}