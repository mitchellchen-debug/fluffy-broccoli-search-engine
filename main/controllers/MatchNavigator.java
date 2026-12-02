package controllers;

import java.util.Arrays;

/**
 * Keeps track of the current match in a document. Navigation wraps around at both ends.
 * This class contains no Swing code, so it can be tested independently of the GUI.
 */
public final class MatchNavigator {

    private final int[] matchPositions;
    private int currentIndex = -1;

    public MatchNavigator(int[] matchPositions) {
        if (matchPositions == null) {
            throw new NullPointerException("matchPositions");
        }
        this.matchPositions = Arrays.copyOf(matchPositions, matchPositions.length);
    }

    public int count() {
        return matchPositions.length;
    }

    /** Returns the zero-based index of the current match, or -1 before navigation starts. */
    public int currentIndex() {
        return currentIndex;
    }

    /** Returns the character position of the current match, or -1 when there is no current match. */
    public int currentPosition() {
        if (currentIndex < 0 || currentIndex >= matchPositions.length) {
            return -1;
        }
        return matchPositions[currentIndex];
    }

    /** Moves to the next match and returns its zero-based index. */
    public int next() {
        if (matchPositions.length == 0) {
            return -1;
        }
        currentIndex = (currentIndex + 1) % matchPositions.length;
        return currentIndex;
    }

    /** Moves to the previous match and returns its zero-based index. */
    public int previous() {
        if (matchPositions.length == 0) {
            return -1;
        }
        if (currentIndex < 0) {
            currentIndex = matchPositions.length - 1;
            return currentIndex;
        }
        currentIndex = (currentIndex - 1 + matchPositions.length) % matchPositions.length;
        return currentIndex;
    }

    public void reset() {
        currentIndex = -1;
    }
}
