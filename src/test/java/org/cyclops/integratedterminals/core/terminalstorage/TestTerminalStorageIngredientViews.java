package org.cyclops.integratedterminals.core.terminalstorage;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;

public class TestTerminalStorageIngredientViews {

    /**
     * An element that is only compared by its key, so that the order of equal elements can be checked.
     */
    private record Element(int key, String origin) {}

    private static final Comparator<Element> BY_KEY = Comparator.comparingInt(Element::key);

    private static List<Element> elements(String origin, int... keys) {
        List<Element> elements = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            elements.add(new Element(keys[i], origin + i));
        }
        return elements;
    }

    private static List<Element> sortedConcatenation(List<Element> first, List<Element> second) {
        List<Element> expected = new ArrayList<>(first);
        expected.addAll(second);
        // List#sort is stable
        expected.sort(BY_KEY);
        return expected;
    }

    @Test
    public void testMergeSortedEmpty() {
        assertEquals(Collections.emptyList(),
                TerminalStorageIngredientViews.mergeSorted(elements("a"), elements("b"), BY_KEY));
    }

    @Test
    public void testMergeSortedFirstEmpty() {
        List<Element> second = elements("b", 1, 2, 3);
        assertEquals(second, TerminalStorageIngredientViews.mergeSorted(elements("a"), second, BY_KEY));
    }

    @Test
    public void testMergeSortedSecondEmpty() {
        List<Element> first = elements("a", 1, 2, 3);
        assertEquals(first, TerminalStorageIngredientViews.mergeSorted(first, elements("b"), BY_KEY));
    }

    @Test
    public void testMergeSortedInterleaved() {
        List<Element> first = elements("a", 2, 5, 9);
        List<Element> second = elements("b", 1, 3, 4, 6, 7, 8);
        assertEquals(sortedConcatenation(first, second),
                TerminalStorageIngredientViews.mergeSorted(first, second, BY_KEY));
    }

    @Test
    public void testMergeSortedFirstBeforeAndAfterSecond() {
        List<Element> first = elements("a", 0, 0, 10, 11);
        List<Element> second = elements("b", 1, 2, 3);
        assertEquals(sortedConcatenation(first, second),
                TerminalStorageIngredientViews.mergeSorted(first, second, BY_KEY));
    }

    @Test
    public void testMergeSortedEqualElementsOfFirstComeFirst() {
        List<Element> first = elements("a", 1, 1, 2);
        List<Element> second = elements("b", 1, 1, 2, 2);
        assertEquals(Arrays.asList(
                new Element(1, "a0"), new Element(1, "a1"), new Element(1, "b0"), new Element(1, "b1"),
                new Element(2, "a2"), new Element(2, "b2"), new Element(2, "b3")),
                TerminalStorageIngredientViews.mergeSorted(first, second, BY_KEY));
    }

    @Test
    public void testMergeSortedDoesNotModifyInputs() {
        List<Element> first = elements("a", 2, 5);
        List<Element> second = elements("b", 1, 3, 6);
        List<Element> firstCopy = new ArrayList<>(first);
        List<Element> secondCopy = new ArrayList<>(second);
        TerminalStorageIngredientViews.mergeSorted(first, second, BY_KEY);
        assertEquals(firstCopy, first);
        assertEquals(secondCopy, second);
    }

    @Test
    public void testMergeSortedMatchesStableSortOnRandomLists() {
        Random random = new Random(42);
        for (int run = 0; run < 2000; run++) {
            // Few distinct keys, so that there are many equal elements within and across the lists
            int keyBound = 1 + random.nextInt(run % 2 == 0 ? 5 : 500);
            int[] firstKeys = random.ints(random.nextInt(20), 0, keyBound).sorted().toArray();
            int[] secondKeys = random.ints(random.nextInt(300), 0, keyBound).sorted().toArray();
            List<Element> first = elements("a", firstKeys);
            List<Element> second = elements("b", secondKeys);
            assertEquals(sortedConcatenation(first, second),
                    TerminalStorageIngredientViews.mergeSorted(first, second, BY_KEY));
        }
    }

}
