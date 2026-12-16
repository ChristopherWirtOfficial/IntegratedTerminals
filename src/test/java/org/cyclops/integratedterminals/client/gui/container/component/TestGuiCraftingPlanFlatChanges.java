package org.cyclops.integratedterminals.client.gui.container.component;

import org.junit.Test;

import java.util.Collections;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;

/**
 * Tests how an element of the flat crafting plan compares itself to the same ingredient in the plan shown before.
 */
public class TestGuiCraftingPlanFlatChanges {

    private static GuiCraftingPlanFlat.Element element(long storage, long toCraft, long crafting, long missing) {
        return new GuiCraftingPlanFlat.Element(Collections.emptyList(), storage, toCraft, crafting, missing);
    }

    @Test
    public void testNothingToCompareWith() {
        GuiCraftingPlanFlat.Element element = element(4, 8, 0, 0);

        assertThat(element.getQuantity(), equalTo(12L));
        assertThat(element.getQuantityChange(), equalTo(0L));
        assertThat(element.getMissingQuantityChange(), equalTo(0L));
        assertThat(element.isNewlyMissing(), equalTo(false));
    }

    @Test
    public void testMoreNeeded() {
        GuiCraftingPlanFlat.Element element = element(4, 16, 0, 0).comparedTo(element(4, 8, 0, 0));

        assertThat(element.getQuantityChange(), equalTo(8L));
        assertThat(element.getMissingQuantityChange(), equalTo(0L));
        assertThat(element.isNewlyMissing(), equalTo(false));
        // The quantities themselves are kept
        assertThat(element.getStorageQuantity(), equalTo(4L));
        assertThat(element.getToCraftQuantity(), equalTo(16L));
    }

    @Test
    public void testLessNeeded() {
        GuiCraftingPlanFlat.Element element = element(2, 0, 0, 0).comparedTo(element(4, 8, 0, 0));

        assertThat(element.getQuantityChange(), equalTo(-10L));
    }

    @Test
    public void testSameQuantityFromAnotherSource() {
        // The total is what is compared, not where it comes from
        GuiCraftingPlanFlat.Element element = element(0, 12, 0, 0).comparedTo(element(12, 0, 0, 0));

        assertThat(element.getQuantityChange(), equalTo(0L));
    }

    @Test
    public void testNotInPreviousPlan() {
        GuiCraftingPlanFlat.Element element = element(0, 3, 0, 0).comparedTo(null);

        assertThat(element.getQuantityChange(), equalTo(3L));
        assertThat(element.isNewlyMissing(), equalTo(false));
    }

    @Test
    public void testBecomesMissing() {
        GuiCraftingPlanFlat.Element element = element(64, 0, 0, 16).comparedTo(element(64, 0, 0, 0));

        assertThat(element.getQuantityChange(), equalTo(16L));
        assertThat(element.getMissingQuantityChange(), equalTo(16L));
        assertThat(element.isNewlyMissing(), equalTo(true));
    }

    @Test
    public void testMoreMissingIsNotNewlyMissing() {
        GuiCraftingPlanFlat.Element element = element(64, 0, 0, 32).comparedTo(element(64, 0, 0, 16));

        assertThat(element.getMissingQuantityChange(), equalTo(16L));
        assertThat(element.isNewlyMissing(), equalTo(false));
    }

    @Test
    public void testNoLongerMissing() {
        GuiCraftingPlanFlat.Element element = element(32, 0, 0, 0).comparedTo(element(64, 0, 0, 16));

        assertThat(element.getQuantityChange(), equalTo(-48L));
        assertThat(element.getMissingQuantityChange(), equalTo(-16L));
        assertThat(element.isNewlyMissing(), equalTo(false));
    }

    @Test
    public void testCounters() {
        assertThat(element(0, 0, 0, 0).getCounters(), equalTo(0));
        assertThat(element(1, 0, 0, 0).getCounters(), equalTo(1));
        assertThat(element(1, 1, 0, 0).getCounters(), equalTo(2));
        assertThat(element(1, 1, 0, 1).getCounters(), equalTo(3));
        assertThat(element(1, 1, 1, 1).getCounters(), equalTo(4));
    }

    @Test
    public void testKeyWithoutIngredient() {
        assertThat(element(1, 0, 0, 0).getKey(), nullValue());
    }

}
