import org.cyclops.cyclopscore.ingredient.collection.IngredientArrayList;
import org.cyclops.integrateddynamics.api.ingredient.IIngredientComponentStorageObservable;
import org.cyclops.integratedterminals.api.terminalstorage.ITerminalButton;
import org.cyclops.integratedterminals.core.terminalstorage.button.TerminalButtonSort;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.HandlerWrappedTerminalCraftingOption;
import org.cyclops.integratedterminals.core.terminalstorage.slot.TerminalStorageSlotIngredient;
import org.cyclops.integratedterminals.core.terminalstorage.slot.TerminalStorageSlotIngredientCraftingOption;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Replays the situation of the freeze at full size: many crafting options, a selected slot,
 * and a burst of storage changes that arrive before the next frame is drawn.
 *
 * Arguments: crafting options, stored kinds, changes per burst, sorter (none|name), paused (true|false).
 */
public class Bench {

    public static void main(String[] args) throws Exception {
        int optionCount = Integer.parseInt(args[0]);
        int kinds = Integer.parseInt(args[1]);
        int burst = Integer.parseInt(args[2]);
        String sorter = args[3];
        boolean paused = Boolean.parseBoolean(args[4]);
        boolean patched = Arrays.stream(Rig.TAB.getDeclaredFields()).anyMatch(f -> f.getName().equals("activeSlotOutdated"));

        Rig.setup();
        Random random = new Random(7);
        Rig.RigTab tab = Rig.newTab();

        // Stored ingredients
        List<Rig.Stack> stacks = new ArrayList<>();
        for (int kind = 0; kind < kinds; kind++) {
            stacks.add(new Rig.Stack(kind, 100 + random.nextInt(1000)));
        }
        tab.onChange(0, IIngredientComponentStorageObservable.Change.ADDITION,
                new IngredientArrayList<>(Rig.component, stacks), true);

        // Crafting options, in packets of 128 like the server sends them
        long start = System.nanoTime();
        List<HandlerWrappedTerminalCraftingOption<Rig.Stack>> packet = new ArrayList<>();
        boolean first = true;
        for (int i = 0; i < optionCount; i++) {
            packet.add(Rig.option(new Rig.Stack(random.nextInt(optionCount), 1 + random.nextInt(4))));
            if (packet.size() == 128 || i == optionCount - 1) {
                tab.addCraftingOptions(0, packet, first, true);
                first = false;
                packet = new ArrayList<>();
            }
        }
        double optionsMs = (System.nanoTime() - start) / 1e6;

        if (sorter.equals("name")) {
            for (ITerminalButton<?, ?, ?> button : tab.getButtons()) {
                if (button instanceof TerminalButtonSort && button.getTranslationKey().equals("name")) {
                    @SuppressWarnings("unchecked")
                    TerminalButtonSort<Rig.Stack> sort = (TerminalButtonSort<Rig.Stack>) button;
                    sort.onClick(tab, null, null, Rig.WILDCARD, 0);
                }
            }
        }

        // The first frame
        start = System.nanoTime();
        List<TerminalStorageSlotIngredient<Rig.Stack, Integer>> slots = tab.getSlots(Rig.WILDCARD, 0, Integer.MAX_VALUE);
        double firstFrameMs = (System.nanoTime() - start) / 1e6;

        // Select a stored slot, like a click on it does
        int slot = 0;
        while (slots.get(slot) instanceof TerminalStorageSlotIngredientCraftingOption) slot++;
        tab.getActiveSlotId();
        Rig.field(Rig.TAB, "activeChannel").set(tab, Rig.WILDCARD);
        Rig.field(Rig.TAB, "activeSlotId").set(tab, slot);
        Rig.field(Rig.TAB, "activeSlotQuantity").set(tab, 64);
        tab.paused = paused;
        tab.getSlots(Rig.WILDCARD, 0, 60);

        // Bursts of storage changes, each followed by one frame
        double worstBurstMs = 0, worstFrameMs = 0, totalMs = 0;
        int bursts = 5;
        for (int b = 0; b < bursts; b++) {
            start = System.nanoTime();
            for (int i = 0; i < burst; i++) {
                boolean addition = random.nextBoolean();
                tab.onChange(0, addition ? IIngredientComponentStorageObservable.Change.ADDITION
                                : IIngredientComponentStorageObservable.Change.DELETION,
                        new IngredientArrayList<>(Rig.component,
                                Arrays.asList(new Rig.Stack(random.nextInt(kinds), 1 + random.nextInt(5)))), true);
            }
            double burstMs = (System.nanoTime() - start) / 1e6;
            start = System.nanoTime();
            tab.getSlots(Rig.WILDCARD, 0, 60);
            tab.getActiveSlotId();
            tab.getActiveSlotQuantity();
            double frameMs = (System.nanoTime() - start) / 1e6;
            worstBurstMs = Math.max(worstBurstMs, burstMs);
            worstFrameMs = Math.max(worstFrameMs, frameMs);
            totalMs += burstMs + frameMs;
        }
        System.out.printf("%-8s options=%d stored=%d sorter=%s paused=%s | receiving options %.0f ms | first frame %.0f ms"
                        + " | burst of %d changes: worst %.1f ms (%.3f ms per change) | frame after burst: worst %.1f ms%n",
                patched ? "patched" : "original", optionCount, kinds, sorter, paused, optionsMs, firstFrameMs,
                burst, worstBurstMs, worstBurstMs / burst, worstFrameMs);
    }
}
