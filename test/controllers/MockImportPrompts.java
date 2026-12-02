package controllers;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/** ImportPrompts for tests: answers from a script the test sets up, and records what it was asked. */
public class MockImportPrompts implements ImportPrompts {

    private Optional<Path> chosenFile = Optional.empty();
    private final Deque<Optional<String>> titleAnswers = new ArrayDeque<>();
    private final Deque<Boolean> replaceAnswers = new ArrayDeque<>();
    private final List<String> suggestedTitles = new ArrayList<>();
    private final List<String> replaceQuestions = new ArrayList<>();
    private final List<String> messages = new ArrayList<>();

    /** The user picks this file. Without this call, the user cancels the file chooser. */
    public void willChoose(Path file) {
        chosenFile = Optional.of(file);
    }

    /** The next title prompt is answered with this title. */
    public void willType(String title) {
        titleAnswers.add(Optional.of(title));
    }

    /** The next title prompt is cancelled. */
    public void willCancelTitle() {
        titleAnswers.add(Optional.empty());
    }

    /** The next replace question is answered yes or no. */
    public void willConfirmReplace(boolean yes) {
        replaceAnswers.add(yes);
    }

    /** What each title prompt was pre-filled with, in order. */
    public List<String> getSuggestedTitles() {
        return List.copyOf(suggestedTitles);
    }

    /** The titles the user was asked to confirm replacing, in order. */
    public List<String> getReplaceQuestions() {
        return List.copyOf(replaceQuestions);
    }

    /** The messages the user was shown, in order. */
    public List<String> getMessages() {
        return List.copyOf(messages);
    }

    @Override
    public Optional<Path> chooseFile() {
        return chosenFile;
    }

    @Override
    public Optional<String> askTitle(String suggested) {
        suggestedTitles.add(suggested);
        Optional<String> answer = titleAnswers.poll();
        if (answer == null) {
            throw new IllegalStateException("Unexpected title prompt: the test did not script an answer");
        }
        return answer;
    }

    @Override
    public boolean confirmReplace(String title) {
        replaceQuestions.add(title);
        Boolean answer = replaceAnswers.poll();
        if (answer == null) {
            throw new IllegalStateException("Unexpected replace question: the test did not script an answer");
        }
        return answer;
    }

    @Override
    public void showMessage(String message) {
        messages.add(message);
    }
}