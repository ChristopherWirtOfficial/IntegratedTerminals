package org.cyclops.integratedterminals.client.gui.container;

import org.junit.Test;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.junit.Assert.assertThat;

public class TestSearchFieldState {

    @Test
    public void testNothingSelected() {
        assertThat(SearchFieldState.of("supremium", 4, "", true),
                equalTo(new SearchFieldState("supremium", 4, 4, true)));
    }

    @Test
    public void testAllSelectedWithCursorAtEnd() {
        // What a terminal has when it opens: typing replaces everything
        assertThat(SearchFieldState.of("supremium", 9, "supremium", true),
                equalTo(new SearchFieldState("supremium", 9, 0, true)));
    }

    @Test
    public void testAllSelectedWithCursorAtStart() {
        assertThat(SearchFieldState.of("supremium", 0, "supremium", false),
                equalTo(new SearchFieldState("supremium", 0, 9, false)));
    }

    @Test
    public void testPartSelectedEndingAtCursor() {
        assertThat(SearchFieldState.of("iron ingot", 4, "iron", true),
                equalTo(new SearchFieldState("iron ingot", 4, 0, true)));
    }

    @Test
    public void testPartSelectedStartingAtCursor() {
        assertThat(SearchFieldState.of("iron ingot", 5, "ingot", true),
                equalTo(new SearchFieldState("iron ingot", 5, 10, true)));
    }

    @Test
    public void testRepeatedTextSelectedBeforeCursor() {
        // "aa" is found on both sides of the cursor: the selection that ends at the cursor is taken,
        // which is what selecting with shift and the arrow keys to the right gives
        assertThat(SearchFieldState.of("aaaa", 2, "aa", true),
                equalTo(new SearchFieldState("aaaa", 2, 0, true)));
    }

    @Test
    public void testCursorBeyondTextIsPulledBack() {
        assertThat(SearchFieldState.of("abc", 12, "", true),
                equalTo(new SearchFieldState("abc", 3, 3, true)));
    }

    @Test
    public void testSelectionThatDoesNotFitIsDropped() {
        assertThat(SearchFieldState.of("abc", 1, "zzz", true),
                equalTo(new SearchFieldState("abc", 1, 1, true)));
    }

    @Test
    public void testEmpty() {
        assertThat(SearchFieldState.of("", 0, null, true),
                equalTo(new SearchFieldState("", 0, 0, true)));
    }
}
