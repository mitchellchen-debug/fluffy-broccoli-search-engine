package controllers;

import java.nio.file.Path;
import java.util.Optional;

/**
 * The questions the user is asked while importing a file. The import flow depends on this
 * interface only, so it can be tested with a mock and the Swing dialogs plugged in later.
 * All methods are called on the GUI thread and may block until the user answers.
 */
public interface ImportPrompts {

    /** Lets the user pick a file. Empty if they cancel. */
    Optional<Path> chooseFile();

    /** Asks for a title, pre-filled with {@code suggested}. Empty if the user cancels. */
    Optional<String> askTitle(String suggested);

    /** Asks whether the stored document with this title may be replaced. */
    boolean confirmReplace(String title);

    /** Tells the user something, and waits until they have read it. */
    void showMessage(String message);
}