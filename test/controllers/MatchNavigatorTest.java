package controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MatchNavigatorTest {

    @Test
    void nextWrapsToTheFirstMatch() {
        MatchNavigator navigator = new MatchNavigator(new int[] {10, 25, 40});

        assertEquals(0, navigator.next());
        assertEquals(1, navigator.next());
        assertEquals(2, navigator.next());
        assertEquals(0, navigator.next());
    }

    @Test
    void previousWrapsToTheLastMatch() {
        MatchNavigator navigator = new MatchNavigator(new int[] {10, 25, 40});

        assertEquals(2, navigator.previous());
        assertEquals(1, navigator.previous());
        assertEquals(0, navigator.previous());
        assertEquals(2, navigator.previous());
    }

    @Test
    void currentPositionReturnsTheCharacterPosition() {
        MatchNavigator navigator = new MatchNavigator(new int[] {10, 25, 40});

        assertEquals(-1, navigator.currentPosition());
        navigator.next();
        assertEquals(10, navigator.currentPosition());
        navigator.next();
        assertEquals(25, navigator.currentPosition());
    }

    @Test
    void zeroMatchesAreHandledSafely() {
        MatchNavigator navigator = new MatchNavigator(new int[0]);

        assertEquals(-1, navigator.next());
        assertEquals(-1, navigator.previous());
        assertEquals(-1, navigator.currentPosition());
        assertEquals(0, navigator.count());
    }
}
