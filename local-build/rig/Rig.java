import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import org.cyclops.commoncapabilities.api.ingredient.IIngredientMatcher;
import org.cyclops.commoncapabilities.api.ingredient.IIngredientSerializer;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponentCategoryType;
import org.cyclops.commoncapabilities.api.ingredient.capability.IngredientComponentCapability;
import org.cyclops.cyclopscore.client.gui.image.IImage;
import org.cyclops.cyclopscore.ingredient.collection.IngredientArrayList;
import org.cyclops.integrateddynamics.api.ingredient.IIngredientComponentStorageObservable;
import org.cyclops.integratedterminals.Capabilities;
import org.cyclops.integratedterminals.api.ingredient.IIngredientComponentTerminalStorageHandler;
import org.cyclops.integratedterminals.api.ingredient.IIngredientInstanceSorter;
import org.cyclops.integratedterminals.api.terminalstorage.ITerminalButton;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalCraftingOption;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalStorageTabIngredientCraftingHandler;
import org.cyclops.integratedterminals.core.terminalstorage.TerminalStorageTabIngredientComponentClient;
import org.cyclops.integratedterminals.core.terminalstorage.button.TerminalButtonFilterCrafting;
import org.cyclops.integratedterminals.core.terminalstorage.button.TerminalButtonSort;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.HandlerWrappedTerminalCraftingOption;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.TerminalStorageTabIngredientCraftingHandlerRegistry;
import org.cyclops.integratedterminals.core.terminalstorage.slot.TerminalStorageSlotIngredient;
import org.cyclops.integratedterminals.core.terminalstorage.slot.TerminalStorageSlotIngredientCraftingOption;
import org.cyclops.integratedterminals.inventory.container.ContainerTerminalStorageBase;
import org.cyclops.integratedterminals.inventory.container.ContainerTerminalStoragePart;
import org.cyclops.integratedterminals.inventory.container.TerminalStorageState;

import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Drives a storage terminal tab with random server events and user actions, and prints what it shows.
 * Run it once with the original class and once with the patched class, and compare the output.
 *
 * Arguments: mode (A = observe after every step, B = observe some steps), seed, steps, crafting options, output file.
 */
public class Rig {

    record Stack(int kind, long qty) {}

    static final Stack EMPTY = new Stack(-1, 0);
    static final String[] NAMES = {"ab", "ba", "aa", "bb", "abc", "cab", "c", "a"};

    static String name(int kind) {
        return NAMES[Math.floorMod(kind * 7, NAMES.length)];
    }

    static class StackMatcher implements IIngredientMatcher<Stack, Integer> {
        public boolean isInstance(Object o) { return o instanceof Stack; }
        public Integer getAnyMatchCondition() { return 0; }
        public Integer getExactMatchCondition() { return 3; }
        public Integer getExactMatchNoQuantityCondition() { return 1; }
        public Integer withCondition(Integer a, Integer b) { return a | b; }
        public Integer withoutCondition(Integer a, Integer b) { return a & ~b; }
        public boolean hasCondition(Integer a, Integer b) { return (a & b) != 0; }
        public boolean matches(Stack a, Stack b, Integer c) {
            return ((c & 1) == 0 || a.kind == b.kind) && ((c & 2) == 0 || a.qty == b.qty);
        }
        public Stack getEmptyInstance() { return EMPTY; }
        public boolean isEmpty(Stack s) { return s.qty <= 0; }
        public int hash(Stack s) { return s.kind * 31 + Long.hashCode(s.qty); }
        public Stack copy(Stack s) { return s; }
        public long getQuantity(Stack s) { return s.qty; }
        public Stack withQuantity(Stack s, long q) { return new Stack(s.kind, q); }
        public long getMaximumQuantity() { return Long.MAX_VALUE; }
        public int conditionCompare(Integer a, Integer b) { return Integer.compare(a, b); }
        public String localize(Stack s) { return name(s.kind); }
        public MutableComponent getDisplayName(Stack s) { return null; }
        public String toString(Stack s) { return s.toString(); }
        public int compare(Stack a, Stack b) {
            int c = Integer.compare(a.kind, b.kind);
            return c != 0 ? c : Long.compare(a.qty, b.qty);
        }
    }

    static abstract class Sorter implements IIngredientInstanceSorter<Stack> {
        final String key;
        Sorter(String key) { this.key = key; }
        public IImage getIcon() { return null; }
        public String getTranslationKey() { return key; }
        public void getTooltip(net.minecraft.world.entity.player.Player p, net.minecraft.world.item.TooltipFlag f,
                               List<net.minecraft.network.chat.Component> lines) {}
    }

    /** A tab whose paused sorting can be controlled, instead of depending on the keyboard. */
    static class RigTab extends TerminalStorageTabIngredientComponentClient<Stack, Integer> {
        boolean paused;
        RigTab(ContainerTerminalStorageBase<?> container, ResourceLocation name, IngredientComponent<?, ?> component) {
            super(container, name, component);
        }
        @Override
        public boolean isSortingPaused() { return paused; }
        void predict(int clickId, int channel, Stack instance, boolean addition) {
            addPrediction(clickId, channel, instance, addition);
        }
    }

    static Object defaults(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        return null;
    }

    @SuppressWarnings("unchecked")
    static <I> I proxy(Class<I> type, Map<String, java.util.function.Function<Object[], Object>> methods) {
        InvocationHandler handler = (proxy, method, args) -> {
            if (methods.containsKey(method.getName())) return methods.get(method.getName()).apply(args);
            if (method.getName().equals("equals")) return proxy == args[0];
            if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
            if (method.getName().equals("toString")) return type.getSimpleName() + "@rig";
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
            return defaults(method.getReturnType());
        };
        return (I) Proxy.newProxyInstance(Rig.class.getClassLoader(), new Class<?>[]{type}, handler);
    }

    static Field field(Class<?> owner, String name) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    // ---------------------------------------------------------------------------------------------------------

    static IngredientComponent<Stack, Integer> component;
    static IIngredientComponentTerminalStorageHandler<Stack, Integer> viewHandler;
    static ITerminalStorageTabIngredientCraftingHandler craftingHandler;
    static final Map<Object, Integer> optionIds = new java.util.IdentityHashMap<>();
    static int nextOptionId = 0;

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void setup() throws Exception {
        // The button icons ask the mod instance for its id and texture path, so give them a bare one
        Field unsafeField = field(sun.misc.Unsafe.class, "theUnsafe");
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        Object mod = unsafe.allocateInstance(org.cyclops.integratedterminals.IntegratedTerminals.class);
        field(org.cyclops.cyclopscore.helper.ModBaseCommon.class, "modId").set(mod, "integratedterminals");
        Map reference = new HashMap();
        reference.put(org.cyclops.cyclopscore.init.ModBase.REFKEY_TEXTURE_PATH_GUI, "textures/gui/");
        field(org.cyclops.cyclopscore.init.ModBase.class, "genericReference").set(mod, reference);
        org.cyclops.integratedterminals.IntegratedTerminals._instance =
                (org.cyclops.integratedterminals.IntegratedTerminals) mod;

        // The core library reaches its helpers through its own mod instance
        Map<String, java.util.function.Function<Object[], Object>> baseMethods = new HashMap<>();
        baseMethods.put("castSafe", a -> (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, (Long) a[0])));
        Object baseHelpers = proxy(org.cyclops.cyclopscore.helper.IBaseHelpers.class, baseMethods);
        Map<String, java.util.function.Function<Object[], Object>> helperMethods = new HashMap<>();
        helperMethods.put("getBaseHelpers", a -> baseHelpers);
        Object modHelpers = proxy(org.cyclops.cyclopscore.helper.IModHelpers.class, helperMethods);
        Map<String, java.util.function.Function<Object[], Object>> coreMethods = new HashMap<>();
        coreMethods.put("getModHelpers", a -> modHelpers);
        org.cyclops.cyclopscore.helper.CyclopsCoreInstance.MOD =
                proxy(org.cyclops.cyclopscore.init.IModBase.class, coreMethods);

        StackMatcher matcher = new StackMatcher();
        IIngredientSerializer<Stack, Integer> serializer = proxy(IIngredientSerializer.class, new HashMap<>());
        List categories = new ArrayList();
        categories.add(new IngredientComponentCategoryType<Stack, Integer, Integer>(
                ResourceLocation.fromNamespaceAndPath("rig", "kind"), Integer.class, false, s -> s.kind, 1, false));
        categories.add(new IngredientComponentCategoryType<Stack, Integer, Long>(
                ResourceLocation.fromNamespaceAndPath("rig", "qty"), Long.class, false, s -> s.qty, 2, true));
        component = new IngredientComponent<Stack, Integer>(
                ResourceLocation.fromNamespaceAndPath("rig", "stack"), matcher, serializer, categories);

        List<IIngredientInstanceSorter<Stack>> sorters = new ArrayList<>();
        sorters.add(new Sorter("name") {
            public int compare(Stack a, Stack b) { return name(a.kind).compareTo(name(b.kind)); }
        });
        sorters.add(new Sorter("qty") {
            public int compare(Stack a, Stack b) { return Long.compare(a.qty, b.qty); }
        });
        Map<String, java.util.function.Function<Object[], Object>> handlerMethods = new HashMap<>();
        handlerMethods.put("getComponent", a -> component);
        handlerMethods.put("getInstanceSorters", a -> sorters);
        handlerMethods.put("getInitialInstanceMovementQuantity", a -> 64);
        handlerMethods.put("getIncrementalInstanceMovementQuantity", a -> 1);
        handlerMethods.put("getInstanceFilterPredicate", a -> {
            String query = (String) a[1];
            return (Predicate<Stack>) s -> name(s.kind).contains(query);
        });
        viewHandler = proxy(IIngredientComponentTerminalStorageHandler.class, handlerMethods);

        IngredientComponentCapability<?, ?> capability = Capabilities.IngredientComponentTerminalStorageHandler.INGREDIENT;
        Map providers = (Map) field(IngredientComponentCapability.class, "providers").get(capability);
        List list = new ArrayList();
        list.add((ICapabilityProvider) (object, context) -> viewHandler);
        providers.put(component, list);

        Map<String, java.util.function.Function<Object[], Object>> craftingMethods = new HashMap<>();
        ResourceLocation handlerId = ResourceLocation.fromNamespaceAndPath("rig", "crafting");
        craftingMethods.put("getId", a -> handlerId);
        craftingHandler = proxy(ITerminalStorageTabIngredientCraftingHandler.class, craftingMethods);
        TerminalStorageTabIngredientCraftingHandlerRegistry.getInstance().register(craftingHandler);
    }

    @SuppressWarnings("unchecked")
    static HandlerWrappedTerminalCraftingOption<Stack> option(Stack... outputs) {
        int id = nextOptionId++;
        List<Stack> outputList = Arrays.asList(outputs);
        Map<String, java.util.function.Function<Object[], Object>> methods = new HashMap<>();
        methods.put("getOutputs", a -> a == null || a.length == 0 ? outputList.iterator() : outputList);
        methods.put("compareTo", a -> Integer.compare(id, optionIds.get(a[0])));
        ITerminalCraftingOption<Stack> option = proxy(ITerminalCraftingOption.class, methods);
        optionIds.put(option, id);
        return new HandlerWrappedTerminalCraftingOption<>(craftingHandler, option);
    }

    static RigTab newTab() throws Exception {
        Field unsafeField = field(sun.misc.Unsafe.class, "theUnsafe");
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        ContainerTerminalStorageBase<?> container =
                (ContainerTerminalStorageBase<?>) unsafe.allocateInstance(ContainerTerminalStoragePart.class);
        field(ContainerTerminalStorageBase.class, "terminalStorageState").set(container, new TerminalStorageState(() -> {}));
        RigTab tab = new RigTab(container, ResourceLocation.fromNamespaceAndPath("rig", "tab"), component);
        // Avoid the screen being re-initialized when the tab becomes enabled, as there is no screen here
        field(TerminalStorageTabIngredientComponentClient.class, "enabled").set(tab, true);
        return tab;
    }

    // ---------------------------------------------------------------------------------------------------------

    static final int WILDCARD = -1;
    static final Class<?> TAB = TerminalStorageTabIngredientComponentClient.class;

    static String describe(TerminalStorageSlotIngredient<Stack, Integer> slot) {
        Stack s = slot.getInstance();
        String text = s.kind + "x" + s.qty;
        if (slot instanceof TerminalStorageSlotIngredientCraftingOption) {
            text += "/c" + optionIds.get(((TerminalStorageSlotIngredientCraftingOption<Stack, Integer>) slot)
                    .getCraftingOption().getCraftingOption());
        }
        return text;
    }

    public static void main(String[] args) throws Exception {
        String mode = args[0];
        long seedFrom = Long.parseLong(args[1]);
        long seedTo = Long.parseLong(args[2]);
        int steps = Integer.parseInt(args[3]);
        String directory = args[4];
        setup();
        long violations = 0;
        for (long seed = seedFrom; seed <= seedTo; seed++) {
            int optionCount = new int[]{3, 15, 60}[(int) (seed % 3)];
            violations += run(mode, seed, steps, optionCount, new PrintStream(directory + "/" + mode + "-" + seed + ".txt", "UTF-8"));
        }
        System.out.println("mode " + mode + " seeds " + seedFrom + ".." + seedTo + ": total violations " + violations);
    }

    static long run(String mode, long seed, int steps, int optionCount, PrintStream out) throws Exception {
        boolean patched = Arrays.stream(TAB.getDeclaredFields()).anyMatch(f -> f.getName().equals("activeSlotOutdated"));

        Random random = new Random(seed);
        RigTab tab = newTab();
        int kinds = 12 + random.nextInt(30);

        // What the server has stored, per channel
        Map<Integer, TreeMap<Integer, Long>> stored = new HashMap<>();
        stored.put(0, new TreeMap<>());
        stored.put(1, new TreeMap<>());
        // The crafting options the server knows, per channel
        Map<Integer, List<HandlerWrappedTerminalCraftingOption<Stack>>> options = new HashMap<>();
        options.put(0, new ArrayList<>());
        options.put(1, new ArrayList<>());

        List<Runnable> packets = new ArrayList<>();
        int displayed = WILDCARD;
        int clickId = 0;
        List<int[]> openClicks = new ArrayList<>();
        // The kind the user has selected, as far as this rig can tell, or null if none or unknown
        Integer selectedKind = null;
        long violations = 0;
        long observations = 0;

        for (int step = 0; step < steps; step++) {
            boolean userReset = false;
            boolean observe = !mode.equals("B") || random.nextInt(4) == 0;
            int action = random.nextInt(100);
            String what;
            if (!packets.isEmpty()) {
                int count = !mode.equals("B") ? 1 : 1 + random.nextInt(packets.size());
                for (int i = 0; i < count; i++) {
                    packets.remove(0).run();
                }
                what = "options packets " + count;
            } else if (action < 45) {
                // The server reports a storage change
                int channel = random.nextInt(4) == 0 ? 1 : 0;
                TreeMap<Integer, Long> contents = stored.get(channel);
                boolean addition = contents.isEmpty() || random.nextInt(100) < 55;
                List<Stack> changed = new ArrayList<>();
                int count = 1 + random.nextInt(3);
                for (int i = 0; i < count; i++) {
                    if (addition) {
                        int kind = random.nextInt(kinds);
                        if (changed.stream().anyMatch(s -> s.kind == kind)) continue;
                        long qty = 1 + random.nextInt(50);
                        contents.merge(kind, qty, Long::sum);
                        changed.add(new Stack(kind, qty));
                    } else if (!contents.isEmpty()) {
                        List<Integer> present = new ArrayList<>(contents.keySet());
                        int kind = present.get(random.nextInt(present.size()));
                        if (changed.stream().anyMatch(s -> s.kind == kind)) continue;
                        long available = contents.get(kind);
                        long qty = random.nextInt(3) == 0 ? available : 1 + random.nextInt((int) available);
                        if (qty == available) contents.remove(kind); else contents.put(kind, available - qty);
                        changed.add(new Stack(kind, qty));
                    }
                }
                tab.onChange(channel, addition ? IIngredientComponentStorageObservable.Change.ADDITION
                                : IIngredientComponentStorageObservable.Change.DELETION,
                        new IngredientArrayList<>(component, changed), true);
                what = "change c" + channel + (addition ? " +" : " -") + changed;
                if (channel != displayed && displayed != WILDCARD && !mode.equals("A")) {
                    // A change in another channel can confirm a click, which redraws this channel
                    // without looking up the selection again (in the original as well), so read it again.
                    selectedKind = null;
                }
            } else if (action < 50) {
                // The server sends crafting options: either a few new ones, or all of them again
                boolean resend = random.nextInt(3) == 0;
                if (!resend) {
                    int channel = random.nextInt(2);
                    List<HandlerWrappedTerminalCraftingOption<Stack>> added = new ArrayList<>();
                    int count = 1 + random.nextInt(optionCount);
                    for (int i = 0; i < count; i++) {
                        added.add(option(new Stack(random.nextInt(kinds + 8), 1 + random.nextInt(4))));
                    }
                    options.get(channel).addAll(added);
                    tab.addCraftingOptions(channel, added, false, false);
                    what = "options c" + channel + " +" + added.size();
                } else {
                    // The packets are queued: mode A applies one per step, mode B several at once
                    boolean first = true;
                    for (int channel = 0; channel < 2; channel++) {
                        List<HandlerWrappedTerminalCraftingOption<Stack>> all = options.get(channel);
                        if (all.isEmpty()) continue;
                        Collections.shuffle(all, random);
                        int half = all.size() / 2;
                        final int c = channel;
                        final boolean f = first;
                        final List<HandlerWrappedTerminalCraftingOption<Stack>> a = new ArrayList<>(all.subList(0, half));
                        final List<HandlerWrappedTerminalCraftingOption<Stack>> b = new ArrayList<>(all.subList(half, all.size()));
                        packets.add(() -> tab.addCraftingOptions(c, a, true, f));
                        packets.add(() -> tab.addCraftingOptions(c, b, false, f));
                        first = false;
                    }
                    what = "options resend queued " + packets.size();
                }
            } else if (action < 62) {
                // The user picks up a stored slot
                List<TerminalStorageSlotIngredient<Stack, Integer>> slots = tab.getSlots(displayed, 0, Integer.MAX_VALUE);
                tab.getActiveSlotId();
                what = "select nothing";
                if (!slots.isEmpty()) {
                    int slot = random.nextInt(slots.size());
                    if (!(slots.get(slot) instanceof TerminalStorageSlotIngredientCraftingOption)) {
                        field(TAB, "activeChannel").set(tab, displayed);
                        field(TAB, "activeSlotId").set(tab, slot);
                        field(TAB, "activeSlotQuantity").set(tab, (int) Math.min(slots.get(slot).getInstance().qty, 64));
                        selectedKind = slots.get(slot).getInstance().kind;
                        what = "select slot " + slot;
                    }
                }
            } else if (action < 65) {
                tab.resetActiveSlot();
                selectedKind = null;
                what = "deselect";
            } else if (action < 69) {
                int quantity = random.nextInt(40);
                tab.setActiveSlotQuantity(quantity);
                if (quantity == 0) selectedKind = null;
                what = "quantity " + quantity;
            } else if (action < 75) {
                String query = new String[]{"", "", "a", "b", "ab", "c", "zz"}[random.nextInt(7)];
                tab.setInstanceFilter(displayed, query);
                userReset = true;
                what = "search '" + query + "'";
            } else if (action < 81) {
                List<ITerminalButton<?, ?, ?>> sortButtons = new ArrayList<>();
                for (ITerminalButton<?, ?, ?> button : tab.getButtons()) {
                    if (button instanceof TerminalButtonSort) sortButtons.add(button);
                }
                @SuppressWarnings("unchecked")
                TerminalButtonSort<Stack> button = (TerminalButtonSort<Stack>) sortButtons.get(random.nextInt(sortButtons.size()));
                button.onClick(tab, null, null, displayed, random.nextInt(5) == 0 ? 1 : 0);
                userReset = true;
                what = "sort button " + button.getTranslationKey();
            } else if (action < 84) {
                what = "filter button missing";
                for (ITerminalButton<?, ?, ?> button : tab.getButtons()) {
                    if (button instanceof TerminalButtonFilterCrafting) {
                        @SuppressWarnings("unchecked")
                        TerminalButtonFilterCrafting<Stack> filter = (TerminalButtonFilterCrafting<Stack>) button;
                        filter.onClick(tab, null, null, displayed, 0);
                        userReset = true;
                        what = "filter button";
                    }
                }
            } else if (action < 89) {
                // The user presses or releases shift, which is noticed when the next frame is drawn
                tab.paused = !tab.paused;
                observe = true;
                what = "shift " + tab.paused;
            } else if (action < 94) {
                // A click of the user is shown before the server has confirmed it (not in mode A)
                TreeMap<Integer, Long> contents = stored.get(0);
                what = "predict nothing";
                if (!contents.isEmpty() && displayed != 1 && !mode.equals("A")) {
                    List<Integer> present = new ArrayList<>(contents.keySet());
                    int kind = present.get(random.nextInt(present.size()));
                    long qty = 1 + random.nextInt((int) Math.min(contents.get(kind), 64));
                    boolean addition = random.nextInt(4) == 0;
                    int id = ++clickId;
                    tab.predict(id, displayed, new Stack(kind, qty), addition);
                    openClicks.add(new int[]{id, (int) qty});
                    what = "predict click " + id + (addition ? " +" : " -") + kind + "x" + qty;
                }
            } else if (action < 97) {
                what = "click result nothing";
                if (!openClicks.isEmpty()) {
                    int[] click = openClicks.remove(random.nextInt(openClicks.size()));
                    long moved = random.nextBoolean() ? click[1] : random.nextInt(click[1] + 1);
                    tab.handleClickResult(click[0], moved);
                    what = "click result " + click[0] + " moved " + moved;
                }
            } else if (action < 98) {
                // The server tells which instance remains selected
                List<TerminalStorageSlotIngredient<Stack, Integer>> slots = tab.getSlots(displayed, 0, Integer.MAX_VALUE);
                what = "server selects nothing";
                if (!slots.isEmpty()) {
                    Stack instance = slots.get(random.nextInt(slots.size())).getInstance();
                    tab.handleActiveIngredientUpdate(displayed, new Stack(instance.kind, 1 + random.nextInt(5)));
                    selectedKind = instance.kind;
                    what = "server selects " + instance.kind;
                }
            } else if (!tab.paused) {
                // The user looks at another channel
                displayed = new int[]{WILDCARD, 0, 1}[random.nextInt(3)];
                tab.resetActiveSlot();
                selectedKind = null;
                observe = true;
                what = "channel " + displayed;
            } else {
                what = "nothing";
            }

            if (observe || userReset) {
                // What a frame would read: the slots first, then the selected slot
                List<TerminalStorageSlotIngredient<Stack, Integer>> slots = tab.getSlots(displayed, 0, Integer.MAX_VALUE);
                int activeSlot = tab.getActiveSlotId();
                int activeQuantity = tab.getActiveSlotQuantity();
                observations++;
                StringBuilder view = new StringBuilder();
                for (TerminalStorageSlotIngredient<Stack, Integer> slot : slots) {
                    view.append(describe(slot)).append(' ');
                }
                Integer shownKind = activeSlot >= 0 && activeSlot < slots.size()
                        ? Integer.valueOf(slots.get(activeSlot).getInstance().kind) : null;

                if (userReset || activeSlot < 0 || activeSlot >= slots.size()) {
                    // A change by the user keeps the selected position, so the selected kind is read again.
                    // A lost selection is checked first: it must really not be shown anymore.
                    if (!userReset && selectedKind != null && activeSlot >= slots.size()) {
                        violations++;
                        out.println("VIOLATION step " + step + ": selected kind " + selectedKind + " but the selected slot is outside the list");
                    }
                    if (!userReset && selectedKind != null && activeSlot < 0) {
                        final int kind = selectedKind;
                        if (slots.stream().anyMatch(s -> s.getInstance().kind == kind)) {
                            violations++;
                            out.println("VIOLATION step " + step + ": selection lost while kind " + kind + " is shown");
                        }
                    }
                    selectedKind = shownKind;
                } else if (selectedKind != null && !selectedKind.equals(shownKind)) {
                    violations++;
                    out.println("VIOLATION step " + step + ": selected kind " + selectedKind + " but slot shows " + shownKind);
                    selectedKind = shownKind;
                } else if (selectedKind == null) {
                    selectedKind = shownKind;
                }
                if (patched && activeSlot >= 0 && activeSlot < slots.size()
                        && activeQuantity > slots.get(activeSlot).getInstance().qty && !userReset) {
                    // Only stored slots limit the quantity; this is informational for crafting option slots
                    out.println("NOTE step " + step + ": quantity " + activeQuantity + " above slot quantity");
                }

                out.println(step + " | " + what + " | ch " + displayed + " | paused " + tab.paused
                        + " | active " + activeSlot + " x" + activeQuantity + " | " + view.toString().trim());
            } else {
                out.println(step + " | " + what + " | not observed");
            }
        }
        out.println("observations " + observations + " violations " + violations);
        out.close();
        return violations;
    }
}
