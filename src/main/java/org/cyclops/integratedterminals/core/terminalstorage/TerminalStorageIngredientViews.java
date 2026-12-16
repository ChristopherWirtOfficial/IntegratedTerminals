package org.cyclops.integratedterminals.core.terminalstorage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Helpers for building the ingredient views of storage terminal tabs.
 */
public class TerminalStorageIngredientViews {

    /**
     * Merge two sorted lists into a new sorted list.
     *
     * The result is identical to appending the second list to the first one and sorting that with a stable sort,
     * so elements of the first list come before the elements of the second list that they are equal to.
     *
     * The position of each element of the first list is looked up in the second list with a binary search,
     * so only few comparisons are needed if the first list is much smaller than the second one.
     *
     * @param first A list that is sorted by the given comparator.
     * @param second A list that is sorted by the given comparator.
     * @param comparator The comparator that both lists are sorted by.
     * @param <E> The element type.
     * @return A new sorted list with all elements of both lists.
     */
    public static <E> List<E> mergeSorted(List<E> first, List<E> second, Comparator<? super E> comparator) {
        List<E> merged = new ArrayList<>(first.size() + second.size());
        int secondOffset = 0;
        for (E element : first) {
            // Find the first remaining element of the second list that is not smaller than this element
            int low = secondOffset;
            int high = second.size();
            while (low < high) {
                int middle = (low + high) >>> 1;
                if (comparator.compare(second.get(middle), element) < 0) {
                    low = middle + 1;
                } else {
                    high = middle;
                }
            }
            merged.addAll(second.subList(secondOffset, low));
            merged.add(element);
            secondOffset = low;
        }
        merged.addAll(second.subList(secondOffset, second.size()));
        return merged;
    }

}
